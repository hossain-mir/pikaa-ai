package com.pikaa.ai.ui.prompts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.ai.coalesceChunks
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.repository.PromptStudioRepository
import com.pikaa.ai.domain.model.AiToolId
import com.pikaa.ai.domain.model.PromptCategory
import com.pikaa.ai.domain.model.PromptCollection
import com.pikaa.ai.domain.model.PromptTemplate
import com.pikaa.ai.domain.model.PromptVariableParser
import com.pikaa.ai.domain.model.PromptVariableSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PromptPreviewState(
    val template: PromptTemplate,
    val variableValues: Map<String, String> = emptyMap(),
    val selectedToolId: AiToolId? = template.recommendedToolId,
    val isOptimizing: Boolean = false,
    val optimizedSuggestion: String? = null,
    val optimizeError: String? = null
) {
    val variables: List<PromptVariableSpec>
        get() = template.variables

    val renderedPrompt: String
        get() = PromptVariableParser.render(
            templateText = template.templateText,
            values = variableValues,
            keepBlankPlaceholders = true
        )
}

data class PromptEditorState(
    val editingId: String? = null,
    val title: String = "",
    val description: String = "",
    val templateText: String = "",
    val category: PromptCategory = PromptCategory.CUSTOM,
    val collectionId: String? = null,
    val recommendedToolId: AiToolId? = null,
    val tagsText: String = "",
    val isOptimizing: Boolean = false,
    val optimizedDraft: String? = null,
    val optimizeError: String? = null,
    val validationError: String? = null
) {
    val detectedVariables: List<PromptVariableSpec>
        get() = PromptVariableParser.extractVariables(templateText)
}

data class CollectionEditorState(
    val editingId: String? = null,
    val name: String = "",
    val description: String = "",
    val accentHex: String = "#56C8FF",
    val validationError: String? = null
)

data class PromptStudioUiState(
    val searchQuery: String = "",
    val selectedCategory: PromptCategory = PromptCategory.ALL,
    val selectedCollectionId: String? = null,
    val favoritesOnly: Boolean = false,
    val collections: List<PromptCollection> = emptyList(),
    val allTemplates: List<PromptTemplate> = emptyList(),
    val filteredTemplates: List<PromptTemplate> = emptyList(),
    val favoriteCount: Int = 0,
    val collectionCounts: Map<String, Int> = emptyMap(),
    val previewState: PromptPreviewState? = null,
    val editorState: PromptEditorState? = null,
    val collectionEditorState: CollectionEditorState? = null,
    val activeProviderLabel: String = "Gemini · Live",
    val isOffline: Boolean = false,
    val statusBanner: String? = null
)

private data class PromptFilterState(
    val searchQuery: String = "",
    val selectedCategory: PromptCategory = PromptCategory.ALL,
    val selectedCollectionId: String? = null,
    val favoritesOnly: Boolean = false,
    val statusBanner: String? = null
)

private data class PromptModalsState(
    val preview: PromptPreviewState? = null,
    val editor: PromptEditorState? = null,
    val collectionEditor: CollectionEditorState? = null
)

class PromptStudioViewModel(
    private val repository: PromptStudioRepository,
    private val customApiConfigRepository: CustomApiConfigRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val filterState = MutableStateFlow(PromptFilterState())
    private val modalsState = MutableStateFlow(PromptModalsState())
    private var optimizeJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    private val baseDataFlow = combine(
        repository.observeCollections(),
        repository.observeTemplates(),
        customApiConfigRepository.configsFlow,
        networkMonitor.isOnlineFlow
    ) { collections, templates, apiConfigs, isOnline ->
        BaseDataSnapshot(collections, templates, apiConfigs, isOnline)
    }

    val uiState: StateFlow<PromptStudioUiState> = combine(
        filterState,
        modalsState,
        baseDataFlow
    ) { filter, modals, data ->
        val q = filter.searchQuery.trim().lowercase()
        val collectionsById = data.collections.associateBy { it.id }

        val filtered = data.templates.filter { tpl ->
            val matchesFav = !filter.favoritesOnly || tpl.isFavorite
            val matchesCat = filter.selectedCategory == PromptCategory.ALL ||
                tpl.category == filter.selectedCategory
            val matchesCol = filter.selectedCollectionId == null ||
                tpl.collectionId == filter.selectedCollectionId
            val colName = tpl.collectionId?.let { collectionsById[it]?.name.orEmpty() }.orEmpty()
            val matchesQuery = q.isBlank() ||
                tpl.title.lowercase().contains(q) ||
                tpl.description.lowercase().contains(q) ||
                tpl.templateText.lowercase().contains(q) ||
                tpl.tags.any { it.lowercase().contains(q) } ||
                colName.lowercase().contains(q)
            matchesFav && matchesCat && matchesCol && matchesQuery
        }

        val collectionCounts = data.templates
            .mapNotNull { it.collectionId }
            .groupingBy { it }
            .eachCount()

        val activeCustom = data.apiConfigs.firstOrNull { it.isActive }
        val providerLabel = activeCustom?.let { "${it.name} · ${it.modelId}" }
            ?: repository.activeProviderDisplayName

        PromptStudioUiState(
            searchQuery = filter.searchQuery,
            selectedCategory = filter.selectedCategory,
            selectedCollectionId = filter.selectedCollectionId,
            favoritesOnly = filter.favoritesOnly,
            collections = data.collections,
            allTemplates = data.templates,
            filteredTemplates = filtered,
            favoriteCount = data.templates.count { it.isFavorite },
            collectionCounts = collectionCounts,
            previewState = modals.preview,
            editorState = modals.editor,
            collectionEditorState = modals.collectionEditor,
            activeProviderLabel = providerLabel,
            isOffline = !data.isOnline,
            statusBanner = filter.statusBanner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PromptStudioUiState(
            activeProviderLabel = repository.activeProviderDisplayName,
            isOffline = !networkMonitor.isCurrentlyOnline()
        )
    )

    fun onSearchQueryChanged(query: String) {
        filterState.update { it.copy(searchQuery = query) }
    }

    fun selectCategory(category: PromptCategory) {
        filterState.update { it.copy(selectedCategory = category) }
    }

    fun selectCollection(collectionId: String?) {
        filterState.update { current ->
            val nextId = if (current.selectedCollectionId == collectionId) null else collectionId
            current.copy(selectedCollectionId = nextId)
        }
    }

    fun toggleFavoritesFilter() {
        filterState.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    }

    fun clearFilters() {
        filterState.update {
            it.copy(
                searchQuery = "",
                selectedCategory = PromptCategory.ALL,
                selectedCollectionId = null,
                favoritesOnly = false
            )
        }
    }

    fun clearStatusBanner() {
        filterState.update { it.copy(statusBanner = null) }
    }

    fun toggleFavorite(template: PromptTemplate) {
        val next = !template.isFavorite
        viewModelScope.launch {
            repository.toggleFavorite(template.id, next)
            modalsState.update { modals ->
                val cur = modals.preview
                if (cur != null && cur.template.id == template.id) {
                    modals.copy(preview = cur.copy(template = cur.template.copy(isFavorite = next)))
                } else {
                    modals
                }
            }
        }
    }

    fun openPreview(template: PromptTemplate) {
        optimizeJob?.cancel()
        modalsState.update {
            it.copy(
                preview = PromptPreviewState(
                    template = template,
                    variableValues = emptyMap(),
                    selectedToolId = template.recommendedToolId
                )
            )
        }
    }

    fun closePreview() {
        optimizeJob?.cancel()
        modalsState.update { it.copy(preview = null) }
    }

    fun onPreviewVariableChanged(key: String, value: String) {
        modalsState.update { modals ->
            val cur = modals.preview ?: return@update modals
            modals.copy(
                preview = cur.copy(variableValues = cur.variableValues + (key to value))
            )
        }
    }

    fun onPreviewTargetToolSelected(toolId: AiToolId?) {
        modalsState.update { modals ->
            val cur = modals.preview ?: return@update modals
            modals.copy(preview = cur.copy(selectedToolId = toolId))
        }
    }

    fun optimizePreviewPrompt() {
        val preview = modalsState.value.preview ?: return
        if (!networkMonitor.isCurrentlyOnline()) {
            modalsState.update { modals ->
                modals.copy(
                    preview = modals.preview?.copy(
                        optimizeError = "Offline — connect to the internet to run AI Prompt Optimization."
                    )
                )
            }
            return
        }

        optimizeJob?.cancel()
        modalsState.update { modals ->
            modals.copy(
                preview = modals.preview?.copy(
                    isOptimizing = true,
                    optimizedSuggestion = "",
                    optimizeError = null
                )
            )
        }

        optimizeJob = viewModelScope.launch {
            val builder = StringBuilder()
            try {
                repository.streamOptimizePrompt(
                    rawPrompt = preview.template.templateText,
                    goalHint = preview.template.description,
                    category = preview.template.category
                )
                    .coalesceChunks(minEmitIntervalMs = 40L)
                    .collect { chunk ->
                    builder.append(chunk)
                    modalsState.update { modals ->
                        modals.copy(
                            preview = modals.preview?.copy(
                                optimizedSuggestion = builder.toString(),
                                isOptimizing = true
                            )
                        )
                    }
                }
                val finalOpt = builder.toString().trim()
                modalsState.update { modals ->
                    modals.copy(
                        preview = modals.preview?.copy(
                            optimizedSuggestion = finalOpt,
                            isOptimizing = false
                        )
                    )
                }
            } catch (e: CancellationException) {
                modalsState.update { modals ->
                    modals.copy(preview = modals.preview?.copy(isOptimizing = false))
                }
                throw e
            } catch (e: Exception) {
                modalsState.update { modals ->
                    modals.copy(
                        preview = modals.preview?.copy(
                            isOptimizing = false,
                            optimizeError = e.message?.takeIf { it.isNotBlank() }
                                ?: "Unable to optimize prompt right now. Check your active AI provider."
                        )
                    )
                }
            }
        }
    }

    fun saveOptimizedPreviewAsTemplate() {
        val preview = modalsState.value.preview ?: return
        val optimized = preview.optimizedSuggestion?.trim().orEmpty()
        if (optimized.isBlank()) return
        viewModelScope.launch {
            val saved = if (preview.template.isCustom) {
                repository.saveTemplate(
                    id = preview.template.id,
                    title = preview.template.title,
                    description = preview.template.description,
                    templateText = optimized,
                    category = preview.template.category,
                    collectionId = preview.template.collectionId,
                    recommendedToolId = preview.template.recommendedToolId,
                    tags = preview.template.tags,
                    isFavorite = preview.template.isFavorite
                )
            } else {
                repository.saveTemplate(
                    id = null,
                    title = "${preview.template.title} (Optimized)",
                    description = preview.template.description,
                    templateText = optimized,
                    category = preview.template.category,
                    collectionId = preview.template.collectionId,
                    recommendedToolId = preview.template.recommendedToolId,
                    tags = (preview.template.tags + "optimized").distinct(),
                    isFavorite = false
                )
            }
            modalsState.update { modals ->
                modals.copy(
                    preview = modals.preview?.copy(
                        template = saved,
                        optimizedSuggestion = null,
                        optimizeError = null
                    )
                )
            }
            filterState.update { it.copy(statusBanner = "Saved optimized prompt \"${saved.title}\"") }
        }
    }

    fun duplicateTemplate(template: PromptTemplate) {
        viewModelScope.launch {
            val copy = repository.duplicateTemplate(template)
            filterState.update { it.copy(statusBanner = "Duplicated as \"${copy.title}\"") }
        }
    }

    fun deleteTemplate(template: PromptTemplate) {
        viewModelScope.launch {
            repository.deleteTemplate(template.id)
            modalsState.update { modals ->
                if (modals.preview?.template?.id == template.id) {
                    modals.copy(preview = null)
                } else {
                    modals
                }
            }
            filterState.update { it.copy(statusBanner = "Deleted \"${template.title}\"") }
        }
    }

    fun launchPreviewInChat(
        autoSend: Boolean,
        onRunInChat: (conversationId: String) -> Unit,
        onPrefillChat: (renderedPrompt: String) -> Unit
    ) {
        val preview = modalsState.value.preview ?: return
        val rendered = preview.renderedPrompt
        if (rendered.isBlank()) return
        viewModelScope.launch {
            if (autoSend) {
                val convId = repository.launchPromptIntoChat(
                    templateId = preview.template.id,
                    title = preview.template.title,
                    category = preview.template.category,
                    renderedPrompt = rendered
                )
                modalsState.update { it.copy(preview = null) }
                onRunInChat(convId)
            } else {
                repository.markPromptUsed(preview.template.id)
                modalsState.update { it.copy(preview = null) }
                onPrefillChat(rendered)
            }
        }
    }

    fun launchPreviewInTool(
        toolId: AiToolId,
        onOpenTool: (toolId: AiToolId, renderedPrompt: String) -> Unit
    ) {
        val preview = modalsState.value.preview ?: return
        val rendered = preview.renderedPrompt
        if (rendered.isBlank()) return
        viewModelScope.launch {
            repository.markPromptUsed(preview.template.id)
            modalsState.update { it.copy(preview = null) }
            onOpenTool(toolId, rendered)
        }
    }

    // --- Custom Prompt Editor & Optimizer ---

    fun openNewPromptEditor(initialCollectionId: String? = filterState.value.selectedCollectionId) {
        optimizeJob?.cancel()
        modalsState.update {
            it.copy(
                preview = null,
                editor = PromptEditorState(
                    category = PromptCategory.CUSTOM,
                    collectionId = initialCollectionId
                )
            )
        }
    }

    fun openEditPromptEditor(template: PromptTemplate) {
        optimizeJob?.cancel()
        modalsState.update {
            it.copy(
                preview = null,
                editor = PromptEditorState(
                    editingId = if (template.isCustom) template.id else null,
                    title = if (template.isCustom) template.title else "${template.title} (Custom)",
                    description = template.description,
                    templateText = template.templateText,
                    category = template.category,
                    collectionId = template.collectionId,
                    recommendedToolId = template.recommendedToolId,
                    tagsText = template.tags.joinToString(", ")
                )
            )
        }
    }

    fun closePromptEditor() {
        optimizeJob?.cancel()
        modalsState.update { it.copy(editor = null) }
    }

    fun updateEditor(transform: (PromptEditorState) -> PromptEditorState) {
        modalsState.update { modals ->
            val cur = modals.editor ?: return@update modals
            modals.copy(editor = transform(cur).copy(validationError = null))
        }
    }

    fun insertVariableSnippet(variableName: String) {
        modalsState.update { modals ->
            val cur = modals.editor ?: return@update modals
            val token = "{{$variableName}}"
            val separator = if (cur.templateText.isBlank() || cur.templateText.endsWith(" ") || cur.templateText.endsWith("\n")) "" else " "
            modals.copy(
                editor = cur.copy(
                    templateText = "${cur.templateText}$separator$token",
                    validationError = null
                )
            )
        }
    }

    fun optimizeEditorDraft() {
        val editor = modalsState.value.editor ?: return
        val raw = editor.templateText.trim()
        if (raw.isBlank()) {
            modalsState.update { modals ->
                modals.copy(
                    editor = modals.editor?.copy(
                        validationError = "Enter a draft prompt or brief idea first so AI can optimize it."
                    )
                )
            }
            return
        }
        if (!networkMonitor.isCurrentlyOnline()) {
            modalsState.update { modals ->
                modals.copy(
                    editor = modals.editor?.copy(
                        optimizeError = "Offline — connect to the internet to run AI Prompt Optimization."
                    )
                )
            }
            return
        }

        optimizeJob?.cancel()
        modalsState.update { modals ->
            modals.copy(
                editor = modals.editor?.copy(
                    isOptimizing = true,
                    optimizedDraft = "",
                    optimizeError = null
                )
            )
        }

        optimizeJob = viewModelScope.launch {
            val builder = StringBuilder()
            try {
                repository.streamOptimizePrompt(
                    rawPrompt = raw,
                    goalHint = editor.description.ifBlank { editor.title },
                    category = editor.category
                )
                    .coalesceChunks(minEmitIntervalMs = 40L)
                    .collect { chunk ->
                    builder.append(chunk)
                    modalsState.update { modals ->
                        modals.copy(
                            editor = modals.editor?.copy(
                                optimizedDraft = builder.toString(),
                                isOptimizing = true
                            )
                        )
                    }
                }
                val finalOpt = builder.toString().trim()
                modalsState.update { modals ->
                    modals.copy(
                        editor = modals.editor?.copy(
                            optimizedDraft = finalOpt,
                            isOptimizing = false
                        )
                    )
                }
            } catch (e: CancellationException) {
                modalsState.update { modals ->
                    modals.copy(editor = modals.editor?.copy(isOptimizing = false))
                }
                throw e
            } catch (e: Exception) {
                modalsState.update { modals ->
                    modals.copy(
                        editor = modals.editor?.copy(
                            isOptimizing = false,
                            optimizeError = e.message?.takeIf { it.isNotBlank() }
                                ?: "Unable to optimize draft right now."
                        )
                    )
                }
            }
        }
    }

    fun applyOptimizedEditorDraft() {
        modalsState.update { modals ->
            val cur = modals.editor ?: return@update modals
            val opt = cur.optimizedDraft?.trim().orEmpty()
            if (opt.isBlank()) return@update modals
            modals.copy(
                editor = cur.copy(
                    templateText = opt,
                    optimizedDraft = null,
                    optimizeError = null
                )
            )
        }
    }

    fun dismissOptimizedEditorDraft() {
        modalsState.update { modals ->
            modals.copy(editor = modals.editor?.copy(optimizedDraft = null, optimizeError = null))
        }
    }

    fun savePromptFromEditor() {
        val editor = modalsState.value.editor ?: return
        val cleanTitle = editor.title.trim()
        val cleanBody = editor.templateText.trim()
        if (cleanTitle.isBlank()) {
            modalsState.update { it.copy(editor = editor.copy(validationError = "Please enter a prompt title.")) }
            return
        }
        if (cleanBody.isBlank()) {
            modalsState.update { it.copy(editor = editor.copy(validationError = "Please write the prompt template text.")) }
            return
        }
        val parsedTags = editor.tagsText
            .split(',')
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }

        viewModelScope.launch {
            val saved = repository.saveTemplate(
                id = editor.editingId,
                title = cleanTitle,
                description = editor.description,
                templateText = cleanBody,
                category = editor.category,
                collectionId = editor.collectionId,
                recommendedToolId = editor.recommendedToolId,
                tags = parsedTags
            )
            modalsState.update { it.copy(editor = null) }
            filterState.update { it.copy(statusBanner = "Saved \"${saved.title}\" locally") }
        }
    }

    // --- Reusable Collections ---

    fun openNewCollectionDialog() {
        modalsState.update {
            it.copy(collectionEditor = CollectionEditorState())
        }
    }

    fun openEditCollectionDialog(collection: PromptCollection) {
        modalsState.update {
            it.copy(
                collectionEditor = CollectionEditorState(
                    editingId = collection.id,
                    name = collection.name,
                    description = collection.description,
                    accentHex = collection.accentHex
                )
            )
        }
    }

    fun closeCollectionDialog() {
        modalsState.update { it.copy(collectionEditor = null) }
    }

    fun updateCollectionEditor(transform: (CollectionEditorState) -> CollectionEditorState) {
        modalsState.update { modals ->
            val cur = modals.collectionEditor ?: return@update modals
            modals.copy(collectionEditor = transform(cur).copy(validationError = null))
        }
    }

    fun saveCollectionFromEditor() {
        val col = modalsState.value.collectionEditor ?: return
        val cleanName = col.name.trim()
        if (cleanName.isBlank()) {
            modalsState.update { it.copy(collectionEditor = col.copy(validationError = "Enter a collection name.")) }
            return
        }
        viewModelScope.launch {
            val saved = repository.saveCollection(
                id = col.editingId,
                name = cleanName,
                description = col.description,
                accentHex = col.accentHex
            )
            modalsState.update { it.copy(collectionEditor = null) }
            filterState.update {
                it.copy(
                    selectedCollectionId = saved.id,
                    statusBanner = "Saved collection \"${saved.name}\""
                )
            }
        }
    }

    fun deleteCollection(collection: PromptCollection) {
        viewModelScope.launch {
            repository.deleteCollection(collection.id)
            filterState.update { cur ->
                cur.copy(
                    selectedCollectionId = if (cur.selectedCollectionId == collection.id) null else cur.selectedCollectionId,
                    statusBanner = "Removed collection \"${collection.name}\""
                )
            }
        }
    }

    override fun onCleared() {
        optimizeJob?.cancel()
        super.onCleared()
    }

    private data class BaseDataSnapshot(
        val collections: List<PromptCollection>,
        val templates: List<PromptTemplate>,
        val apiConfigs: List<com.pikaa.ai.domain.model.CustomApiConfig>,
        val isOnline: Boolean
    )

    companion object {
        fun factory(
            repository: PromptStudioRepository,
            customApiConfigRepository: CustomApiConfigRepository,
            networkMonitor: NetworkMonitor
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PromptStudioViewModel(
                    repository = repository,
                    customApiConfigRepository = customApiConfigRepository,
                    networkMonitor = networkMonitor
                ) as T
            }
        }
    }
}
