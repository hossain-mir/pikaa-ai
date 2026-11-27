package com.pikaa.ai.data.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import androidx.core.content.ContextCompat
import com.pikaa.ai.domain.model.VadCapabilityStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.log10
import kotlin.math.sqrt

private const val TAG = "VoiceActivityDetector"

/**
 * Low-latency Voice Activity Detector backed by Android [AudioRecord] with hardware
 * [AcousticEchoCanceler] & [NoiseSuppressor] when supported on the device.
 *
 * Designed for:
 * 1) Detecting human voice barge-in while TTS is playing (only when hardware AEC is available
 *    so speaker output doesn't falsely trigger interruption).
 * 2) Detecting speech onset / ambient energy smoothly with zero crashes and automatic graceful
 *    fallback to [android.speech.SpeechRecognizer] on emulators or restricted OEM hardware.
 */
class VoiceActivityDetector(
    context: Context
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var monitorJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null

    private val _status = MutableStateFlow(probeInitialCapabilities())
    val status: StateFlow<VadCapabilityStatus> = _status.asStateFlow()

    private val _energyLevel = MutableStateFlow(0f)
    val energyLevel: StateFlow<Float> = _energyLevel.asStateFlow()

    fun refreshCapabilities() {
        val current = _status.value
        val probed = probeInitialCapabilities()
        _status.value = probed.copy(
            isActive = current.isActive,
            speechDetected = current.speechDetected,
            noiseFloorDb = current.noiseFloorDb
        )
    }

    private fun probeInitialCapabilities(): VadCapabilityStatus {
        val hasPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val minBuf = runCatching {
            AudioRecord.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        }.getOrDefault(AudioRecord.ERROR_BAD_VALUE)

        val aecAvailable = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)
        val nsAvailable = runCatching { NoiseSuppressor.isAvailable() }.getOrDefault(false)
        return VadCapabilityStatus(
            audioRecordSupported = hasPerm && minBuf > 0,
            hardwareAecAvailable = aecAvailable,
            noiseSuppressorAvailable = nsAvailable
        )
    }

    @SuppressLint("MissingPermission")
    fun startBargeInMonitoring(
        sensitivity: Float,
        onSpeechOnset: () -> Unit
    ) {
        stopMonitoring()

        val hasPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            _status.value = _status.value.copy(audioRecordSupported = false, isActive = false)
            return
        }

        val aecAvailable = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)
        if (!aecAvailable) {
            // Without hardware AEC, TTS playback would loop back into the mic and self-interrupt.
            _status.value = _status.value.copy(
                hardwareAecAvailable = false,
                isActive = false,
                speechDetected = false
            )
            return
        }

        val minBufferBytes = runCatching {
            AudioRecord.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        }.getOrDefault(AudioRecord.ERROR_BAD_VALUE)

        if (minBufferBytes <= 0) {
            _status.value = _status.value.copy(audioRecordSupported = false, isActive = false)
            return
        }

        val frameSamples = SAMPLE_RATE_HZ / 50 // 20 ms frame (320 samples)
        val bufferSize = maxOf(minBufferBytes, frameSamples * 4 * 2)

        monitorJob = scope.launch {
            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    runCatching { recorder.release() }
                    _status.value = _status.value.copy(audioRecordSupported = false, isActive = false)
                    return@launch
                }

                audioRecord = recorder
                val sessionId = recorder.audioSessionId

                val aecAttached = runCatching {
                    if (AcousticEchoCanceler.isAvailable()) {
                        AcousticEchoCanceler.create(sessionId)?.also {
                            it.enabled = true
                            echoCanceler = it
                        } != null
                    } else {
                        false
                    }
                }.getOrDefault(false)

                val nsAttached = runCatching {
                    if (NoiseSuppressor.isAvailable()) {
                        NoiseSuppressor.create(sessionId)?.also {
                            it.enabled = true
                            noiseSuppressor = it
                        } != null
                    } else {
                        false
                    }
                }.getOrDefault(false)

                if (!aecAttached) {
                    releaseAudioEffectsAndRecord()
                    _status.value = _status.value.copy(
                        hardwareAecAvailable = false,
                        isActive = false
                    )
                    return@launch
                }

                recorder.startRecording()
                _status.value = _status.value.copy(
                    audioRecordSupported = true,
                    hardwareAecAvailable = true,
                    noiseSuppressorAvailable = nsAttached,
                    isActive = true,
                    speechDetected = false
                )

                val samples = ShortArray(frameSamples)
                var noiseFloorDb = -48f
                var consecutiveSpeechFrames = 0
                var onsetTriggered = false
                // Higher sensitivity -> lower margin above ambient noise floor needed to trigger barge-in
                val thresholdMarginDb = 17f - (sensitivity.coerceIn(0.2f, 0.9f) * 9f) // ~9dB to ~15dB
                val minAbsoluteSpeechDb = -34f

                // Warm up 120ms so initial AEC adaptation doesn't falsely spike
                var warmupFrames = 6

                while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val readCount = recorder.read(samples, 0, samples.size)
                    if (readCount <= 0) continue

                    val rmsDb = computeRmsDb(samples, readCount)
                    val normalized = ((rmsDb + 58f) / 42f).coerceIn(0.03f, 1f)
                    _energyLevel.value = normalized

                    if (warmupFrames > 0) {
                        warmupFrames--
                        noiseFloorDb = (noiseFloorDb * 0.7f) + (rmsDb * 0.3f)
                        continue
                    }

                    val triggerThreshold = maxOf(minAbsoluteSpeechDb, noiseFloorDb + thresholdMarginDb)
                    val isSpeechFrame = rmsDb > triggerThreshold

                    if (isSpeechFrame) {
                        consecutiveSpeechFrames++
                        _status.value = _status.value.copy(
                            speechDetected = true,
                            noiseFloorDb = noiseFloorDb
                        )
                        // ~140ms (7 frames * 20ms) sustained voice energy confirms real human barge-in
                        if (!onsetTriggered && consecutiveSpeechFrames >= 7) {
                            onsetTriggered = true
                            onSpeechOnset()
                            break
                        }
                    } else {
                        consecutiveSpeechFrames = (consecutiveSpeechFrames - 1).coerceAtLeast(0)
                        // Slowly track background noise floor only during silence
                        noiseFloorDb = (noiseFloorDb * 0.94f) + (rmsDb.coerceAtMost(-26f) * 0.06f)
                        if (consecutiveSpeechFrames == 0) {
                            _status.value = _status.value.copy(
                                speechDetected = false,
                                noiseFloorDb = noiseFloorDb
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "VAD monitoring unavailable; falling back to SpeechRecognizer", e)
                _status.value = _status.value.copy(
                    isActive = false,
                    speechDetected = false
                )
            } finally {
                _energyLevel.value = 0f
                _status.value = _status.value.copy(isActive = false, speechDetected = false)
                releaseAudioEffectsAndRecord()
            }
        }
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
        _energyLevel.value = 0f
        _status.value = _status.value.copy(isActive = false, speechDetected = false)
        releaseAudioEffectsAndRecord()
    }

    fun release() {
        stopMonitoring()
        scope.cancel()
    }

    private fun releaseAudioEffectsAndRecord() {
        runCatching { echoCanceler?.release() }
        echoCanceler = null
        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null
        runCatching {
            if (audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                audioRecord?.stop()
            }
            audioRecord?.release()
        }
        audioRecord = null
    }

    private fun computeRmsDb(buffer: ShortArray, count: Int): Float {
        if (count <= 0) return -60f
        var sumSq = 0.0
        for (i in 0 until count) {
            val normalizedSample = buffer[i] / 32768.0
            sumSq += normalizedSample * normalizedSample
        }
        val rms = sqrt(sumSq / count).coerceAtLeast(1e-6)
        return (20.0 * log10(rms)).toFloat().coerceIn(-65f, 0f)
    }

    companion object {
        private const val SAMPLE_RATE_HZ = 16_000
    }
}
