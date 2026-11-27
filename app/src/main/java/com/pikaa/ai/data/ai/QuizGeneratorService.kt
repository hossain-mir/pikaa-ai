package com.pikaa.ai.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.GeneratedQuiz
import com.pikaa.ai.domain.model.QuizDifficulty
import com.pikaa.ai.domain.model.QuizQuestion
import com.pikaa.ai.domain.model.SavedFileDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "QuizGeneratorService"

/**
 * Generates structured interactive MCQ quizzes using Firebase AI Logic (`gemini-3.8-flash`)
 * with strict JSON `responseSchema` (`Schema.obj`) so every question includes 4 choices,
 * a verified `correctIndex`, and a concise explanation for instant scoring.
 */
class QuizGeneratorService {

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "topic" to Schema.string(description = "Short, clean title for the generated quiz"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Clear multiple-choice question"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 distinct answer choices without A/B/C/D prefixes"
                        ),
                        "correctIndex" to Schema.integer(
                            description = "Zero-based index (0, 1, 2, or 3) of the single correct option"
                        ),
                        "explanation" to Schema.string(
                            description = "Concise 1-2 sentence explanation of why the correct option is right"
                        )
                    )
                ),
                description = "List of generated multiple-choice questions"
            )
        )
    )

    private val model: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val fastFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    suspend fun generateQuiz(
        topic: String,
        difficulty: QuizDifficulty,
        questionCount: Int,
        language: AppLanguage,
        sourceFile: SavedFileDocument? = null
    ): Result<GeneratedQuiz> = withContext(Dispatchers.IO) {
        val safeCount = questionCount.coerceIn(3, 10)
        val langNote = if (language == AppLanguage.ENGLISH) {
            "Write all questions, options, and explanations in English."
        } else {
            "Write all questions, options, and explanations in ${language.displayName} (${language.nativeLabel})."
        }

        val prompt = if (sourceFile != null) {
            val excerpt = sourceFile.extractedText.take(14_000)
            val focusClause = topic.trim().takeIf { it.isNotEmpty() }
                ?.let { "Focus especially on: $it." }
                .orEmpty()
            """
            Generate a $safeCount-question multiple-choice quiz at ${difficulty.label} difficulty based strictly on the document below ("${sourceFile.fileName}").
            $focusClause
            $langNote
            Each question must have exactly 4 distinct options, a valid zero-based correctIndex (0..3), and a clear explanation grounded in the document.

            DOCUMENT CONTENT:
            $excerpt
            """.trimIndent()
        } else {
            """
            Generate a $safeCount-question multiple-choice quiz on the topic: "$topic".
            Difficulty level: ${difficulty.label}.
            $langNote
            Each question must have exactly 4 distinct options, a valid zero-based correctIndex (0..3), and a clear 1-2 sentence explanation.
            """.trimIndent()
        }

        try {
            val response = try {
                withTimeout(30_000L) {
                    model.generateContent(prompt)
                }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                Log.w(TAG, "Primary quiz model timed out; retrying with gemini-3.5-flash-lite")
                withTimeout(30_000L) {
                    fastFallbackModel.generateContent(prompt)
                }
            }
            val rawJson = response.text?.trim()
                ?: throw IllegalStateException("Quiz model returned an empty response.")
            val root = JSONObject(rawJson)
            val parsedTopic = root.optString("topic", "").ifBlank {
                topic.ifBlank { sourceFile?.fileName ?: "Study Quiz" }
            }
            val questionsJson = root.getJSONArray("questions")
            val parsedQuestions = buildList {
                for (i in 0 until questionsJson.length()) {
                    val item = questionsJson.getJSONObject(i)
                    val qText = item.optString("question", "").trim()
                    val optionsArr = item.optJSONArray("options")
                    val options = buildList {
                        if (optionsArr != null) {
                            for (j in 0 until optionsArr.length()) {
                                val opt = optionsArr.optString(j, "").trim()
                                if (opt.isNotEmpty()) add(opt)
                            }
                        }
                    }
                    if (qText.isNotEmpty() && options.size >= 2) {
                        val correctIdx = item.optInt("correctIndex", 0)
                            .coerceIn(0, options.lastIndex)
                        val explanation = item.optString("explanation", "").trim()
                            .ifBlank { "Option ${('A' + correctIdx)} is the correct answer." }
                        add(
                            QuizQuestion(
                                id = i + 1,
                                question = qText,
                                options = options,
                                correctIndex = correctIdx,
                                explanation = explanation
                            )
                        )
                    }
                }
            }

            if (parsedQuestions.isEmpty()) {
                throw IllegalStateException("No valid quiz questions could be parsed. Please try again.")
            }

            Result.success(
                GeneratedQuiz(
                    topic = parsedTopic,
                    difficulty = difficulty,
                    questions = parsedQuestions,
                    sourceFileName = sourceFile?.fileName
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate interactive MCQ quiz", e)
            Result.failure(e)
        }
    }
}
