package com.pikaa.ai.ui.hub

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.ai.coalesceChunks
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.repository.StudyHubRepository
import com.pikaa.ai.domain.model.ChatCategory
import com.pikaa.ai.domain.model.CodingAction
import com.pikaa.ai.domain.model.CodingLanguage
import com.pikaa.ai.domain.model.GeneratedQuiz
import com.pikaa.ai.domain.model.QuizDifficulty
import com.pikaa.ai.domain.model.SavedFileDocument
import com.pikaa.ai.domain.model.StudyHubTab
import com.pikaa.ai.domain.model.StudyMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "StudyCodeHubViewModel"
private const val HUB_STREAM_INACTIVITY_MS = 60_000L
private const val HUB_STREAM_TOTAL_MS = 180_000L

data class StudyCodeHubUiState(
    val selectedTab: StudyHubTab = StudyHubTab.STUDY,
    val isOffline: Boolean = false,
    // Study Modes
    val selectedStudyMode: StudyMode = StudyMode.HOMEWORK_MATH,
    val studyInput: String = "",
    val studyOutput: String = "",
    val isStudyStreaming: Boolean = false,
    val studyError: String? = null,
    // Coding Assistant
    val selectedCodingLanguage: CodingLanguage = CodingLanguage.KOTLIN,
    val selectedCodingAction: CodingAction = CodingAction.GENERATE,
    val codingInput: String = "",
    val codingOutput: String = "",
    val isCodingStreaming: Boolean = false,
    val codingError: String? = null,
    // Interactive Quiz Generator
    val quizTopic: String = "",
    val quizDifficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
    val quizQuestionCount: Int = 5,
    val quizSourceFileId: String? = null,
    val isGeneratingQuiz: Boolean = false,
    val quizError: String? = null,
    val generatedQuiz: GeneratedQuiz? = null,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    // Saved Files & PDFs
    val savedFiles: List<SavedFileDocument> = emptyList(),
    val selectedFileId: String? = null,
    val isImportingFile: Boolean = false,
    val fileQuestionInput: String = "",
    val fileQaOutput: String = "",
    val fileQaModeLabel: String = "",
    val isFileAiStreaming: Boolean = false,
    val fileError: String? = null
) {
    val selectedFile: SavedFileDocument?
        get() = savedFiles.firstOrNull { it.id == selectedFileId } ?: savedFiles.firstOrNull()

    val quizSourceFile: SavedFileDocument?
        get() = quizSourceFileId?.let { id -> savedFiles.firstOrNull { it.id == id } }

    val quizAnsweredCount: Int
        get() = selectedAnswers.size

    val quizCorrectCount: Int
        get() {
            val quiz = generatedQuiz ?: return 0
            return quiz.questions.count { q -> selectedAnswers[q.id] == q.correctIndex }
        }
}

@OptIn(FlowPreview::class)
class StudyCodeHubViewModel(
    private val studyHubRepository: StudyHubRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val networkMonitor: NetworkMonitor,
    initialTab: StudyHubTab = StudyHubTab.STUDY
) : ViewModel() {

    private val internalState = MutableStateFlow(
        StudyCodeHubUiState(
            selectedTab = initialTab,
            isOffline = !networkMonitor.isCurrentlyOnline()
        )
    )

    private var studyJob: Job? = null
    private var codingJob: Job? = null
    private var fileAiJob: Job? = null
    private var quizJob: Job? = null

    val uiState: StateFlow<StudyCodeHubUiState> = combine(
        internalState,
        studyHubRepository.observeSavedFiles(),
        networkMonitor.isOnlineFlow
    ) { state, files, isOnline ->
        val validSelectedFileId = when {
            state.selectedFileId != null && files.any { it.id == state.selectedFileId } -> state.selectedFileId
            else -> files.firstOrNull()?.id
        }
        val validQuizSourceId = state.quizSourceFileId?.takeIf { id -> files.any { it.id == id } }
        state.copy(
            savedFiles = files,
            selectedFileId = validSelectedFileId,
            quizSourceFileId = validQuizSourceId,
            isOffline = !isOnline
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = internalState.value
    )

    fun selectTab(tab: StudyHubTab) {
        internalState.update { it.copy(selectedTab = tab) }
    }

    // --- Study Modes ---

    fun selectStudyMode(mode: StudyMode) {
        internalState.update { it.copy(selectedStudyMode = mode, studyError = null) }
    }

    fun onStudyInputChanged(value: String) {
        internalState.update { it.copy(studyInput = value) }
    }

    fun useStudySamplePrompt() {
        val sample = uiState.value.selectedStudyMode.samplePrompt
        internalState.update { it.copy(studyInput = sample, studyError = null) }
    }

    fun runStudyAssistant() {
        val state = uiState.value
        val prompt = state.studyInput.trim()
        if (prompt.isEmpty() || state.isStudyStreaming) return
        if (!networkMonitor.isCurrentlyOnline()) {
            internalState.update { it.copy(studyError = "You're offline. Reconnect to run Study Assistant.") }
            return
        }

        studyJob?.cancel()
        studyJob = viewModelScope.launch {
            internalState.update {
                it.copy(
                    isStudyStreaming = true,
                    studyOutput = "",
                    studyError = null
                )
            }
            val buffer = StringBuilder()
            try {
                val prefs = preferencesRepository.preferencesFlow.first()
                withTimeout(HUB_STREAM_TOTAL_MS) {
                    studyHubRepository.streamStudyModeResponse(
                        mode = state.selectedStudyMode,
                        userInput = prompt,
                        language = prefs.language
                    )
                        .timeout(HUB_STREAM_INACTIVITY_MS.milliseconds)
                        .coalesceChunks(minEmitIntervalMs = 40L)
                        .collect { chunk ->
                            buffer.append(chunk)
                            internalState.update { it.copy(studyOutput = buffer.toString()) }
                        }
                }
                if (buffer.isBlank()) {
                    internalState.update { it.copy(studyError = "No answer returned. Please try again.") }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Study assistant timed out", e)
                internalState.update { it.copy(studyError = "Response timed out. Please try again.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study assistant failed", e)
                internalState.update { it.copy(studyError = e.localizedMessage ?: "Failed to generate study answer.") }
            } finally {
                internalState.update { it.copy(isStudyStreaming = false) }
                studyJob = null
            }
        }
    }

    fun stopStudyStreaming() {
        studyJob?.cancel()
        studyJob = null
        internalState.update { it.copy(isStudyStreaming = false) }
    }

    fun continueStudyInChat(onChatCreated: (String) -> Unit) {
        val state = uiState.value
        val prompt = state.studyInput.trim().ifEmpty { state.selectedStudyMode.samplePrompt }
        viewModelScope.launch {
            val fullPrompt = "[${state.selectedStudyMode.title}]\n$prompt"
            val convId = studyHubRepository.createChatSessionFromHub(
                title = "${state.selectedStudyMode.shortBadge}: ${prompt.take(36)}",
                userPrompt = fullPrompt,
                category = ChatCategory.RESEARCH
            )
            onChatCreated(convId)
        }
    }

    // --- AI Coding Assistant ---

    fun selectCodingLanguage(language: CodingLanguage) {
        internalState.update { it.copy(selectedCodingLanguage = language, codingError = null) }
    }

    fun selectCodingAction(action: CodingAction) {
        internalState.update { it.copy(selectedCodingAction = action, codingError = null) }
    }

    fun onCodingInputChanged(value: String) {
        internalState.update { it.copy(codingInput = value) }
    }

    fun useCodingSamplePrompt() {
        val sample = uiState.value.selectedCodingLanguage.sampleSnippet
        internalState.update { it.copy(codingInput = sample, codingError = null) }
    }

    fun runCodingAssistant() {
        val state = uiState.value
        val input = state.codingInput.trim()
        if (input.isEmpty() || state.isCodingStreaming) return
        if (!networkMonitor.isCurrentlyOnline()) {
            internalState.update { it.copy(codingError = "You're offline. Reconnect to run Coding Assistant.") }
            return
        }

        codingJob?.cancel()
        codingJob = viewModelScope.launch {
            internalState.update {
                it.copy(
                    isCodingStreaming = true,
                    codingOutput = "",
                    codingError = null
                )
            }
            val buffer = StringBuilder()
            try {
                val prefs = preferencesRepository.preferencesFlow.first()
                withTimeout(HUB_STREAM_TOTAL_MS) {
                    studyHubRepository.streamCodingAssistantResponse(
                        codingLanguage = state.selectedCodingLanguage,
                        action = state.selectedCodingAction,
                        codeOrPrompt = input,
                        appLanguage = prefs.language
                    )
                        .timeout(HUB_STREAM_INACTIVITY_MS.milliseconds)
                        .coalesceChunks(minEmitIntervalMs = 40L)
                        .collect { chunk ->
                            buffer.append(chunk)
                            internalState.update { it.copy(codingOutput = buffer.toString()) }
                        }
                }
                if (buffer.isBlank()) {
                    internalState.update { it.copy(codingError = "No code response returned. Please try again.") }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Coding assistant timed out", e)
                internalState.update { it.copy(codingError = "Coding request timed out. Please try again.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coding assistant failed", e)
                internalState.update { it.copy(codingError = e.localizedMessage ?: "Failed to process code request.") }
            } finally {
                internalState.update { it.copy(isCodingStreaming = false) }
                codingJob = null
            }
        }
    }

    fun stopCodingStreaming() {
        codingJob?.cancel()
        codingJob = null
        internalState.update { it.copy(isCodingStreaming = false) }
    }

    fun continueCodeInChat(onChatCreated: (String) -> Unit) {
        val state = uiState.value
        val input = state.codingInput.trim().ifEmpty { state.selectedCodingLanguage.sampleSnippet }
        viewModelScope.launch {
            val fullPrompt = "[${state.selectedCodingLanguage.displayName} · ${state.selectedCodingAction.displayName}]\n$input"
            val convId = studyHubRepository.createChatSessionFromHub(
                title = "${state.selectedCodingLanguage.displayName}: ${state.selectedCodingAction.displayName}",
                userPrompt = fullPrompt,
                category = ChatCategory.CODING
            )
            onChatCreated(convId)
        }
    }

    // --- Interactive MCQ Quiz Generator ---

    fun onQuizTopicChanged(value: String) {
        internalState.update { it.copy(quizTopic = value) }
    }

    fun selectQuizDifficulty(difficulty: QuizDifficulty) {
        internalState.update { it.copy(quizDifficulty = difficulty) }
    }

    fun selectQuizQuestionCount(count: Int) {
        internalState.update { it.copy(quizQuestionCount = count.coerceIn(3, 10)) }
    }

    fun selectQuizSourceFile(fileId: String?) {
        internalState.update { it.copy(quizSourceFileId = fileId) }
    }

    fun generateQuiz() {
        val state = uiState.value
        val sourceFile = state.quizSourceFile
        val topic = state.quizTopic.trim()
        if (topic.isEmpty() && sourceFile == null) {
            internalState.update { it.copy(quizError = "Enter a quiz topic or select a saved PDF/TXT file.") }
            return
        }
        if (state.isGeneratingQuiz) return
        if (!networkMonitor.isCurrentlyOnline()) {
            internalState.update { it.copy(quizError = "You're offline. Reconnect to generate an interactive quiz.") }
            return
        }

        quizJob?.cancel()
        quizJob = viewModelScope.launch {
            internalState.update {
                it.copy(
                    isGeneratingQuiz = true,
                    quizError = null,
                    generatedQuiz = null,
                    selectedAnswers = emptyMap()
                )
            }
            try {
                val prefs = preferencesRepository.preferencesFlow.first()
                val result = studyHubRepository.generateInteractiveQuiz(
                    topic = topic,
                    difficulty = state.quizDifficulty,
                    questionCount = state.quizQuestionCount,
                    language = prefs.language,
                    sourceFile = sourceFile
                )
                result.fold(
                    onSuccess = { quiz ->
                        internalState.update {
                            it.copy(
                                generatedQuiz = quiz,
                                selectedAnswers = emptyMap(),
                                quizError = null
                            )
                        }
                    },
                    onFailure = { err ->
                        internalState.update {
                            it.copy(quizError = err.localizedMessage ?: "Failed to generate MCQ quiz.")
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } finally {
                internalState.update { it.copy(isGeneratingQuiz = false) }
                quizJob = null
            }
        }
    }

    fun selectQuizOption(questionId: Int, optionIndex: Int) {
        internalState.update { state ->
            // Lock answer once chosen for clean instant scoring
            if (state.selectedAnswers.containsKey(questionId)) {
                state
            } else {
                state.copy(selectedAnswers = state.selectedAnswers + (questionId to optionIndex))
            }
        }
    }

    fun retakeCurrentQuiz() {
        internalState.update { it.copy(selectedAnswers = emptyMap()) }
    }

    fun resetQuiz() {
        internalState.update { it.copy(generatedQuiz = null, selectedAnswers = emptyMap(), quizError = null) }
    }

    // --- Files & PDFs (Storage Access Framework + Room Saved Files) ---

    fun importDocumentUri(
        context: Context,
        uri: Uri,
        onImported: (SavedFileDocument) -> Unit,
        onError: (String) -> Unit
    ) {
        if (uiState.value.isImportingFile) return
        viewModelScope.launch {
            internalState.update { it.copy(isImportingFile = true, fileError = null) }
            val result = studyHubRepository.importDocumentFromUri(context, uri)
            internalState.update { it.copy(isImportingFile = false) }
            result.fold(
                onSuccess = { saved ->
                    internalState.update {
                        it.copy(
                            selectedFileId = saved.id,
                            fileQaOutput = "",
                            fileQaModeLabel = "",
                            fileError = null
                        )
                    }
                    onImported(saved)
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Failed to extract text from document."
                    internalState.update { it.copy(fileError = msg) }
                    onError(msg)
                }
            )
        }
    }

    fun selectSavedFile(fileId: String) {
        internalState.update {
            it.copy(
                selectedFileId = fileId,
                fileQaOutput = "",
                fileQaModeLabel = "",
                fileError = null
            )
        }
    }

    fun deleteSavedFile(fileId: String) {
        viewModelScope.launch {
            studyHubRepository.deleteSavedFile(fileId)
        }
    }

    fun onFileQuestionChanged(value: String) {
        internalState.update { it.copy(fileQuestionInput = value) }
    }

    fun summarizeSelectedFile() {
        val state = uiState.value
        val file = state.selectedFile ?: return
        if (state.isFileAiStreaming) return
        if (!networkMonitor.isCurrentlyOnline()) {
            internalState.update { it.copy(fileError = "You're offline. Reconnect to summarize this file.") }
            return
        }

        fileAiJob?.cancel()
        fileAiJob = viewModelScope.launch {
            internalState.update {
                it.copy(
                    isFileAiStreaming = true,
                    fileQaOutput = "",
                    fileQaModeLabel = "AI Summary · ${file.fileName}",
                    fileError = null
                )
            }
            val buffer = StringBuilder()
            try {
                val prefs = preferencesRepository.preferencesFlow.first()
                withTimeout(HUB_STREAM_TOTAL_MS) {
                    studyHubRepository.streamFileSummary(file, prefs.language)
                        .timeout(HUB_STREAM_INACTIVITY_MS.milliseconds)
                        .coalesceChunks(minEmitIntervalMs = 40L)
                        .collect { chunk ->
                            buffer.append(chunk)
                            internalState.update { it.copy(fileQaOutput = buffer.toString()) }
                        }
                }
                val finalSummary = buffer.toString().trim()
                if (finalSummary.isNotEmpty()) {
                    studyHubRepository.saveFileSummary(file.id, finalSummary)
                } else {
                    internalState.update { it.copy(fileError = "No summary returned. Please retry.") }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "File summary timed out", e)
                internalState.update { it.copy(fileError = "Summarization timed out. Please try again.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "File summary failed", e)
                internalState.update { it.copy(fileError = e.localizedMessage ?: "Failed to summarize file.") }
            } finally {
                internalState.update { it.copy(isFileAiStreaming = false) }
                fileAiJob = null
            }
        }
    }

    fun askSelectedFileQuestion() {
        val state = uiState.value
        val file = state.selectedFile ?: return
        val question = state.fileQuestionInput.trim()
        if (question.isEmpty() || state.isFileAiStreaming) return
        if (!networkMonitor.isCurrentlyOnline()) {
            internalState.update { it.copy(fileError = "You're offline. Reconnect to ask questions about this file.") }
            return
        }

        fileAiJob?.cancel()
        fileAiJob = viewModelScope.launch {
            internalState.update {
                it.copy(
                    isFileAiStreaming = true,
                    fileQaOutput = "",
                    fileQaModeLabel = "PDF Q&A · ${file.fileName}",
                    fileError = null
                )
            }
            val buffer = StringBuilder()
            try {
                val prefs = preferencesRepository.preferencesFlow.first()
                withTimeout(HUB_STREAM_TOTAL_MS) {
                    studyHubRepository.streamFileQuestionAnswer(file, question, prefs.language)
                        .timeout(HUB_STREAM_INACTIVITY_MS.milliseconds)
                        .coalesceChunks(minEmitIntervalMs = 40L)
                        .collect { chunk ->
                            buffer.append(chunk)
                            internalState.update { it.copy(fileQaOutput = buffer.toString()) }
                        }
                }
                if (buffer.isBlank()) {
                    internalState.update { it.copy(fileError = "No answer returned. Please retry.") }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "PDF Q&A timed out", e)
                internalState.update { it.copy(fileError = "Document Q&A timed out. Please try again.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF Q&A failed", e)
                internalState.update { it.copy(fileError = e.localizedMessage ?: "Failed to answer question.") }
            } finally {
                internalState.update { it.copy(isFileAiStreaming = false) }
                fileAiJob = null
            }
        }
    }

    fun stopFileAiStreaming() {
        fileAiJob?.cancel()
        fileAiJob = null
        internalState.update { it.copy(isFileAiStreaming = false) }
    }

    fun launchQuizFromSelectedFile() {
        val file = uiState.value.selectedFile ?: return
        internalState.update {
            it.copy(
                selectedTab = StudyHubTab.QUIZ,
                quizSourceFileId = file.id,
                quizTopic = file.fileName.substringBeforeLast('.'),
                generatedQuiz = null,
                selectedAnswers = emptyMap(),
                quizError = null
            )
        }
    }

    fun openSelectedFileInChat(onChatCreated: (String) -> Unit) {
        val file = uiState.value.selectedFile ?: return
        val question = uiState.value.fileQuestionInput.trim().ifEmpty {
            "Summarize this document and highlight the 5 most important takeaways."
        }
        val excerpt = file.extractedText.take(10_000)
        viewModelScope.launch {
            val prompt = """
                Document: **${file.fileName}**
                ```text
                $excerpt
                ```
                Question: $question
            """.trimIndent()
            val convId = studyHubRepository.createChatSessionFromHub(
                title = "Doc: ${file.fileName.take(36)}",
                userPrompt = prompt,
                category = ChatCategory.RESEARCH
            )
            onChatCreated(convId)
        }
    }

    companion object {
        fun factory(
            studyHubRepository: StudyHubRepository,
            preferencesRepository: UserPreferencesRepository,
            networkMonitor: NetworkMonitor,
            initialTab: StudyHubTab = StudyHubTab.STUDY
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return StudyCodeHubViewModel(
                    studyHubRepository = studyHubRepository,
                    preferencesRepository = preferencesRepository,
                    networkMonitor = networkMonitor,
                    initialTab = initialTab
                ) as T
            }
        }
    }
}
