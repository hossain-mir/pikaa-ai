package com.pikaa.ai.ui.workspace

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.ai.UniversalAiApiException
import com.pikaa.ai.data.ai.coalesceChunks
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.repository.WorkspaceRepository
import com.pikaa.ai.domain.model.AutosaveStatus
import com.pikaa.ai.domain.model.WorkspaceAiAction
import com.pikaa.ai.domain.model.WorkspaceFolder
import com.pikaa.ai.domain.model.WorkspaceItem
import com.pikaa.ai.domain.model.WorkspaceItemType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "WorkspaceViewModel"
private const val AUTOSAVE_DEBOUNCE_MS = 550L
private const val AI_STREAM_TIMEOUT_MS = 75_000L

data class WorkspaceUiState(
    val folders: List<WorkspaceFolder> = emptyList(),
    val allItems: List<WorkspaceItem> = emptyList(),
    val filteredItems: List<WorkspaceItem> = emptyList(),
    val selectedFolderId: String? = null,
    val selectedTypeFilter: WorkspaceItemType? = null,
    val searchQuery: String = "",
    val activeItemId: String? = null,
    val editorTitle: String = "",
    val editorContent: String = "",
    val editorItemType: WorkspaceItemType = WorkspaceItemType.DOCUMENT,
    val editorFolderId: String? = null,
    val editorLanguageOrTag: String = "Document",
    val editorIsPinned: Boolean = false,
    val editorIsFavorite: Boolean = false,
    val editorRevisionCount: Int = 1,
    val editorWordCount: Int = 0,
    val editorCharCount: Int = 0,
    val autosaveStatus: AutosaveStatus = AutosaveStatus.IDLE,
    val lastSavedTimestamp: Long = 0L,
    val aiPromptText: String = "",
    val isAiGenerating: Boolean = false,
    val aiStatusBanner: String? = null,
    val aiErrorMessage: String? = null,
    val previousContentSnapshot: String? = null,
    val activeProviderLabel: String = "Gemini · Live"
)

private data class FilterState(
    val selectedFolderId: String? = null,
    val selectedTypeFilter: WorkspaceItemType? = null,
    val searchQuery: String = ""
)

private data class EditorDraftState(
    val activeItemId: String? = null,
    val title: String = "",
    val content: String = "",
    val itemType: WorkspaceItemType = WorkspaceItemType.DOCUMENT,
    val folderId: String? = null,
    val languageOrTag: String = "Document",
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val revisionCount: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val lastSavedAt: Long = 0L,
    val autosaveStatus: AutosaveStatus = AutosaveStatus.IDLE
)

private data class AiAssistState(
    val promptText: String = "",
    val isGenerating: Boolean = false,
    val statusBanner: String? = null,
    val errorMessage: String? = null,
    val previousContentSnapshot: String? = null
)

@OptIn(FlowPreview::class)
class WorkspaceViewModel(
    private val workspaceRepository: WorkspaceRepository,
    private val customApiConfigRepository: CustomApiConfigRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val filterState = MutableStateFlow(FilterState())
    private val editorDraft = MutableStateFlow(EditorDraftState())
    private val aiAssistState = MutableStateFlow(AiAssistState())

    private var autosaveJob: Job? = null
    private var aiGenerationJob: Job? = null

    init {
        viewModelScope.launch {
            workspaceRepository.ensureStarterWorkspaceSeeded()
        }
    }

    val uiState: StateFlow<WorkspaceUiState> = combine(
        workspaceRepository.observeFolders(),
        workspaceRepository.observeAllItems(),
        filterState,
        editorDraft,
        combine(aiAssistState, customApiConfigRepository.activeConfigFlow) { ai, activeCfg ->
            ai to activeCfg
        }
    ) { folders, items, filter, editor, (ai, activeCfg) ->
        val query = filter.searchQuery.trim()
        val filtered = items.filter { item ->
            val matchesFolder = filter.selectedFolderId == null || item.folderId == filter.selectedFolderId
            val matchesType = filter.selectedTypeFilter == null || item.itemType == filter.selectedTypeFilter
            val matchesSearch = query.isEmpty() ||
                item.title.contains(query, ignoreCase = true) ||
                item.content.contains(query, ignoreCase = true) ||
                item.languageOrTag.contains(query, ignoreCase = true)
            matchesFolder && matchesType && matchesSearch
        }

        val providerLabel = activeCfg?.shortDisplayLabel ?: workspaceRepository.activeProviderDisplayName

        WorkspaceUiState(
            folders = folders,
            allItems = items,
            filteredItems = filtered,
            selectedFolderId = filter.selectedFolderId,
            selectedTypeFilter = filter.selectedTypeFilter,
            searchQuery = filter.searchQuery,
            activeItemId = editor.activeItemId,
            editorTitle = editor.title,
            editorContent = editor.content,
            editorItemType = editor.itemType,
            editorFolderId = editor.folderId,
            editorLanguageOrTag = editor.languageOrTag,
            editorIsPinned = editor.isPinned,
            editorIsFavorite = editor.isFavorite,
            editorRevisionCount = editor.revisionCount,
            editorWordCount = WorkspaceItem.calculateWordCount(editor.content),
            editorCharCount = editor.content.length,
            autosaveStatus = editor.autosaveStatus,
            lastSavedTimestamp = editor.lastSavedAt,
            aiPromptText = ai.promptText,
            isAiGenerating = ai.isGenerating,
            aiStatusBanner = ai.statusBanner,
            aiErrorMessage = ai.errorMessage,
            previousContentSnapshot = ai.previousContentSnapshot,
            activeProviderLabel = providerLabel
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = WorkspaceUiState()
    )

    // --- Folder & Item Filtering ---

    fun selectFolder(folderId: String?) {
        filterState.value = filterState.value.copy(selectedFolderId = folderId)
    }

    fun selectTypeFilter(itemType: WorkspaceItemType?) {
        val current = filterState.value.selectedTypeFilter
        filterState.value = filterState.value.copy(
            selectedTypeFilter = if (current == itemType) null else itemType
        )
    }

    fun onSearchQueryChanged(query: String) {
        filterState.value = filterState.value.copy(searchQuery = query)
    }

    // --- Folder CRUD ---

    fun createFolder(name: String, description: String, accentHex: String = "#56C8FF") {
        viewModelScope.launch {
            val created = workspaceRepository.createFolder(name, description, accentHex)
            filterState.value = filterState.value.copy(selectedFolderId = created.id)
        }
    }

    fun renameFolder(folder: WorkspaceFolder, newName: String, newDescription: String) {
        viewModelScope.launch {
            workspaceRepository.renameFolder(folder, newName, newDescription)
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            workspaceRepository.deleteFolder(folderId)
            if (filterState.value.selectedFolderId == folderId) {
                filterState.value = filterState.value.copy(selectedFolderId = null)
            }
            if (editorDraft.value.folderId == folderId) {
                editorDraft.value = editorDraft.value.copy(folderId = null)
            }
        }
    }

    // --- Workspace Item Creation, Opening & Autosave ---

    fun createAndOpenItem(
        title: String,
        itemType: WorkspaceItemType,
        folderId: String? = filterState.value.selectedFolderId,
        languageOrTag: String = "",
        initialAiPrompt: String = ""
    ) {
        viewModelScope.launch {
            flushPendingAutosaveImmediate()
            val created = workspaceRepository.createWorkspaceItem(
                title = title.ifBlank { itemType.defaultTitlePrefix },
                content = "",
                itemType = itemType,
                folderId = folderId,
                languageOrTag = languageOrTag
            )
            loadItemIntoEditor(created)
            if (initialAiPrompt.isNotBlank()) {
                aiAssistState.value = aiAssistState.value.copy(promptText = initialAiPrompt.trim())
                runAiCreateOrRevise(
                    customPrompt = initialAiPrompt.trim(),
                    quickAction = null,
                    replaceExisting = true
                )
            }
        }
    }

    fun openWorkspaceItem(item: WorkspaceItem) {
        viewModelScope.launch {
            flushPendingAutosaveImmediate()
            val fresh = workspaceRepository.getItemById(item.id) ?: item
            loadItemIntoEditor(fresh)
        }
    }

    fun closeEditor() {
        viewModelScope.launch {
            aiGenerationJob?.cancel()
            flushPendingAutosaveImmediate()
            editorDraft.value = EditorDraftState()
            aiAssistState.value = AiAssistState()
        }
    }

    private fun loadItemIntoEditor(item: WorkspaceItem) {
        editorDraft.value = EditorDraftState(
            activeItemId = item.id,
            title = item.title,
            content = item.content,
            itemType = item.itemType,
            folderId = item.folderId,
            languageOrTag = item.languageOrTag,
            isPinned = item.isPinned,
            isFavorite = item.isFavorite,
            revisionCount = item.revisionCount,
            createdAt = item.createdAt,
            lastSavedAt = item.updatedAt,
            autosaveStatus = AutosaveStatus.IDLE
        )
        aiAssistState.value = AiAssistState()
    }

    fun onEditorTitleChanged(newTitle: String) {
        if (editorDraft.value.activeItemId == null) return
        editorDraft.value = editorDraft.value.copy(
            title = newTitle,
            autosaveStatus = AutosaveStatus.TYPING
        )
        scheduleDebouncedAutosave()
    }

    fun onEditorContentChanged(newContent: String) {
        if (editorDraft.value.activeItemId == null) return
        editorDraft.value = editorDraft.value.copy(
            content = newContent,
            autosaveStatus = AutosaveStatus.TYPING
        )
        scheduleDebouncedAutosave()
    }

    fun onEditorItemTypeChanged(newType: WorkspaceItemType) {
        if (editorDraft.value.activeItemId == null) return
        val updatedTag = when (newType) {
            WorkspaceItemType.CODE -> if (editorDraft.value.languageOrTag in listOf("Document", "Note", "Draft", "Summary")) "Kotlin" else editorDraft.value.languageOrTag
            else -> newType.displayName
        }
        editorDraft.value = editorDraft.value.copy(
            itemType = newType,
            languageOrTag = updatedTag,
            autosaveStatus = AutosaveStatus.TYPING
        )
        scheduleDebouncedAutosave()
    }

    fun onEditorFolderChanged(newFolderId: String?) {
        if (editorDraft.value.activeItemId == null) return
        editorDraft.value = editorDraft.value.copy(
            folderId = newFolderId,
            autosaveStatus = AutosaveStatus.TYPING
        )
        scheduleDebouncedAutosave()
    }

    fun onEditorLanguageTagChanged(newTag: String) {
        if (editorDraft.value.activeItemId == null) return
        editorDraft.value = editorDraft.value.copy(
            languageOrTag = newTag.take(36),
            autosaveStatus = AutosaveStatus.TYPING
        )
        scheduleDebouncedAutosave()
    }

    fun toggleActiveItemPinned() {
        val current = editorDraft.value
        if (current.activeItemId == null) return
        editorDraft.value = current.copy(isPinned = !current.isPinned)
        scheduleDebouncedAutosave()
    }

    fun toggleActiveItemFavorite() {
        val current = editorDraft.value
        if (current.activeItemId == null) return
        editorDraft.value = current.copy(isFavorite = !current.isFavorite)
        scheduleDebouncedAutosave()
    }

    fun toggleListItemPinned(item: WorkspaceItem) {
        viewModelScope.launch {
            workspaceRepository.togglePinned(item)
        }
    }

    fun toggleListItemFavorite(item: WorkspaceItem) {
        viewModelScope.launch {
            workspaceRepository.toggleFavorite(item)
        }
    }

    fun deleteWorkspaceItem(itemId: String) {
        viewModelScope.launch {
            if (editorDraft.value.activeItemId == itemId) {
                aiGenerationJob?.cancel()
                autosaveJob?.cancel()
                editorDraft.value = EditorDraftState()
            }
            workspaceRepository.deleteWorkspaceItem(itemId)
        }
    }

    private fun scheduleDebouncedAutosave(incrementRevision: Boolean = false) {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(AUTOSAVE_DEBOUNCE_MS)
            persistCurrentDraft(incrementRevision = incrementRevision)
        }
    }

    private suspend fun flushPendingAutosaveImmediate() {
        autosaveJob?.cancel()
        autosaveJob = null
        if (editorDraft.value.activeItemId != null) {
            persistCurrentDraft(incrementRevision = false)
        }
    }

    private suspend fun persistCurrentDraft(incrementRevision: Boolean) {
        val draft = editorDraft.value
        val activeId = draft.activeItemId ?: return
        editorDraft.value = draft.copy(autosaveStatus = AutosaveStatus.SAVING)
        val domainItem = WorkspaceItem(
            id = activeId,
            folderId = draft.folderId,
            title = draft.title.ifBlank { draft.itemType.defaultTitlePrefix },
            content = draft.content,
            itemType = draft.itemType,
            languageOrTag = draft.languageOrTag,
            isPinned = draft.isPinned,
            isFavorite = draft.isFavorite,
            revisionCount = draft.revisionCount,
            createdAt = draft.createdAt,
            updatedAt = System.currentTimeMillis()
        )
        val saved = workspaceRepository.saveWorkspaceItem(
            item = domainItem,
            incrementRevision = incrementRevision
        )
        editorDraft.value = editorDraft.value.copy(
            revisionCount = saved.revisionCount,
            lastSavedAt = saved.updatedAt,
            autosaveStatus = AutosaveStatus.SAVED
        )
    }

    // --- AI Creation & Revision Inside Workspace ---

    fun onAiPromptChanged(text: String) {
        aiAssistState.value = aiAssistState.value.copy(
            promptText = text,
            errorMessage = null
        )
    }

    fun dismissAiMessages() {
        aiAssistState.value = aiAssistState.value.copy(
            statusBanner = null,
            errorMessage = null
        )
    }

    fun undoLastAiRevision() {
        val snapshot = aiAssistState.value.previousContentSnapshot ?: return
        editorDraft.value = editorDraft.value.copy(
            content = snapshot,
            autosaveStatus = AutosaveStatus.TYPING
        )
        aiAssistState.value = aiAssistState.value.copy(
            previousContentSnapshot = null,
            statusBanner = "Restored previous version before AI revision."
        )
        scheduleDebouncedAutosave(incrementRevision = true)
    }

    fun stopAiGeneration() {
        aiGenerationJob?.cancel()
        aiGenerationJob = null
        aiAssistState.value = aiAssistState.value.copy(
            isGenerating = false,
            statusBanner = "AI revision stopped."
        )
        scheduleDebouncedAutosave(incrementRevision = true)
    }

    fun triggerQuickAiAction(action: WorkspaceAiAction) {
        runAiCreateOrRevise(
            customPrompt = aiAssistState.value.promptText.trim(),
            quickAction = action,
            replaceExisting = action.replacesContentByDefault || editorDraft.value.content.isBlank()
        )
    }

    fun submitCustomAiInstruction(replaceExisting: Boolean = true) {
        val prompt = aiAssistState.value.promptText.trim()
        if (prompt.isEmpty() || aiAssistState.value.isGenerating) return
        runAiCreateOrRevise(
            customPrompt = prompt,
            quickAction = null,
            replaceExisting = replaceExisting || editorDraft.value.content.isBlank()
        )
    }

    private fun runAiCreateOrRevise(
        customPrompt: String,
        quickAction: WorkspaceAiAction?,
        replaceExisting: Boolean
    ) {
        val draft = editorDraft.value
        if (draft.activeItemId == null) return

        if (!networkMonitor.isCurrentlyOnline()) {
            aiAssistState.value = aiAssistState.value.copy(
                errorMessage = "You're offline. Connect to the internet to run AI Workspace creation or revision."
            )
            return
        }

        val previousContent = draft.content
        val prefixContent = if (!replaceExisting && previousContent.isNotBlank()) {
            previousContent.trimEnd() + "\n\n"
        } else {
            ""
        }

        aiGenerationJob?.cancel()
        aiGenerationJob = viewModelScope.launch {
            aiAssistState.value = aiAssistState.value.copy(
                isGenerating = true,
                errorMessage = null,
                statusBanner = quickAction?.let { "Running AI: ${it.label}…" } ?: "AI is writing to workspace…",
                previousContentSnapshot = previousContent.takeIf { it.isNotBlank() }
            )

            val streamBuffer = StringBuilder()
            val thisJob = currentCoroutineContext()[Job]
            try {
                workspaceRepository.streamAiWorkspaceRevision(
                    itemType = draft.itemType,
                    title = draft.title,
                    currentContent = previousContent,
                    userInstruction = customPrompt,
                    quickAction = quickAction,
                    languageOrTag = draft.languageOrTag
                )
                    .timeout(AI_STREAM_TIMEOUT_MS.milliseconds)
                    .coalesceChunks(minEmitIntervalMs = 45L)
                    .collect { chunk ->
                        streamBuffer.append(chunk)
                        editorDraft.value = editorDraft.value.copy(
                            content = prefixContent + streamBuffer.toString(),
                            autosaveStatus = AutosaveStatus.TYPING
                        )
                    }

                val generated = streamBuffer.toString().trim()
                if (generated.isNotEmpty()) {
                    // Auto-title if untitled
                    val currentTitle = editorDraft.value.title
                    val inferredTitle = if (currentTitle.startsWith("Untitled") || currentTitle.startsWith("Quick Note")) {
                        generated.lineSequence()
                            .firstOrNull { it.isNotBlank() }
                            ?.removePrefix("#")
                            ?.trim()
                            ?.take(64)
                            ?.takeIf { it.length >= 3 }
                            ?: currentTitle
                    } else {
                        currentTitle
                    }
                    editorDraft.value = editorDraft.value.copy(
                        title = inferredTitle,
                        content = prefixContent + generated
                    )
                    persistCurrentDraft(incrementRevision = true)
                    aiAssistState.value = aiAssistState.value.copy(
                        promptText = "",
                        isGenerating = false,
                        statusBanner = "AI revision saved (Rev #${editorDraft.value.revisionCount})."
                    )
                } else {
                    editorDraft.value = editorDraft.value.copy(content = previousContent)
                    aiAssistState.value = aiAssistState.value.copy(
                        isGenerating = false,
                        errorMessage = "AI returned an empty response. Please try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Workspace generation failed", e)
                if (streamBuffer.isEmpty()) {
                    editorDraft.value = editorDraft.value.copy(content = previousContent)
                } else {
                    persistCurrentDraft(incrementRevision = true)
                }
                val friendly = when (e) {
                    is UniversalAiApiException -> e.userFriendlyMessage
                    else -> e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "AI revision could not complete. Check your connection or API provider."
                }
                aiAssistState.value = aiAssistState.value.copy(
                    isGenerating = false,
                    statusBanner = null,
                    errorMessage = friendly
                )
            } finally {
                if (aiGenerationJob == thisJob) {
                    aiGenerationJob = null
                    if (aiAssistState.value.isGenerating) {
                        aiAssistState.value = aiAssistState.value.copy(isGenerating = false)
                    }
                }
            }
        }
    }

    override fun onCleared() {
        val draft = editorDraft.value
        val activeId = draft.activeItemId
        if (activeId != null && draft.autosaveStatus == AutosaveStatus.TYPING) {
            val domainItem = WorkspaceItem(
                id = activeId,
                folderId = draft.folderId,
                title = draft.title.ifBlank { draft.itemType.defaultTitlePrefix },
                content = draft.content,
                itemType = draft.itemType,
                languageOrTag = draft.languageOrTag,
                isPinned = draft.isPinned,
                isFavorite = draft.isFavorite,
                revisionCount = draft.revisionCount,
                createdAt = draft.createdAt,
                updatedAt = System.currentTimeMillis()
            )
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    workspaceRepository.saveWorkspaceItem(item = domainItem, incrementRevision = false)
                }
            }
        }
        super.onCleared()
    }

    // --- Export Formatting ---

    fun buildActiveItemExport(asMarkdown: Boolean): Pair<String, String> {
        val draft = editorDraft.value
        val item = WorkspaceItem(
            id = draft.activeItemId ?: "export",
            folderId = draft.folderId,
            title = draft.title.ifBlank { draft.itemType.defaultTitlePrefix },
            content = draft.content,
            itemType = draft.itemType,
            languageOrTag = draft.languageOrTag,
            isPinned = draft.isPinned,
            isFavorite = draft.isFavorite,
            revisionCount = draft.revisionCount,
            updatedAt = System.currentTimeMillis()
        )
        val safeFileName = item.title
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "novexa_workspace_item" }
        val ext = if (asMarkdown) "md" else "txt"
        return "$safeFileName.$ext" to workspaceRepository.buildExportContent(item, asMarkdown)
    }

    companion object {
        fun factory(
            workspaceRepository: WorkspaceRepository,
            customApiConfigRepository: CustomApiConfigRepository,
            networkMonitor: NetworkMonitor
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return WorkspaceViewModel(
                    workspaceRepository = workspaceRepository,
                    customApiConfigRepository = customApiConfigRepository,
                    networkMonitor = networkMonitor
                ) as T
            }
        }
    }
}
