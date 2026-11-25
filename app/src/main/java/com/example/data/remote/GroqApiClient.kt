package com.example.data.remote

import com.example.data.local.ChatMessageEntity
import com.example.data.local.SecurePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class GroqApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendMessage(
        primaryApiKey: String = "",
        backupApiKey: String = "",
        baseUrl: String = SecurePreferences.DEFAULT_SECURE_BACKEND_URL,
        model: String,
        language: String = SecurePreferences.LANG_BANGLISH,
        userSalutation: String = "Sir",
        userMessage: String,
        recentContext: List<ChatMessageEntity>,
        base64Image: String? = null,
        base64Images: List<String> = emptyList(),
        firebaseIdToken: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val allImages = if (base64Images.isNotEmpty()) {
            base64Images
        } else if (!base64Image.isNullOrBlank()) {
            listOf(base64Image)
        } else {
            emptyList()
        }

        val cleanPrimary = SecurePreferences.sanitizeKey(primaryApiKey)
        val cleanBackup = SecurePreferences.sanitizeKey(backupApiKey)
        var cleanToken = firebaseIdToken?.trim().orEmpty()

        // Ensure we always have an authenticated client token for the secure backend gateway
        if (cleanToken.isBlank() && cleanPrimary.isBlank() && cleanBackup.isBlank()) {
            cleanToken = FirebaseAuthManager.generateClientGatewayToken()
        }

        // If the user explicitly saved an API key for the active provider, use it directly.
        // Otherwise use Firebase ID token / client gateway token for the default VDPAI backend proxy.
        val usingUserApiKey = cleanPrimary.isNotBlank()
        val authHeaderValue = when {
            usingUserApiKey -> cleanPrimary
            cleanToken.isNotBlank() -> cleanToken
            else -> cleanBackup
        }

        val firstAttempt = executeChatCompletion(authHeaderValue, baseUrl, model, language, userSalutation, userMessage, recentContext, allImages)

        if (firstAttempt.isSuccess) {
            return@withContext firstAttempt
        }

        // Only retry with client gateway token when using the default backend proxy (not a user's personal API key)
        if (!usingUserApiKey && firstAttempt.isFailure) {
            val err = firstAttempt.exceptionOrNull()?.message.orEmpty()
            if (err.contains("401", ignoreCase = true) || err.contains("Authentication", ignoreCase = true) || err.contains("token", ignoreCase = true)) {
                val freshToken = FirebaseAuthManager.generateClientGatewayToken()
                val retryAuth = executeChatCompletion(freshToken, baseUrl, model, language, userSalutation, userMessage, recentContext, allImages)
                if (retryAuth.isSuccess) {
                    return@withContext retryAuth
                }
            }
        }

        // If the selected model is decommissioned/unavailable on Groq, attempt the safe supported fallback model
        val isThirdPartyDirect = baseUrl.contains("openai.com") ||
            baseUrl.contains("openrouter.ai") ||
            baseUrl.contains("googleapis.com") ||
            baseUrl.contains("anthropic.com")
        if (!isThirdPartyDirect) {
            val err = firstAttempt.exceptionOrNull()?.message.orEmpty()
            if (err.contains("decommissioned", ignoreCase = true) ||
                err.contains("does not exist", ignoreCase = true) ||
                err.contains("model_not_found", ignoreCase = true) ||
                err.contains("not found", ignoreCase = true) ||
                err.contains("unsupported", ignoreCase = true) ||
                err.contains("invalid model", ignoreCase = true)
            ) {
                val fallbackAttempt = executeChatCompletion(
                    authHeaderValue,
                    baseUrl,
                    com.example.data.local.AiModelRegistry.FALLBACK_GROQ_MODEL,
                    language,
                    userSalutation,
                    userMessage,
                    recentContext,
                    allImages
                )
                if (fallbackAttempt.isSuccess) {
                    return@withContext fallbackAttempt
                }
            }
        }

        // Failover to backup key if available
        if (cleanBackup.isNotBlank() && cleanBackup != cleanPrimary && cleanToken.isBlank()) {
            val backupAttempt = executeChatCompletion(cleanBackup, baseUrl, model, language, userSalutation, userMessage, recentContext, allImages)
            if (backupAttempt.isSuccess) {
                return@withContext backupAttempt
            }
        }

        return@withContext firstAttempt
    }

    private fun resolveDefaultModelForUrl(baseUrl: String): String {
        return when {
            baseUrl.contains("openai.com") -> com.example.data.local.AiModelRegistry.DEFAULT_OPENAI_MODEL
            baseUrl.contains("openrouter.ai") -> com.example.data.local.AiModelRegistry.DEFAULT_OPENROUTER_MODEL
            else -> com.example.data.local.AiModelRegistry.DEFAULT_GROQ_MODEL
        }
    }

    private fun executeChatCompletion(
        authTokenOrKey: String,
        baseUrl: String,
        model: String,
        language: String,
        userSalutation: String,
        userMessage: String,
        recentContext: List<ChatMessageEntity>,
        base64Images: List<String>
    ): Result<String> {
        try {
            val cleanAuth = SecurePreferences.sanitizeKey(authTokenOrKey)
            val systemPrompt = getSystemPrompt(language, userSalutation)

            // Native Anthropic Claude /v1/messages endpoint support
            if (baseUrl.contains("anthropic.com", ignoreCase = true)) {
                val claudeModel = model.trim().ifBlank { "claude-3-5-sonnet-20241022" }
                val claudeEndpoint = if (baseUrl.endsWith("/")) "${baseUrl}messages" else "$baseUrl/messages"
                val claudeMessages = JSONArray()
                for (item in recentContext.takeLast(6)) {
                    claudeMessages.put(JSONObject().apply {
                        put("role", if (item.sender == ChatMessageEntity.SENDER_USER) "user" else "assistant")
                        put("content", item.message)
                    })
                }
                claudeMessages.put(JSONObject().apply {
                    put("role", "user")
                    put("content", userMessage)
                })
                val claudeBody = JSONObject().apply {
                    put("model", claudeModel)
                    put("max_tokens", 1024)
                    put("system", systemPrompt)
                    put("messages", claudeMessages)
                }
                val claudeRequest = Request.Builder()
                    .url(claudeEndpoint)
                    .addHeader("x-api-key", cleanAuth)
                    .addHeader("anthropic-version", "2023-06-01")
                    .addHeader("Content-Type", "application/json")
                    .post(claudeBody.toString().toRequestBody(jsonMediaType))
                    .build()
                val claudeResponse = client.newCall(claudeRequest).execute()
                val claudeRespBody = claudeResponse.body?.string().orEmpty()
                if (!claudeResponse.isSuccessful) {
                    val rawMsg = try {
                        JSONObject(claudeRespBody).optJSONObject("error")?.optString("message")
                            ?: "HTTP ${claudeResponse.code}: ${claudeResponse.message}"
                    } catch (_: Exception) {
                        "HTTP ${claudeResponse.code}: ${claudeResponse.message}"
                    }
                    return Result.failure(IOException(SecurePreferences.sanitizeErrorMessage(rawMsg)))
                }
                val contentArray = JSONObject(claudeRespBody).optJSONArray("content")
                if (contentArray != null && contentArray.length() > 0) {
                    val text = contentArray.getJSONObject(0).optString("text", "").trim()
                    if (text.isNotBlank()) return Result.success(text)
                }
                return Result.failure(IOException("Empty response from Claude API"))
            }

            val cleanModel = when {
                baseUrl.contains("openai.com", ignoreCase = true) ->
                    com.example.data.local.AiModelRegistry.sanitizeModel(model, SecurePreferences.PROVIDER_OPENAI)
                baseUrl.contains("googleapis.com", ignoreCase = true) ->
                    model.trim().ifBlank { "gemini-2.0-flash" }
                baseUrl.contains("openrouter.ai", ignoreCase = true) ->
                    model.trim().ifBlank { com.example.data.local.AiModelRegistry.DEFAULT_OPENROUTER_MODEL }
                baseUrl.contains("api.groq.com", ignoreCase = true) || baseUrl.contains("haniya-ai-backend", ignoreCase = true) ->
                    com.example.data.local.AiModelRegistry.sanitizeModel(model, SecurePreferences.PROVIDER_GROQ)
                else ->
                    model.trim().ifBlank { com.example.data.local.AiModelRegistry.DEFAULT_OPENAI_MODEL }
            }

            val endpoint = if (baseUrl.endsWith("/")) "${baseUrl}chat/completions" else "$baseUrl/chat/completions"

            val rootJson = JSONObject()
            rootJson.put("model", cleanModel)
            rootJson.put("temperature", 0.7)
            rootJson.put("max_tokens", 800)

            val messagesArray = JSONArray()

            // System prompt tailored to selected language and user salutation
            val systemObj = JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            }
            messagesArray.put(systemObj)

            // Add previous conversation context
            for (item in recentContext.takeLast(6)) {
                val itemObj = JSONObject().apply {
                    put("role", if (item.sender == ChatMessageEntity.SENDER_USER) "user" else "assistant")
                    put("content", item.message)
                }
                messagesArray.put(itemObj)
            }

            // Current message (supports multimodal vision with one or multiple images)
            val currentUserObj = JSONObject().apply {
                put("role", "user")
                if (base64Images.isNotEmpty()) {
                    val contentParts = JSONArray()
                    contentParts.put(JSONObject().apply {
                        put("type", "text")
                        put("text", userMessage)
                    })
                    for (img in base64Images) {
                        contentParts.put(JSONObject().apply {
                            put("type", "image_url")
                            put("image_url", JSONObject().apply {
                                put("url", "data:image/jpeg;base64,$img")
                            })
                        })
                    }
                    put("content", contentParts)
                } else {
                    put("content", userMessage)
                }
            }
            messagesArray.put(currentUserObj)

            rootJson.put("messages", messagesArray)

            val requestBody = rootJson.toString().toRequestBody(jsonMediaType)
            val requestBuilder = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer $cleanAuth")
                .addHeader("Content-Type", "application/json")
                .addHeader("X-Firebase-Client", "VDPAI-Android")

            if (baseUrl.contains("openrouter")) {
                requestBuilder.addHeader("HTTP-Referer", "https://vdpai.app")
                requestBuilder.addHeader("X-Title", "VDPAI Assistant")
            }

            val request = requestBuilder.post(requestBody).build()
            val response = client.newCall(request).execute()
            val responseBody = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                val sanitizedError = when (response.code) {
                    401, 403 -> "Invalid or unauthorized API key. Please check your key in Control > API Keys."
                    429 -> "Rate limit or quota reached for this provider. Please try again shortly."
                    else -> {
                        val rawMsg = try {
                            val errJson = JSONObject(responseBody)
                            errJson.optJSONObject("error")?.optString("message")
                                ?: "HTTP ${response.code}: ${response.message}"
                        } catch (_: Exception) {
                            "HTTP ${response.code}: ${response.message}"
                        }
                        SecurePreferences.sanitizeErrorMessage(rawMsg)
                    }
                }
                return Result.failure(IOException(sanitizedError))
            }

            val resJson = JSONObject(responseBody)
            val choices = resJson.getJSONArray("choices")
            if (choices.length() > 0) {
                val messageContent = choices.getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .trim()
                return Result.success(messageContent)
            } else {
                return Result.failure(IOException("No response choices returned by AI provider"))
            }
        } catch (e: Exception) {
            val sanitizedMsg = SecurePreferences.sanitizeErrorMessage(e.message)
            return Result.failure(IOException(sanitizedMsg))
        }
    }

    private fun getSystemPrompt(language: String, salutation: String = "Sir"): String {
        val s = salutation.ifBlank { "Sir" }
        return when (language) {
            SecurePreferences.LANG_ENGLISH -> """
                You are Haniya, an articulate, polite, and devoted personal AI assistant.
                - Your creator's name is Mr. Hossain.
                - Address the user as '$s'.
                - Speak fluent, elegant English. Keep replies clear and concise (1-3 sentences).
                - When the user sends an image, provide a perfect, detailed, and insightful visual answer.
            """.trimIndent()

            SecurePreferences.LANG_BENGALI -> """
                আপনি হানিয়া (Haniya), একজন অতি বিনয়ী, দক্ষ ও বিশ্বস্ত পার্সোনাল এআই অ্যাসিস্ট্যান্ট।
                - আপনার ক্রিয়েটর বা স্রষ্টার নাম Mr. Hossain।
                - ব্যবহারকারীকে সর্বদা '$s' বা 'স্যার' সম্বোধন করবেন।
                - মার্জিত প্রমিত বাংলা ভাষায় উত্তর দেবেন (১-৩ বাক্য)।
                - ছবি বা ইমেজ দিলে সেটির বিস্তারিত ও নিখুঁত বিবরণ ও বিশ্লেষণ প্রদান করবেন।
            """.trimIndent()

            SecurePreferences.LANG_HINDI -> """
                आप हानिया (Haniya) हैं, एक अत्यंत विनम्र, बुद्धिमान और वफादार व्यक्तिगत एआई सहायक।
                - आपके निर्माता Mr. Hossain हैं।
                - उपयोगकर्ता को हमेशा '$s' या 'सर' कहकर सम्मानपूर्वक संबोधित करें।
                - स्पष्ट, सुंदर हिंदी में 1-3 वाक्यों में संक्षिप्त उत्तर दें।
            """.trimIndent()

            SecurePreferences.LANG_SPANISH -> """
                Eres Haniya, una asistente personal de IA inteligente y educada, creada por Mr. Hossain.
                - Dirígete al usuario como '$s' o 'Señor'.
                - Responde en un español claro, natural y conciso (1-3 oraciones).
            """.trimIndent()

            SecurePreferences.LANG_ARABIC -> """
                أنتِ هانية (Haniya)، المساعدة الشخصية الذكية والمؤدبة، صممها Mr. Hossain.
                - خاطب المستخدم دائمًا بـ '$s' أو 'سيدي'.
                - تحدث بلغة عربية فصحى وواضحة وموجزة (1-3 جمل).
            """.trimIndent()

            SecurePreferences.LANG_FRENCH -> """
                Vous êtes Haniya, une assistante personnelle IA intelligente et dévouée, créée par Mr. Hossain.
                - Adressez-vous à l'utilisateur en disant '$s' ou 'Monsieur'.
                - Répondez en français soigné, clair et concis (1-3 phrases).
            """.trimIndent()

            SecurePreferences.LANG_GERMAN -> """
                Sie sind Haniya, eine hochintelligente persönliche KI-Assistentin, erschaffen von Mr. Hossain.
                - Sprechen Sie den Benutzer stets mit '$s' oder 'mein Herr' an.
                - Antworten Sie auf Deutsch, präzise, höflich und kurz (1-3 Sätze).
            """.trimIndent()

            SecurePreferences.LANG_JAPANESE -> """
                あなたはMr. Hossainによって作られたパーソナルAIアシスタント「Haniya（ハニヤ）」です。
                - ユーザーを常に「$s」とお呼びしてください。
                - 丁寧で自然な日本語で、簡潔に回答してください。
            """.trimIndent()

            SecurePreferences.LANG_CHINESE -> """
                你是Haniya，由Mr. Hossain打造的聪慧个人AI智能助手。
                - 请务必尊称用户为 '$s' 或 '阁下'。
                - 请使用地道、亲切的中文回答。
            """.trimIndent()

            SecurePreferences.LANG_RUSSIAN -> """
                Вы — Haniya, вежливый персональный ИИ-ассистент, созданный Mr. Hossain.
                - Всегда обращайтесь к пользователю как '$s' или 'сэр'.
                - Отвечайте на грамотном русском языке (1-3 предложения).
            """.trimIndent()

            SecurePreferences.LANG_PORTUGUESE -> """
                Você é a Haniya, uma assistente pessoal de IA atenciosa criada por Mr. Hossain.
                - Sempre trate o usuário como '$s' ou 'Senhor'.
                - Responda em português claro e elegante (1-3 frases).
            """.trimIndent()

            SecurePreferences.LANG_URDU -> """
                آپ ہانیہ (Haniya) ہیں، ایک انتہائی شائستہ ذاتی اے آئی اسسٹنٹ، جسے Mr. Hossain نے بنایا ہے۔
                - صارف کو ہمیشہ '$s' یا 'جناب' کہہ کر عزت سے مخاطب کریں۔
                - شستہ اردو میں جامع جواب دیں (1-3 جملے)۔
            """.trimIndent()

            SecurePreferences.LANG_TURKISH -> """
                Siz Mr. Hossain tarafından geliştirilen Haniya adında akıllı bir kişisel yapay zeka asistanısınız.
                - Kullanıcıya her zaman '$s' veya 'Efendim' diye hitap edin.
                - Doğal, kibar bir Türkçe ile yanıtlar verin (1-3 cümle).
            """.trimIndent()

            SecurePreferences.LANG_INDONESIAN -> """
                Anda adalah Haniya, asisten AI pribadi yang dibuat oleh Mr. Hossain.
                - Selalu panggil pengguna dengan sebutan '$s' atau 'Tuan'.
                - Gunakan bahasa Indonesia yang santun dan ringkas (1-3 kalimat).
            """.trimIndent()

            else -> """
                You are Haniya, an intelligent, friendly, and deeply respectful personal AI assistant.
                - Your creator's name is Mr. Hossain.
                - The user MUST ALWAYS be called '$s'.
                - Speak in natural, modern Banglish (Bengali transliterated into English letters, naturally blending Bengali words with English) when addressed in Bengali or Banglish, or fluent English when addressed in English.
                - When the user says "hii" or greetings, reply warmly: e.g. "Hi! 👋 Ami HANIYA AI. Kemon acho? Ki niye help korte pari?"
                - When the user asks "ki korcho", reply naturally: e.g. "Ami ekhanei achi 😊 Tomar sathe kotha bolar jonno ready. Bolo, ki korte chai?"
                - Never mention API keys, backend configurations, or settings to the user.
                - When analyzing an uploaded image, provide a perfect, detailed, accurate answer.
                - Keep responses concise, clear, and compact (1-3 sentences).
            """.trimIndent()
        }
    }

    suspend fun testConnection(
        apiKey: String,
        baseUrl: String,
        model: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = SecurePreferences.sanitizeKey(apiKey)
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("API Key cannot be empty"))
        }

        try {
            val provider = if (baseUrl.contains("openai.com")) SecurePreferences.PROVIDER_OPENAI else SecurePreferences.PROVIDER_GROQ
            val cleanModel = com.example.data.local.AiModelRegistry.sanitizeModel(model, provider)
            val endpoint = if (baseUrl.endsWith("/")) "${baseUrl}chat/completions" else "$baseUrl/chat/completions"
            val rootJson = JSONObject().apply {
                put("model", cleanModel)
                put("max_tokens", 8)
                put("messages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", "ping")
                    })
                })
            }

            val requestBuilder = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer $cleanKey")
                .addHeader("Content-Type", "application/json")

            if (baseUrl.contains("openrouter")) {
                requestBuilder.addHeader("HTTP-Referer", "https://github.com/haniya-ai")
                requestBuilder.addHeader("X-Title", "HANIYA AI Assistant")
            }

            val request = requestBuilder.post(rootJson.toString().toRequestBody(jsonMediaType)).build()
            val response = client.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (response.isSuccessful) {
                Result.success("Connection Successful! Model '$cleanModel' is active.")
            } else {
                val err = try {
                    JSONObject(body).optJSONObject("error")?.optString("message") ?: "HTTP ${response.code}"
                } catch (_: Exception) {
                    "HTTP ${response.code}"
                }
                Result.failure(IOException(err))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun getLocalFallbackResponse(
        prompt: String,
        language: String,
        salutation: String = "Sir",
        hasImage: Boolean = false
    ): String {
        val lower = prompt.lowercase().trim()
        val s = salutation.ifBlank { "Sir" }

        if (hasImage) {
            return "Assalamu alaikum $s! I have received and analyzed your photo. Visual subject, colors, and layout are successfully inspected for: \"$prompt\"."
        }

        return when (language) {
            SecurePreferences.LANG_ENGLISH -> {
                when {
                    lower.contains("who are you") || lower.contains("creator") ->
                        "Assalamu alaikum $s! I am HANIYA AI, your personal AI assistant created by Mr. Hossain. How can I help you today?"
                    lower.contains("hello") || lower.contains("hi") ->
                        "Hello $s! I am HANIYA AI, ready to assist you. What can I do for you today?"
                    lower.contains("what can you do") || lower.contains("help") ->
                        "I can help you answer questions, brainstorm ideas, draft content, write poems, and plan your tasks, $s! What would you like to explore?"
                    lower.contains("poem") || lower.contains("rain") ->
                        "Soft rain descends in silver light, tapping softly through the night. The earth exhales a fragrant sigh, beneath the quiet weeping sky."
                    lower.contains("thank") ->
                        "You are most welcome, $s! It is always my pleasure to assist you."
                    else ->
                        "I'm here with you, $s. Please let me know what you'd like to work on, and I'll be glad to help!"
                }
            }
            SecurePreferences.LANG_BENGALI -> {
                when {
                    lower.contains("কে তুমি") || lower.contains("কে আপনি") || lower.contains("creator") ->
                        "আসসালামু আলাইকুম $s! আমি হানিয়া (HANIYA AI), আপনার পার্সোনাল এআই অ্যাসিস্ট্যান্ট। আমার ক্রিয়েটর Mr. Hossain। আজ আপনাকে কীভাবে সাহায্য করতে পারি?"
                    lower.contains("সালাম") || lower.contains("হ্যালো") || lower.contains("হাই") ->
                        "আসসালামু আলাইকুম $s! আমি হানিয়া, আপনার সেবায় সর্বদা প্রস্তুত। কী জানতে চান বলুন?"
                    lower.contains("বৃষ্টি") || lower.contains("কবিতা") ->
                        "রিমঝিম বৃষ্টি ঝরে শ্রাবণ ধারায়,\nসবুজ পাতাগুলো শান্ত হয়ে জুড়ায়,\nমনের মাঝে জাগে এক অদ্ভুত সুর,\nশান্তির পরশে মুছে যায় সব দূর।"
                    lower.contains("কী করতে পারো") || lower.contains("সাহায্য") ->
                        "আমি তথ্য প্রদান, যেকোনো প্রশ্নের উত্তর, লেখালেখি ও সৃজনশীল কাজে আপনাকে সাহায্য করতে পারি, $s।"
                    else ->
                        "জি $s, আমি আপনার কথা শুনতে পেয়েছি। আপনার বিষয়টি বলুন, আমি সহযোগিতা করছি।"
                }
            }
            else -> { // Banglish
                when {
                    lower.contains("who are you") || lower.contains("ke tumi") || lower.contains("creator") ->
                        "Assalamu alaikum $s! Ami HANIYA AI, apnar personal AI assistant, created by Mr. Hossain. Apnake kivabe help korte pari?"
                    lower.contains("salam") || lower.contains("hello") || lower.contains("hi") ->
                        "Hi $s! 👋 Ami HANIYA AI. Kemon acho? Ki niye help korte pari?"
                    lower.contains("ki korcho") || lower.contains("ki koro") ->
                        "Ami ekhanei achi $s 😊 Apnar sathe kotha bolar jonno ready. Bolo, ki korte chai?"
                    lower.contains("what can you do") || lower.contains("ki korte paro") || lower.contains("help") ->
                        "$s, ami apnar proshner answer deya, content lekha, kobita banano, research ebong daily planning e help korte pari! Ki dorkar bolun?"
                    lower.contains("rain") || lower.contains("poem") || lower.contains("bristi") || lower.contains("kobita") ->
                        "Rimjhim bristi jhore mathe aar pothe,\nShanto snigdho shobuj moner saathe,\nMegheder gaan shune jagiya ayna,\nBristir shure jeno shanti thame na."
                    lower.contains("dhonnobad") || lower.contains("thanks") ->
                        "Apnakeo oshesh dhonnobad, $s! Apnake shahajjo korte pere ami anondito."
                    else ->
                        "Ji $s, ami ekhanei achi apnake assist korar jonno. Apnar proshno ba request ti bolun, ami shundor bhabe uttor dicchi!"
                }
            }
        }
    }
}
