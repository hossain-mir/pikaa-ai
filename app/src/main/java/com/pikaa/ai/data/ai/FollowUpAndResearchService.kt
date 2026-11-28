package com.pikaa.ai.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.pikaa.ai.domain.model.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FollowUpResearchSvc"
private const val FAST_UTILITY_MODEL = "gemini-3.5-flash-lite"

/**
 * Lightweight structured-output Gemini helper powering:
 * 1. Smart Follow-up Question chips after every assistant reply.
 * 2. Step 1 of Deep Research Mode (breaking a query into focused web search sub-questions).
 */
class FollowUpAndResearchService {

    suspend fun generateFollowUpQuestions(
        userPrompt: String,
        assistantReply: String,
        language: AppLanguage
    ): List<String> = withContext(Dispatchers.IO) {
        if (userPrompt.isBlank() || assistantReply.isBlank()) return@withContext emptyList()

        val schema = Schema.obj(
            properties = mapOf(
                "suggestions" to Schema.array(
                    items = Schema.string(description = "A concise follow-up question under 58 characters"),
                    description = "Exactly 3 relevant follow-up questions the user might ask next"
                )
            )
        )

        val langNote = if (language == AppLanguage.ENGLISH) {
            "Write the 3 follow-up questions in the same language as the conversation."
        } else {
            "Write the 3 follow-up questions in ${language.displayName} (${language.nativeLabel}) unless the conversation is strictly in another language."
        }

        runCatching {
            withTimeout(12_000L) {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = FAST_UTILITY_MODEL,
                    generationConfig = generationConfig {
                        temperature = 0.6f
                        maxOutputTokens = 256
                        responseMimeType = "application/json"
                        responseSchema = schema
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    },
                    systemInstruction = content {
                        text(
                            "You generate 3 short, high-value clickable follow-up questions to continue a chat. " +
                                "Each question must be specific, actionable, under 58 characters, and avoid numbering. $langNote"
                        )
                    }
                )
                val promptText = buildString {
                    appendLine("User asked: ${userPrompt.take(450)}")
                    appendLine("Assistant replied: ${assistantReply.take(1200)}")
                    append("Return JSON with 3 concise follow-up questions.")
                }
                val raw = model.generateContent(promptText).text.orEmpty()
                parseStringArray(raw, "suggestions")
                    .map { it.trim().removePrefix("- ").removePrefix("• ").trim() }
                    .filter { it.length in 5..80 }
                    .distinctBy { it.lowercase() }
                    .take(3)
            }
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Follow-up generation skipped: ${err.message}")
            emptyList()
        }
    }

    suspend fun decomposeResearchQuery(
        query: String,
        language: AppLanguage
    ): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()

        val schema = Schema.obj(
            properties = mapOf(
                "sub_questions" to Schema.array(
                    items = Schema.string(description = "A focused web search sub-question"),
                    description = "3 distinct, complementary web research sub-questions covering key angles of the query"
                )
            )
        )

        val decomposed = runCatching {
            withTimeout(12_000L) {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = FAST_UTILITY_MODEL,
                    generationConfig = generationConfig {
                        temperature = 0.4f
                        maxOutputTokens = 280
                        responseMimeType = "application/json"
                        responseSchema = schema
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    },
                    systemInstruction = content {
                        text(
                            "Break the user's research topic into exactly 3 distinct, search-engine-friendly sub-questions " +
                                "covering: (1) core facts/overview, (2) recent trends/data or comparisons, and (3) practical impact or pros/cons. " +
                                "Keep each sub-question concise (under 90 characters) and suitable for web search."
                        )
                    }
                )
                val raw = model.generateContent(
                    "Research topic (preferred language: ${language.displayName}): $clean"
                ).text.orEmpty()
                parseStringArray(raw, "sub_questions")
                    .map { it.trim() }
                    .filter { it.length >= 6 }
                    .distinctBy { it.lowercase() }
                    .take(3)
            }
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Research decomposition fallback triggered: ${err.message}")
            emptyList()
        }
        currentCoroutineContext().ensureActive()

        if (decomposed.size >= 2) {
            decomposed
        } else {
            listOf(
                clean,
                "$clean key facts and statistics",
                "$clean comparison pros and cons"
            )
        }
    }

    private fun parseStringArray(rawJson: String, key: String): List<String> {
        val cleaned = rawJson
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val obj = JSONObject(cleaned)
        val arr = obj.optJSONArray(key) ?: return emptyList()
        val items = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val value = arr.optString(i, "").trim()
            if (value.isNotEmpty()) items.add(value)
        }
        return items
    }
}
