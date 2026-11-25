package com.example.data.remote

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.example.data.local.SecurePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

class ElevenLabsTtsClient(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private var mediaPlayer: MediaPlayer? = null
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun synthesizeAndPlay(
        firebaseIdToken: String? = null,
        voiceId: String,
        text: String,
        backendBaseUrl: String = SecurePreferences.DEFAULT_SECURE_BACKEND_URL,
        apiKey: String = "",
        onCompletion: () -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            stopPlayback()

            val actualVoiceId = voiceId.ifBlank { "pNInz6obpgDQGcFmaJgB" }
            val cleanApiKey = SecurePreferences.sanitizeKey(apiKey)

            val request = if (cleanApiKey.isNotBlank()) {
                val directEndpoint = "https://api.elevenlabs.io/v1/text-to-speech/$actualVoiceId"
                val directPayload = JSONObject().apply {
                    put("text", text)
                    put("model_id", "eleven_multilingual_v2")
                }
                Request.Builder()
                    .url(directEndpoint)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "audio/mpeg")
                    .addHeader("xi-api-key", cleanApiKey)
                    .post(directPayload.toString().toRequestBody(jsonMediaType))
                    .build()
            } else {
                val cleanBaseUrl = if (backendBaseUrl.endsWith("/")) backendBaseUrl else "$backendBaseUrl/"
                val endpoint = "${cleanBaseUrl}voice/tts"
                val payload = JSONObject().apply {
                    put("text", text)
                    put("voiceId", actualVoiceId)
                }
                val cleanToken = firebaseIdToken?.trim().orEmpty().ifBlank {
                    FirebaseAuthManager.generateClientGatewayToken()
                }
                Request.Builder()
                    .url(endpoint)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "audio/mpeg")
                    .addHeader("Authorization", "Bearer $cleanToken")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
            }

            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                val errorBody = response.body?.string().orEmpty()
                val sanitized = SecurePreferences.sanitizeErrorMessage(errorBody)
                return@withContext Result.failure(IOException("Voice proxy error ${response.code}: $sanitized"))
            }

            val responseBody = response.body ?: return@withContext Result.failure(IOException("Empty audio stream"))
            val tempAudioFile = File(context.cacheDir, "pikaa_voice_temp.mp3")
            FileOutputStream(tempAudioFile).use { output ->
                responseBody.byteStream().copyTo(output)
            }

            withContext(Dispatchers.Main) {
                try {
                    val player = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                                .build()
                        )
                        setDataSource(tempAudioFile.absolutePath)
                        prepare()
                        setOnCompletionListener {
                            onCompletion()
                            it.release()
                            if (mediaPlayer === it) mediaPlayer = null
                        }
                        setOnErrorListener { mp, _, _ ->
                            mp.release()
                            if (mediaPlayer === mp) mediaPlayer = null
                            onCompletion()
                            true
                        }
                        start()
                    }
                    mediaPlayer = player
                } catch (e: Exception) {
                    onCompletion()
                    throw e
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            val sanitizedMsg = SecurePreferences.sanitizeErrorMessage(e.message)
            Result.failure(IOException(sanitizedMsg))
        }
    }

    fun stopPlayback() {
        try {
            mediaPlayer?.apply {
                if (isPlaying) {
                    stop()
                }
                release()
            }
            mediaPlayer = null
        } catch (_: Exception) {
            mediaPlayer = null
        }
    }

    fun isPlaying(): Boolean {
        return try {
            mediaPlayer?.isPlaying == true
        } catch (_: Exception) {
            false
        }
    }
}
