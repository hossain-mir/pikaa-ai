package com.example.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.local.SecurePreferences
import com.example.data.remote.ElevenLabsTtsClient
import com.example.data.remote.FirebaseAuthManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

class VoiceOutputManager(
    private val context: Context,
    private val securePreferences: SecurePreferences
) {
    private val elevenLabsClient = ElevenLabsTtsClient(context)
    private val firebaseAuthManager = FirebaseAuthManager()
    private var androidTts: TextToSpeech? = null
    private var isTtsInitialized = false

    private var onCurrentSpeakFinished: (() -> Unit)? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.Main)

    init {
        initAndroidTts()
    }

    private fun initAndroidTts() {
        try {
            androidTts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isTtsInitialized = true
                    updateTtsLocale()
                    androidTts?.setPitch(1.05f)
                    androidTts?.setSpeechRate(1.0f)
                }
            }

            androidTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    val callback = onCurrentSpeakFinished
                    onCurrentSpeakFinished = null
                    scope.launch(Dispatchers.Main) {
                        callback?.invoke()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    val callback = onCurrentSpeakFinished
                    onCurrentSpeakFinished = null
                    scope.launch(Dispatchers.Main) {
                        callback?.invoke()
                    }
                }
            })
        } catch (_: Exception) {
            isTtsInitialized = false
        }
    }

    private fun updateTtsLocale() {
        if (!isTtsInitialized || androidTts == null) return
        val targetLocale = when (securePreferences.conversationLanguage) {
            SecurePreferences.LANG_ENGLISH -> Locale.US
            SecurePreferences.LANG_BENGALI -> Locale.forLanguageTag("bn-BD")
            SecurePreferences.LANG_HINDI -> Locale.forLanguageTag("hi-IN")
            SecurePreferences.LANG_SPANISH -> Locale.forLanguageTag("es-ES")
            SecurePreferences.LANG_ARABIC -> Locale.forLanguageTag("ar-SA")
            SecurePreferences.LANG_FRENCH -> Locale.FRANCE
            SecurePreferences.LANG_GERMAN -> Locale.GERMANY
            SecurePreferences.LANG_JAPANESE -> Locale.JAPAN
            SecurePreferences.LANG_CHINESE -> Locale.CHINA
            SecurePreferences.LANG_RUSSIAN -> Locale.forLanguageTag("ru-RU")
            SecurePreferences.LANG_PORTUGUESE -> Locale.forLanguageTag("pt-BR")
            SecurePreferences.LANG_URDU -> Locale.forLanguageTag("ur-PK")
            SecurePreferences.LANG_TURKISH -> Locale.forLanguageTag("tr-TR")
            SecurePreferences.LANG_INDONESIAN -> Locale.forLanguageTag("id-ID")
            else -> Locale.US // Banglish sounds clearest with English/multilingual phonetics
        }

        val result = androidTts?.setLanguage(targetLocale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            androidTts?.setLanguage(Locale.US)
        }
    }

    private fun cleanTextForSpeech(rawText: String): String {
        return rawText
            .replace(Regex("```[\\s\\S]*?```"), "Code snippet omitted for speech.")
            .replace(Regex("`([^`]+)`"), "$1")
            .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
            .replace(Regex("\\*([^*]+)\\*"), "$1")
            .replace(Regex("#+\\s*"), "")
            .replace(Regex("[-*•]\\s+"), "")
            .replace(Regex("\\[([^\\]]+)\\]\\([^)]+\\)"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun speak(text: String, forceSpeak: Boolean = false, onFinished: () -> Unit = {}) {
        if (!forceSpeak && !securePreferences.isAutoSpeakEnabled) {
            onFinished()
            return
        }

        stopSpeaking()
        _isSpeaking.value = true

        val cleaned = cleanTextForSpeech(text).ifBlank { text }
        val isElevenEnabled = securePreferences.isElevenLabsEnabled
        val voiceId = securePreferences.elevenLabsVoiceId

        if (isElevenEnabled) {
            scope.launch {
                val token = firebaseAuthManager.getFirebaseIdToken()
                val result = elevenLabsClient.synthesizeAndPlay(
                    firebaseIdToken = token,
                    voiceId = voiceId,
                    text = cleaned,
                    backendBaseUrl = securePreferences.backendBaseUrl,
                    apiKey = securePreferences.elevenLabsApiKey,
                    onCompletion = {
                        _isSpeaking.value = false
                        onFinished()
                    }
                )

                if (result.isFailure) {
                    fallbackSpeakWithAndroidTts(cleaned, onFinished)
                }
            }
        } else {
            fallbackSpeakWithAndroidTts(cleaned, onFinished)
        }
    }

    private fun fallbackSpeakWithAndroidTts(text: String, onFinished: () -> Unit) {
        try {
            if (isTtsInitialized && androidTts != null) {
                updateTtsLocale()
                _isSpeaking.value = true
                onCurrentSpeakFinished = onFinished
                val utteranceId = "haniya_${System.currentTimeMillis()}"
                androidTts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            } else {
                _isSpeaking.value = false
                onFinished()
            }
        } catch (_: Exception) {
            _isSpeaking.value = false
            onFinished()
        }
    }

    fun stopSpeaking() {
        onCurrentSpeakFinished = null
        elevenLabsClient.stopPlayback()
        try {
            if (isTtsInitialized) {
                androidTts?.stop()
            }
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
    }

    fun destroy() {
        stopSpeaking()
        try {
            androidTts?.shutdown()
            androidTts = null
        } catch (_: Exception) {
        }
    }
}
