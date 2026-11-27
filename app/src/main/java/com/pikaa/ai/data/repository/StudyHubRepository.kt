package com.pikaa.ai.data.repository

import android.content.Context
import android.net.Uri
import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.ai.QuizGeneratorService
import com.pikaa.ai.data.files.DocumentTextExtractor
import com.pikaa.ai.data.local.PikaaDao
import com.pikaa.ai.data.local.SavedFileEntity
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatCategory
import com.pikaa.ai.domain.model.CodingAction
import com.pikaa.ai.domain.model.CodingLanguage
import com.pikaa.ai.domain.model.GeneratedQuiz
import com.pikaa.ai.domain.model.QuizDifficulty
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.SavedFileDocument
import com.pikaa.ai.domain.model.StudyMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private const val MAX_FILE_PROMPT_CONTEXT_CHARS = 18_000

class StudyHubRepository(
    private val dao: PikaaDao,
    private val aiProvider: AiProvider,
    private val chatRepository: ChatRepository,
    private val quizGeneratorService: QuizGeneratorService = QuizGeneratorService()
) {
    fun observeSavedFiles(): Flow<List<SavedFileDocument>> =
        dao.observeAllSavedFiles().map { list -> list.map { it.toDomain() } }

    suspend fun importDocumentFromUri(
        context: Context,
        uri: Uri
    ): Result<SavedFileDocument> {
        val extracted = DocumentTextExtractor.extractFromUri(context, uri)
        return extracted.map { payload ->
            val entity = SavedFileEntity(
                id = UUID.randomUUID().toString(),
                fileName = payload.fileName,
                mimeType = payload.mimeType,
                fileSizeBytes = payload.fileSizeBytes,
                pageCount = payload.pageCount,
                extractedText = payload.extractedText,
                summary = null,
                createdAt = System.currentTimeMillis()
            )
            dao.upsertSavedFile(entity)
            entity.toDomain()
        }
    }

    suspend fun saveFileSummary(fileId: String, summary: String) {
        if (summary.isBlank()) return
        dao.updateSavedFileSummary(fileId, summary.trim())
    }

    suspend fun deleteSavedFile(fileId: String) {
        dao.deleteSavedFileById(fileId)
    }

    fun streamFileSummary(
        file: SavedFileDocument,
        language: AppLanguage
    ): Flow<String> {
        val excerpt = file.extractedText.take(MAX_FILE_PROMPT_CONTEXT_CHARS)
        val truncatedNote = if (file.extractedText.length > MAX_FILE_PROMPT_CONTEXT_CHARS) {
            "\n[Note: Document excerpt truncated to first $MAX_FILE_PROMPT_CONTEXT_CHARS characters.]"
        } else {
            ""
        }
        val prompt = """
            Provide a thorough, well-structured Markdown summary of the document "${file.fileName}".
            Include:
            - **Executive Overview** (2–3 sentences)
            - **Key Takeaways & Main Points** (bulleted list)
            - **Important Facts, Definitions, or Figures** (if present)
            - **Suggested Follow-up Questions** the reader could ask about this document.

            DOCUMENT TEXT:
            $excerpt$truncatedNote
        """.trimIndent()

        return aiProvider.streamResponse(
            prompt = prompt,
            history = emptyList(),
            responseStyle = ResponseStyle.BALANCED,
            language = language,
            persona = AiPersona.EXECUTIVE_ANALYST,
            customInstructions = "Stay strictly faithful to the provided document text. Do not invent facts not found in the document."
        )
    }

    fun streamFileQuestionAnswer(
        file: SavedFileDocument,
        question: String,
        language: AppLanguage
    ): Flow<String> {
        val excerpt = file.extractedText.take(MAX_FILE_PROMPT_CONTEXT_CHARS)
        val prompt = """
            Answer the user's question using the provided document "${file.fileName}".
            Cite exact details or sections from the document when available. If the answer is not in the document, state that clearly.

            DOCUMENT TEXT:
            $excerpt

            USER QUESTION:
            $question
        """.trimIndent()

        return aiProvider.streamResponse(
            prompt = prompt,
            history = emptyList(),
            responseStyle = ResponseStyle.BALANCED,
            language = language,
            persona = AiPersona.STUDY_TUTOR,
            customInstructions = "Ground every answer directly in the uploaded PDF/text file content."
        )
    }

    fun streamStudyModeResponse(
        mode: StudyMode,
        userInput: String,
        language: AppLanguage,
        attachedFile: SavedFileDocument? = null
    ): Flow<String> {
        val finalPrompt = if (attachedFile != null) {
            val excerpt = attachedFile.extractedText.take(10_000)
            """
            Reference Document: "${attachedFile.fileName}"
            ---
            $excerpt
            ---

            Student Request:
            $userInput
            """.trimIndent()
        } else {
            userInput
        }

        return aiProvider.streamResponse(
            prompt = finalPrompt,
            history = emptyList(),
            responseStyle = ResponseStyle.BALANCED,
            language = language,
            persona = AiPersona.STUDY_TUTOR,
            customInstructions = mode.systemPrompt
        )
    }

    fun streamCodingAssistantResponse(
        codingLanguage: CodingLanguage,
        action: CodingAction,
        codeOrPrompt: String,
        appLanguage: AppLanguage
    ): Flow<String> {
        val specializedInstructions = """
            You are Pikaa AI's Senior Coding Assistant specializing in ${codingLanguage.displayName}.
            Mode: ${action.displayName}.
            ${action.promptInstruction}
            Always wrap code snippets in properly labeled Markdown fenced code blocks (using ```${codingLanguage.codeFenceTag}).
        """.trimIndent()

        val formattedPrompt = """
            Language: ${codingLanguage.displayName}
            Task: ${action.displayName}

            Input:
            $codeOrPrompt
        """.trimIndent()

        return aiProvider.streamResponse(
            prompt = formattedPrompt,
            history = emptyList(),
            responseStyle = ResponseStyle.TECHNICAL,
            language = appLanguage,
            persona = AiPersona.SOFTWARE_ARCHITECT,
            customInstructions = specializedInstructions
        )
    }

    suspend fun generateInteractiveQuiz(
        topic: String,
        difficulty: QuizDifficulty,
        questionCount: Int,
        language: AppLanguage,
        sourceFile: SavedFileDocument? = null
    ): Result<GeneratedQuiz> = quizGeneratorService.generateQuiz(
        topic = topic,
        difficulty = difficulty,
        questionCount = questionCount,
        language = language,
        sourceFile = sourceFile
    )

    suspend fun createChatSessionFromHub(
        title: String,
        userPrompt: String,
        category: ChatCategory
    ): String {
        val conversation = chatRepository.createConversation(
            initialTitle = title.take(54),
            category = category
        )
        chatRepository.addUserMessage(conversation.id, userPrompt)
        return conversation.id
    }
}

private fun SavedFileEntity.toDomain(): SavedFileDocument = SavedFileDocument(
    id = id,
    fileName = fileName,
    mimeType = mimeType,
    fileSizeBytes = fileSizeBytes,
    pageCount = pageCount,
    extractedText = extractedText,
    summary = summary,
    createdAt = createdAt
)
