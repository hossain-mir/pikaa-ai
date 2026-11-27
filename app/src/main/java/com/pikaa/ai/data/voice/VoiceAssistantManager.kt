package com.pikaa.ai.data.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.pikaa.ai.domain.model.StreamingSpeechProgress
import com.pikaa.ai.domain.model.SystemTtsVoiceOption
import com.pikaa.ai.domain.model.TtsVoicePreset
import com.pikaa.ai.domain.model.VadCapabilityStatus
import com.pikaa.ai.domain.model.VoiceInputLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.max

private const val TAG = "VoiceAssistantManager"

/**
 * Low-latency natural voice conversation engine wrapping:
 * - Android [SpeechRecognizer] with fast silence-endpointing & partial streaming transcripts
 * - Hardware-AEC [VoiceActivityDetector] for voice barge-in interruption where supported,
 *   with automatic seamless fallback to [SpeechRecognizer]
 * - Streaming sentence-chunked Android [TextToSpeech] playback with live pause/resume/skip/replay,
 *   real-time speech-rate adjustment, and multilingual system voice discovery.
 */
class VoiceAssistantManager(
    context: Context
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val vad = VoiceActivityDetector(appContext)

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var audioFocusRequest: AudioFocusRequest? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<SystemTtsVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<SystemTtsVoiceOption>> = _availableVoices.asStateFlow()

    private val _speechProgress = MutableStateFlow(StreamingSpeechProgress())
    val speechProgress: StateFlow<StreamingSpeechProgress> = _speechProgress.asStateFlow()

    private val _hasReplayableAudio = MutableStateFlow(false)
    val hasReplayableAudio: StateFlow<Boolean> = _hasReplayableAudio.asStateFlow()

    val vadStatus: StateFlow<VadCapabilityStatus> = vad.status
    val vadEnergyLevel: StateFlow<Float> = vad.energyLevel

    private var onFinalTranscriptCallback: ((String) -> Unit)? = null
    private var onSpeakingCompletedCallback: (() -> Unit)? = null

    // Streaming & queued playback state (always mutated on mainHandler)
    private var playbackSessionId: Long = 0L
    private val queuedChunks = mutableListOf<String>()
    private var activeChunkIndex: Int = 0
    private var inFlightUtterances: Int = 0
    private var isStreamingInput: Boolean = false
    private var consumedCleanLength: Int = 0
    private var activeLanguage: VoiceInputLanguage = VoiceInputLanguage.ENGLISH
    private var activeVoicePreset: TtsVoicePreset = TtsVoicePreset.NATURAL_DEFAULT
    private var activeVoiceName: String = ""
    private var activeSpeechRate: Float = 1.0f
    private var lastCompletedRawMarkdown: String = ""

    init {
        initTextToSpeech()
    }

    fun refreshCapabilities() {
        vad.refreshCapabilities()
        if (isTtsReady) {
            refreshAvailableVoices()
        }
    }

    fun voicesForLanguage(language: VoiceInputLanguage): List<SystemTtsVoiceOption> {
        val targetLangPrefix = language.localeTag.substringBefore('-').lowercase(Locale.ROOT)
        return _availableVoices.value.filter {
            it.localeTag.substringBefore('-').equals(targetLangPrefix, ignoreCase = true)
        }
    }

    private fun initTextToSpeech() {
        runCatching {
            textToSpeech = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isTtsReady = true
                    mainHandler.post {
                        refreshAvailableVoices()
                    }
                    textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            val parsed = parseUtteranceId(utteranceId) ?: return
                            mainHandler.post {
                                if (parsed.first != playbackSessionId) return@post
                                _isSpeaking.value = true
                                _isPaused.value = false
                                activeChunkIndex = parsed.second
                                val activeSentence = queuedChunks.getOrNull(activeChunkIndex).orEmpty()
                                _speechProgress.value = StreamingSpeechProgress(
                                    currentChunkIndex = activeChunkIndex,
                                    totalQueuedChunks = queuedChunks.size,
                                    activeSpokenSentence = activeSentence,
                                    isPaused = false,
                                    isStreamingInput = isStreamingInput
                                )
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            val parsed = parseUtteranceId(utteranceId) ?: return
                            mainHandler.post {
                                if (parsed.first != playbackSessionId) return@post
                                inFlightUtterances = (inFlightUtterances - 1).coerceAtLeast(0)
                                activeChunkIndex = (parsed.second + 1).coerceAtMost(queuedChunks.size)
                                handlePlaybackQueueProgress()
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            val parsed = parseUtteranceId(utteranceId) ?: return
                            mainHandler.post {
                                if (parsed.first != playbackSessionId) return@post
                                inFlightUtterances = (inFlightUtterances - 1).coerceAtLeast(0)
                                handlePlaybackQueueProgress()
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            val parsed = parseUtteranceId(utteranceId) ?: return
                            mainHandler.post {
                                if (parsed.first != playbackSessionId) return@post
                                inFlightUtterances = (inFlightUtterances - 1).coerceAtLeast(0)
                                handlePlaybackQueueProgress()
                            }
                        }

                        override fun onStop(utteranceId: String?, interrupted: Boolean) {
                            val parsed = parseUtteranceId(utteranceId) ?: return
                            mainHandler.post {
                                if (parsed.first != playbackSessionId) return@post
                                inFlightUtterances = (inFlightUtterances - 1).coerceAtLeast(0)
                                _isSpeaking.value = false
                            }
                        }
                    })
                } else {
                    Log.w(TAG, "TextToSpeech init returned status: $status")
                }
            }
        }.onFailure { e ->
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    private fun refreshAvailableVoices() {
        val tts = textToSpeech ?: return
        val discovered = runCatching {
            tts.voices.orEmpty()
                .filter { voice ->
                    val features = voice.features.orEmpty()
                    !features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
                }
                .map { voice ->
                    val localeTag = voice.locale?.toLanguageTag().orEmpty().ifBlank { "en-US" }
                    val localeLabel = voice.locale?.getDisplayName(Locale.getDefault())
                        ?.takeIf { it.isNotBlank() }
                        ?: localeTag
                    val networkTag = if (voice.isNetworkConnectionRequired) "HD Network" else "On-Device"
                    val shortId = voice.name.substringAfterLast('-').substringAfterLast('#')
                        .take(16)
                    SystemTtsVoiceOption(
                        voiceName = voice.name,
                        displayLabel = "$localeLabel · $shortId ($networkTag)",
                        localeTag = localeTag,
                        isNetworkVoice = voice.isNetworkConnectionRequired,
                        qualityScore = voice.quality
                    )
                }
                .sortedWith(
                    compareBy<SystemTtsVoiceOption> { it.localeTag }
                        .thenByDescending { it.qualityScore }
                        .thenBy { it.isNetworkVoice }
                )
        }.getOrDefault(emptyList())
        _availableVoices.value = discovered
    }

    private fun handlePlaybackQueueProgress() {
        if (_isPaused.value) return
        if (inFlightUtterances == 0 && !isStreamingInput) {
            _isSpeaking.value = false
            _speechProgress.value = StreamingSpeechProgress()
            vad.stopMonitoring()
            abandonSpeechAudioFocus()
            val callback = onSpeakingCompletedCallback
            onSpeakingCompletedCallback = null
            callback?.invoke()
        } else {
            _speechProgress.value = StreamingSpeechProgress(
                currentChunkIndex = activeChunkIndex,
                totalQueuedChunks = queuedChunks.size,
                activeSpokenSentence = queuedChunks.getOrNull(activeChunkIndex).orEmpty(),
                isPaused = false,
                isStreamingInput = isStreamingInput
            )
        }
    }

    fun startListening(
        language: VoiceInputLanguage,
        onFinalResult: (String) -> Unit
    ) {
        mainHandler.post {
            stopSpeakingInternal(clearReplayable = false, invokeStop = true)
            vad.stopMonitoring()
            _voiceError.value = null
            _partialTranscript.value = ""
            onFinalTranscriptCallback = onFinalResult

            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _voiceError.value = "Voice recognition service is not available on this device."
                _isListening.value = false
                return@post
            }

            try {
                destroyRecognizerInternal()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
                speechRecognizer = recognizer

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                        _voiceError.value = null
                    }

                    override fun onBeginningOfSpeech() {
                        _isListening.value = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                        _audioLevel.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _isListening.value = false
                        _audioLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        val partial = _partialTranscript.value.trim()
                        if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) && partial.isNotEmpty()) {
                            _partialTranscript.value = ""
                            onFinalTranscriptCallback?.invoke(partial)
                            return
                        }
                        if (error != SpeechRecognizer.ERROR_CLIENT) {
                            _voiceError.value = mapSpeechError(error)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()?.trim().orEmpty()
                            .ifEmpty { _partialTranscript.value.trim() }
                        _partialTranscript.value = ""
                        if (text.isNotEmpty()) {
                            onFinalTranscriptCallback?.invoke(text)
                        } else {
                            _voiceError.value = "Didn't catch that. Tap the orb to speak again."
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            _partialTranscript.value = text
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    // Responsive endpointing for natural conversational turn-taking
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_150L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 850L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1_000L)
                }

                _isListening.value = true
                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                _isListening.value = false
                _audioLevel.value = 0f
                _voiceError.value = e.localizedMessage ?: "Unable to start voice recognition."
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching {
                speechRecognizer?.stopListening()
            }
            _isListening.value = false
            _audioLevel.value = 0f
        }
    }

    fun cancelListening() {
        mainHandler.post {
            runCatching {
                speechRecognizer?.cancel()
            }
            _isListening.value = false
            _audioLevel.value = 0f
            _partialTranscript.value = ""
        }
    }

    fun clearVoiceError() {
        _voiceError.value = null
    }

    /**
     * Starts an incremental streaming speech session. Sentences are spoken via [TextToSpeech.QUEUE_ADD]
     * as tokens arrive rather than waiting for full generation to complete.
     */
    fun beginStreamingSpeech(
        language: VoiceInputLanguage,
        voicePreset: TtsVoicePreset,
        selectedVoiceName: String = "",
        speechRate: Float = 1.0f,
        onCompleted: (() -> Unit)? = null
    ) {
        mainHandler.post {
            stopSpeakingInternal(clearReplayable = false, invokeStop = true)
            playbackSessionId++
            queuedChunks.clear()
            activeChunkIndex = 0
            inFlightUtterances = 0
            consumedCleanLength = 0
            isStreamingInput = true
            _isPaused.value = false
            activeLanguage = language
            activeVoicePreset = voicePreset
            activeVoiceName = selectedVoiceName
            activeSpeechRate = speechRate.coerceIn(0.5f, 2.0f)
            onSpeakingCompletedCallback = onCompleted
            _speechProgress.value = StreamingSpeechProgress(
                currentChunkIndex = 0,
                totalQueuedChunks = 0,
                activeSpokenSentence = "",
                isPaused = false,
                isStreamingInput = true
            )
        }
    }

    fun updateStreamingText(accumulatedMarkdown: String) {
        mainHandler.post {
            if (!isStreamingInput || _isPaused.value) return@post
            lastCompletedRawMarkdown = accumulatedMarkdown
            _hasReplayableAudio.value = accumulatedMarkdown.isNotBlank()
            enqueueNewChunksFromMarkdown(accumulatedMarkdown, flushAll = false)
        }
    }

    fun completeStreamingInput(finalMarkdown: String) {
        mainHandler.post {
            lastCompletedRawMarkdown = finalMarkdown
            _hasReplayableAudio.value = finalMarkdown.isNotBlank()
            if (!isStreamingInput) return@post
            isStreamingInput = false
            if (!_isPaused.value) {
                enqueueNewChunksFromMarkdown(finalMarkdown, flushAll = true)
                handlePlaybackQueueProgress()
            }
        }
    }

    fun speak(
        rawMarkdownText: String,
        language: VoiceInputLanguage,
        voicePreset: TtsVoicePreset,
        speechRate: Float,
        selectedVoiceName: String = "",
        onCompleted: (() -> Unit)? = null
    ) {
        val cleanSpeech = stripMarkdownForSpeech(rawMarkdownText)
        if (cleanSpeech.isBlank()) {
            onCompleted?.invoke()
            return
        }

        mainHandler.post {
            stopSpeakingInternal(clearReplayable = false, invokeStop = true)
            playbackSessionId++
            queuedChunks.clear()
            activeChunkIndex = 0
            inFlightUtterances = 0
            consumedCleanLength = 0
            isStreamingInput = false
            _isPaused.value = false
            activeLanguage = language
            activeVoicePreset = voicePreset
            activeVoiceName = selectedVoiceName
            activeSpeechRate = speechRate.coerceIn(0.5f, 2.0f)
            lastCompletedRawMarkdown = rawMarkdownText
            _hasReplayableAudio.value = true
            onSpeakingCompletedCallback = onCompleted

            val tts = textToSpeech
            if (tts == null || !isTtsReady) {
                _voiceError.value = "Voice output engine is still initializing."
                onCompleted?.invoke()
                return@post
            }

            val chunks = splitIntoSpeakableChunks(cleanSpeech)
            if (chunks.isEmpty()) {
                onCompleted?.invoke()
                return@post
            }

            requestSpeechAudioFocus()
            applyTtsSettings(tts, language, voicePreset, selectedVoiceName, activeSpeechRate)
            enqueueChunksInternal(tts, chunks)
        }
    }

    fun previewVoice(
        language: VoiceInputLanguage,
        voicePreset: TtsVoicePreset,
        selectedVoiceName: String,
        speechRate: Float
    ) {
        val sampleText = when (language) {
            VoiceInputLanguage.BENGALI -> "হ্যালো! আমি পিকা এআই, আপনার স্বাভাবিক ভয়েস সহকারী।"
            VoiceInputLanguage.HINDI -> "नमस्ते! मैं पिका एआई हूँ, आपकी आवाज़ सहायता के लिए तैयार हूँ।"
            VoiceInputLanguage.SPANISH -> "Hola, soy Pikaa AI. Estoy listo para conversar contigo de forma natural."
            VoiceInputLanguage.FRENCH -> "Bonjour, je suis Pikaa AI. Je suis prêt pour une conversation naturelle."
            VoiceInputLanguage.GERMAN -> "Hallo, ich bin Pikaa AI. Ich bin bereit für ein natürliches Gespräch."
            VoiceInputLanguage.ARABIC -> "مرحباً، أنا بيكا، مساعدك الصوتي الذكي."
            VoiceInputLanguage.JAPANESE -> "こんにちは、ピカーAIです。自然な音声会話の準備ができています。"
            VoiceInputLanguage.PORTUGUESE -> "Olá! Eu sou a Pikaa AI, pronta para conversar naturalmente com você."
            VoiceInputLanguage.ENGLISH -> "Hi! I'm Pikaa AI, ready for natural low-latency voice conversation."
        }
        speak(
            rawMarkdownText = sampleText,
            language = language,
            voicePreset = voicePreset,
            speechRate = speechRate,
            selectedVoiceName = selectedVoiceName
        )
    }

    fun pauseSpeaking() {
        mainHandler.post {
            if (!_isSpeaking.value && !isStreamingInput) return@post
            if (_isPaused.value) return@post
            _isPaused.value = true
            _isSpeaking.value = false
            playbackSessionId++
            inFlightUtterances = 0
            vad.stopMonitoring()
            runCatching {
                if (textToSpeech?.isSpeaking == true) {
                    textToSpeech?.stop()
                }
            }
            abandonSpeechAudioFocus()
            _speechProgress.value = _speechProgress.value.copy(isPaused = true)
        }
    }

    fun resumeSpeaking() {
        mainHandler.post {
            if (!_isPaused.value) return@post
            val tts = textToSpeech
            if (tts == null || !isTtsReady) {
                _voiceError.value = "Voice output engine is still initializing."
                return@post
            }

            _isPaused.value = false
            if (isStreamingInput && lastCompletedRawMarkdown.isNotBlank()) {
                enqueueNewChunksFromMarkdown(lastCompletedRawMarkdown, flushAll = false)
            }

            if (activeChunkIndex >= queuedChunks.size) {
                if (!isStreamingInput) {
                    handlePlaybackQueueProgress()
                }
                return@post
            }

            playbackSessionId++
            inFlightUtterances = 0
            requestSpeechAudioFocus()
            applyTtsSettings(tts, activeLanguage, activeVoicePreset, activeVoiceName, activeSpeechRate)
            val remaining = queuedChunks.subList(activeChunkIndex, queuedChunks.size).toList()
            enqueueRemainingFromIndex(tts, startIndex = activeChunkIndex, chunks = remaining)
        }
    }

    fun skipToNextChunk() {
        mainHandler.post {
            if (queuedChunks.isEmpty()) return@post
            val nextIdx = (activeChunkIndex + 1).coerceAtMost(queuedChunks.size)
            activeChunkIndex = nextIdx
            if (nextIdx >= queuedChunks.size) {
                isStreamingInput = false
                stopSpeakingInternal(clearReplayable = false, invokeStop = true)
                onSpeakingCompletedCallback?.invoke()
                onSpeakingCompletedCallback = null
                return@post
            }
            val tts = textToSpeech ?: return@post
            playbackSessionId++
            inFlightUtterances = 0
            runCatching { tts.stop() }
            _isPaused.value = false
            requestSpeechAudioFocus()
            applyTtsSettings(tts, activeLanguage, activeVoicePreset, activeVoiceName, activeSpeechRate)
            val remaining = queuedChunks.subList(nextIdx, queuedChunks.size).toList()
            enqueueRemainingFromIndex(tts, startIndex = nextIdx, chunks = remaining)
        }
    }

    fun replayLast(
        language: VoiceInputLanguage = activeLanguage,
        voicePreset: TtsVoicePreset = activeVoicePreset,
        selectedVoiceName: String = activeVoiceName,
        speechRate: Float = activeSpeechRate,
        onCompleted: (() -> Unit)? = null
    ) {
        val text = lastCompletedRawMarkdown
        if (text.isBlank()) return
        speak(
            rawMarkdownText = text,
            language = language,
            voicePreset = voicePreset,
            speechRate = speechRate,
            selectedVoiceName = selectedVoiceName,
            onCompleted = onCompleted
        )
    }

    fun setLiveSpeechRate(newRate: Float) {
        val clamped = newRate.coerceIn(0.5f, 2.0f)
        mainHandler.post {
            activeSpeechRate = clamped
            val tts = textToSpeech ?: return@post
            runCatching { tts.setSpeechRate(clamped) }
            if (_isSpeaking.value && !_isPaused.value && activeChunkIndex < queuedChunks.size) {
                playbackSessionId++
                inFlightUtterances = 0
                runCatching { tts.stop() }
                applyTtsSettings(tts, activeLanguage, activeVoicePreset, activeVoiceName, clamped)
                val remaining = queuedChunks.subList(activeChunkIndex, queuedChunks.size).toList()
                enqueueRemainingFromIndex(tts, startIndex = activeChunkIndex, chunks = remaining)
            }
        }
    }

    /**
     * Starts hardware-AEC Voice Activity Detection while TTS is speaking so the user can
     * naturally interrupt AI playback just by speaking (when supported by device hardware AEC).
     */
    fun startBargeInWatchIfSupported(
        enabled: Boolean,
        sensitivity: Float,
        onBargeInDetected: () -> Unit
    ) {
        if (!enabled) {
            vad.stopMonitoring()
            return
        }
        vad.startBargeInMonitoring(sensitivity = sensitivity) {
            mainHandler.post {
                if (_isSpeaking.value && !_isPaused.value) {
                    onBargeInDetected()
                }
            }
        }
    }

    fun stopBargeInWatch() {
        vad.stopMonitoring()
    }

    fun interruptAndListen(
        language: VoiceInputLanguage,
        onFinalResult: (String) -> Unit
    ) {
        mainHandler.post {
            stopSpeakingInternal(clearReplayable = false, invokeStop = true)
            startListening(language = language, onFinalResult = onFinalResult)
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            stopSpeakingInternal(clearReplayable = false, invokeStop = true)
        }
    }

    fun release() {
        mainHandler.post {
            vad.release()
            destroyRecognizerInternal()
            stopSpeakingInternal(clearReplayable = true, invokeStop = true)
            runCatching {
                textToSpeech?.shutdown()
            }
            textToSpeech = null
            isTtsReady = false
            _isListening.value = false
        }
    }

    private fun stopSpeakingInternal(clearReplayable: Boolean, invokeStop: Boolean) {
        playbackSessionId++
        onSpeakingCompletedCallback = null
        isStreamingInput = false
        _isPaused.value = false
        _isSpeaking.value = false
        inFlightUtterances = 0
        queuedChunks.clear()
        activeChunkIndex = 0
        consumedCleanLength = 0
        _speechProgress.value = StreamingSpeechProgress()
        vad.stopMonitoring()
        if (clearReplayable) {
            lastCompletedRawMarkdown = ""
            _hasReplayableAudio.value = false
        }
        if (invokeStop) {
            runCatching {
                if (textToSpeech?.isSpeaking == true) {
                    textToSpeech?.stop()
                }
            }
        }
        abandonSpeechAudioFocus()
    }

    private fun enqueueNewChunksFromMarkdown(rawMarkdown: String, flushAll: Boolean) {
        val tts = textToSpeech ?: return
        if (!isTtsReady) return

        // Avoid speaking incomplete fenced code blocks while tokens are still streaming
        val speakableMarkdown = if (!flushAll) {
            val fenceRegex = Regex("```")
            val fenceMatches = fenceRegex.findAll(rawMarkdown).toList()
            if (fenceMatches.size % 2 == 1) {
                rawMarkdown.substring(0, fenceMatches.last().range.first)
            } else {
                rawMarkdown
            }
        } else {
            rawMarkdown
        }

        val cleanFull = stripMarkdownForSpeech(speakableMarkdown)
        if (cleanFull.length <= consumedCleanLength) return

        val remaining = cleanFull.substring(consumedCleanLength)
        val (readyChunks, consumedInRemaining) = extractCompletedStreamingChunks(
            text = remaining,
            flushAll = flushAll
        )
        if (readyChunks.isEmpty()) return

        consumedCleanLength += consumedInRemaining
        if (queuedChunks.isEmpty()) {
            requestSpeechAudioFocus()
            applyTtsSettings(tts, activeLanguage, activeVoicePreset, activeVoiceName, activeSpeechRate)
        }
        enqueueChunksInternal(tts, readyChunks)
    }

    private fun enqueueChunksInternal(tts: TextToSpeech, newChunks: List<String>) {
        val startIdx = queuedChunks.size
        queuedChunks.addAll(newChunks)
        enqueueRemainingFromIndex(tts, startIndex = startIdx, chunks = newChunks)
    }

    private fun enqueueRemainingFromIndex(
        tts: TextToSpeech,
        startIndex: Int,
        chunks: List<String>
    ) {
        if (chunks.isEmpty()) return
        _isSpeaking.value = true
        chunks.forEachIndexed { offset, chunk ->
            val chunkIndex = startIndex + offset
            val utteranceId = buildUtteranceId(playbackSessionId, chunkIndex)
            inFlightUtterances++
            runCatching {
                tts.speak(chunk, TextToSpeech.QUEUE_ADD, null, utteranceId)
            }.onFailure { e ->
                Log.e(TAG, "TTS enqueue failed", e)
                inFlightUtterances = (inFlightUtterances - 1).coerceAtLeast(0)
            }
        }
        _speechProgress.value = _speechProgress.value.copy(
            currentChunkIndex = activeChunkIndex,
            totalQueuedChunks = queuedChunks.size,
            activeSpokenSentence = queuedChunks.getOrNull(activeChunkIndex).orEmpty(),
            isPaused = _isPaused.value,
            isStreamingInput = isStreamingInput
        )
    }

    private fun applyTtsSettings(
        tts: TextToSpeech,
        language: VoiceInputLanguage,
        voicePreset: TtsVoicePreset,
        selectedVoiceName: String,
        speechRate: Float
    ) {
        runCatching {
            val targetLocale = Locale.forLanguageTag(language.localeTag)
            val langResult = tts.setLanguage(targetLocale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                val fallbackLocale = fallbackLocaleFor(language)
                tts.setLanguage(fallbackLocale)
            }

            if (selectedVoiceName.isNotBlank()) {
                val matchedVoice: Voice? = runCatching {
                    tts.voices.orEmpty().firstOrNull { voice ->
                        voice.name == selectedVoiceName &&
                            voice.locale?.language.equals(targetLocale.language, ignoreCase = true)
                    } ?: tts.voices.orEmpty().firstOrNull { it.name == selectedVoiceName }
                }.getOrNull()
                if (matchedVoice != null) {
                    tts.voice = matchedVoice
                }
            }

            tts.setPitch(voicePreset.pitch.coerceIn(0.6f, 1.5f))
            tts.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        }.onFailure { e ->
            Log.w(TAG, "Error configuring TTS voice/locale", e)
        }
    }

    private fun fallbackLocaleFor(language: VoiceInputLanguage): Locale = when (language) {
        VoiceInputLanguage.BENGALI -> Locale.forLanguageTag("bn-IN")
        VoiceInputLanguage.HINDI -> Locale.forLanguageTag("hi-IN")
        VoiceInputLanguage.SPANISH -> Locale.forLanguageTag("es-US")
        VoiceInputLanguage.FRENCH -> Locale.FRANCE
        VoiceInputLanguage.GERMAN -> Locale.GERMANY
        VoiceInputLanguage.ARABIC -> Locale.forLanguageTag("ar-EG")
        VoiceInputLanguage.JAPANESE -> Locale.JAPAN
        VoiceInputLanguage.PORTUGUESE -> Locale.forLanguageTag("pt-PT")
        VoiceInputLanguage.ENGLISH -> Locale.US
    }

    private fun requestSpeechAudioFocus() {
        val manager = audioManager ?: return
        runCatching {
            if (audioFocusRequest == null) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .build()
            }
            audioFocusRequest?.let { manager.requestAudioFocus(it) }
        }
    }

    private fun abandonSpeechAudioFocus() {
        val manager = audioManager ?: return
        val req = audioFocusRequest ?: return
        runCatching {
            manager.abandonAudioFocusRequest(req)
        }
    }

    private fun destroyRecognizerInternal() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    private fun extractCompletedStreamingChunks(
        text: String,
        flushAll: Boolean
    ): Pair<List<String>, Int> {
        val chunks = mutableListOf<String>()
        var start = 0
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            val isSentenceEnd = ch == '.' || ch == '!' || ch == '?' || ch == '।' || ch == '؟' || ch == '。'
            val nextChar = text.getOrNull(i + 1)
            val prevChar = text.getOrNull(i - 1)
            val validBoundary = when {
                isSentenceEnd && (nextChar == null || nextChar.isWhitespace()) -> {
                    // Avoid splitting decimal numbers like 3.5 or single-letter abbreviations
                    !(ch == '.' && prevChar?.isDigit() == true && nextChar == null)
                }
                (ch == ',' || ch == ';' || ch == '—') && (nextChar?.isWhitespace() == true) && (i - start >= 120) -> true
                (i - start >= 300) && ch.isWhitespace() -> true
                else -> false
            }

            if (validBoundary && (i + 1 - start >= 18 || flushAll)) {
                val slice = text.substring(start, i + 1).trim()
                if (slice.isNotEmpty()) {
                    chunks.addAll(splitIntoSpeakableChunks(slice))
                }
                start = i + 1
                while (start < text.length && text[start].isWhitespace()) {
                    start++
                }
                i = start
                continue
            }
            i++
        }

        if (flushAll && start < text.length) {
            val tail = text.substring(start).trim()
            if (tail.isNotEmpty()) {
                chunks.addAll(splitIntoSpeakableChunks(tail))
            }
            start = text.length
        }

        return chunks to start
    }

    private fun splitIntoSpeakableChunks(cleanText: String, maxChunkChars: Int = 360): List<String> {
        val normalized = cleanText.trim()
        if (normalized.isEmpty()) return emptyList()
        if (normalized.length <= maxChunkChars) return listOf(normalized)

        val result = mutableListOf<String>()
        var cursor = 0
        while (cursor < normalized.length) {
            val remaining = normalized.length - cursor
            if (remaining <= maxChunkChars) {
                val tail = normalized.substring(cursor).trim()
                if (tail.isNotEmpty()) result.add(tail)
                break
            }
            val windowEnd = cursor + maxChunkChars
            val searchStart = cursor + max(80, maxChunkChars / 2)
            var splitAt = -1
            for (idx in windowEnd downTo searchStart) {
                val c = normalized[idx]
                if (c == '.' || c == '!' || c == '?' || c == '।' || c == '؟' || c == '。') {
                    splitAt = idx + 1
                    break
                }
            }
            if (splitAt == -1) {
                for (idx in windowEnd downTo searchStart) {
                    if (normalized[idx].isWhitespace()) {
                        splitAt = idx
                        break
                    }
                }
            }
            if (splitAt <= cursor) splitAt = windowEnd
            val piece = normalized.substring(cursor, splitAt).trim()
            if (piece.isNotEmpty()) result.add(piece)
            cursor = splitAt
            while (cursor < normalized.length && normalized[cursor].isWhitespace()) {
                cursor++
            }
        }
        return result
    }

    private fun stripMarkdownForSpeech(markdown: String): String {
        return markdown
            .replace(Regex("```[a-zA-Z0-9_-]*\\n[\\s\\S]*?```"), " Code block included in chat. ")
            .replace(Regex("`([^`]+)`"), "$1")
            .replace(Regex("!\\[[^]]*]\\([^)]*\\)"), "")
            .replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "$1")
            .replace(Regex("(?m)^#{1,6}\\s*"), "")
            .replace(Regex("[*_~>#]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun buildUtteranceId(sessionId: Long, chunkIndex: Int): String =
        "pikaa_tts_${sessionId}_${chunkIndex}"

    private fun parseUtteranceId(utteranceId: String?): Pair<Long, Int>? {
        if (utteranceId.isNullOrBlank() || !utteranceId.startsWith("pikaa_tts_")) return null
        val parts = utteranceId.removePrefix("pikaa_tts_").split("_")
        if (parts.size != 2) return null
        val session = parts[0].toLongOrNull() ?: return null
        val index = parts[1].toIntOrNull() ?: return null
        return session to index
    }

    private fun mapSpeechError(errorCode: Int): String = when (errorCode) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check your microphone."
        SpeechRecognizer.ERROR_CLIENT -> ""
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice input."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Network error during speech recognition. Check your connection."
        SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap the orb to speak again."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Tap again in a moment."
        SpeechRecognizer.ERROR_SERVER -> "Speech recognition service error. Please try again."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out. Tap the orb to speak."
        else -> "Couldn't recognize speech. Tap to try again."
    }.takeIf { it.isNotEmpty() } ?: "Listening stopped."
}
