package com.pikaa.ai.ui.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.ai.coalesceChunks
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.repository.AiToolsHubRepository
import com.pikaa.ai.domain.model.AiToolCatalog
import com.pikaa.ai.domain.model.AiToolCategory
import com.pikaa.ai.domain.model.AiToolId
import com.pikaa.ai.domain.model.AiToolSpec
import com.pikaa.ai.domain.model.ToolHistoryEntry
import com.pikaa.ai.domain.model.ToolPromptPreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ToolsHubSectionTab(val label: String) {
    TOOLS("AI Tools"),
    HISTORY("History")
}

data class ActiveToolRunnerState(
    val tool: AiToolSpec,
    val selectedOption: String = tool.defaultOption,
    val inputText: String = "",
    val outputText: String = "",
    val isRunning: Boolean = false,
    val errorMessage: String? = null,
    val savedWorkspaceTitle: String? = null
)

data class AiToolsHubUiState(
    val selectedSection: ToolsHubSectionTab = ToolsHubSectionTab.TOOLS,
    val searchQuery: String = "",
    val selectedCategory: AiToolCategory = AiToolCategory.ALL,
    val historyToolFilter: AiToolId? = null,
    val allTools: List<AiToolSpec> = AiToolCatalog.allTools,
    val filteredTools: List<AiToolSpec> = AiToolCatalog.allTools,
    val allHistory: List<ToolHistoryEntry> = emptyList(),
    val filteredHistory: List<ToolHistoryEntry> = emptyList(),
    val activeRunner: ActiveToolRunnerState? = null,
    val activeProviderLabel: String = "Gemini · Live",
    val isOffline: Boolean = false,
    val statusBanner: String? = null
)

private data class ToolsFilterState(
    val section: ToolsHubSectionTab = ToolsHubSectionTab.TOOLS,
    val query: String = "",
    val category: AiToolCategory = AiToolCategory.ALL,
    val historyToolFilter: AiToolId? = null,
    val statusBanner: String? = null
)

class AiToolsHubViewModel(
    private val repository: AiToolsHubRepository,
    private val customApiConfigRepository: CustomApiConfigRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val filterState = MutableStateFlow(ToolsFilterState())
    private val runnerState = MutableStateFlow<ActiveToolRunnerState?>(null)
    private var inlineJob: Job? = null

    val uiState: StateFlow<AiToolsHubUiState> = combine(
        filterState,
        runnerState,
        repository.observeHistory(limit = 100),
        customApiConfigRepository.configsFlow,
        networkMonitor.isOnlineFlow
    ) { filter, runner, history, apiConfigs, isOnline ->
        val q = filter.query.trim().lowercase()
        val tools = AiToolCatalog.allTools.filter { spec ->
            val matchesCat = filter.category == AiToolCategory.ALL || spec.category == filter.category
            val matchesQuery = q.isBlank() ||
                spec.title.lowercase().contains(q) ||
                spec.shortSubtitle.lowercase().contains(q) ||
                spec.badgeText.lowercase().contains(q) ||
                spec.presets.any { it.title.lowercase().contains(q) }
            matchesCat && matchesQuery
        }

        val filteredHistory = history.filter { item ->
            val matchesTool = filter.historyToolFilter == null || item.toolId == filter.historyToolFilter
            val matchesQuery = q.isBlank() ||
                item.title.lowercase().contains(q) ||
                item.toolId.displayName.lowercase().contains(q) ||
                item.inputPreview.lowercase().contains(q) ||
                item.outputPreview.lowercase().contains(q)
            matchesTool && matchesQuery
        }

        val activeCustom = apiConfigs.firstOrNull { it.isActive }
        val providerLabel = activeCustom?.let { "${it.name} · ${it.modelId}" }
            ?: repository.activeProviderDisplayName

        AiToolsHubUiState(
            selectedSection = filter.section,
            searchQuery = filter.query,
            selectedCategory = filter.category,
            historyToolFilter = filter.historyToolFilter,
            allTools = AiToolCatalog.allTools,
            filteredTools = tools,
            allHistory = history,
            filteredHistory = filteredHistory,
            activeRunner = runner,
            activeProviderLabel = providerLabel,
            isOffline = !isOnline,
            statusBanner = filter.statusBanner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AiToolsHubUiState(
            activeProviderLabel = repository.activeProviderDisplayName,
            isOffline = !networkMonitor.isCurrentlyOnline()
        )
    )

    fun selectSection(section: ToolsHubSectionTab) {
        filterState.update { it.copy(section = section) }
    }

    fun onSearchQueryChanged(query: String) {
        filterState.update { it.copy(query = query) }
    }

    fun selectCategory(category: AiToolCategory) {
        filterState.update { it.copy(category = category) }
    }

    fun selectHistoryToolFilter(toolId: AiToolId?) {
        filterState.update { it.copy(historyToolFilter = toolId) }
    }

    fun clearStatusBanner() {
        filterState.update { it.copy(statusBanner = null) }
    }

    fun openToolRunner(tool: AiToolSpec, initialInput: String = "", initialOption: String? = null) {
        inlineJob?.cancel()
        runnerState.value = ActiveToolRunnerState(
            tool = tool,
            selectedOption = initialOption?.takeIf { it in tool.options } ?: tool.defaultOption,
            inputText = initialInput
        )
    }

    fun openToolById(toolId: AiToolId, initialInput: String = "") {
        openToolRunner(AiToolCatalog.byId(toolId), initialInput = initialInput)
    }

    fun openToolWithPreset(tool: AiToolSpec, preset: ToolPromptPreset) {
        inlineJob?.cancel()
        runnerState.value = ActiveToolRunnerState(
            tool = tool,
            selectedOption = tool.defaultOption,
            inputText = preset.promptTemplate
        )
    }

    fun openFromHistory(entry: ToolHistoryEntry) {
        val spec = AiToolCatalog.byId(entry.toolId)
        inlineJob?.cancel()
        runnerState.value = ActiveToolRunnerState(
            tool = spec,
            selectedOption = entry.optionUsed.takeIf { it in spec.options } ?: spec.defaultOption,
            inputText = entry.inputPreview,
            outputText = entry.outputPreview
        )
    }

    fun closeToolRunner() {
        inlineJob?.cancel()
        runnerState.value = null
    }

    fun onRunnerOptionSelected(option: String) {
        runnerState.update { current ->
            current?.copy(selectedOption = option, errorMessage = null)
        }
    }

    fun onRunnerInputChanged(text: String) {
        runnerState.update { current ->
            current?.copy(inputText = text, errorMessage = null)
        }
    }

    fun applyPromptPreset(preset: ToolPromptPreset) {
        runnerState.update { current ->
            if (current == null) return@update null
            val existing = current.inputText.trim()
            val updatedInput = if (existing.isBlank() || current.tool.presets.any { existing.startsWith(it.promptTemplate.trim()) }) {
                preset.promptTemplate
            } else {
                "${preset.promptTemplate}$existing"
            }
            current.copy(inputText = updatedInput, errorMessage = null)
        }
    }

    fun runInlineTool() {
        val current = runnerState.value ?: return
        val input = current.inputText.trim()
        if (input.isBlank()) {
            runnerState.update { it?.copy(errorMessage = "Enter text or pick a prompt preset above first.") }
            return
        }
        if (!networkMonitor.isCurrentlyOnline()) {
            runnerState.update { it?.copy(errorMessage = "You appear to be offline. Connect to the internet to run AI tools.") }
            return
        }

        inlineJob?.cancel()
        runnerState.update {
            it?.copy(
                outputText = "",
                isRunning = true,
                errorMessage = null,
                savedWorkspaceTitle = null
            )
        }

        inlineJob = viewModelScope.launch {
            val builder = StringBuilder()
            try {
                repository.streamInlineTool(
                    spec = current.tool,
                    selectedOption = current.selectedOption,
                    rawInput = input
                )
                    .coalesceChunks(minEmitIntervalMs = 40L)
                    .collect { chunk ->
                    builder.append(chunk)
                    runnerState.update { state ->
                        state?.copy(outputText = builder.toString(), isRunning = true)
                    }
                }
                val finalOutput = builder.toString().trim()
                runnerState.update { state ->
                    state?.copy(outputText = finalOutput, isRunning = false)
                }
                if (finalOutput.isNotBlank()) {
                    val shortTitle = "${current.tool.title}: ${input.replace("\n", " ").take(36)}"
                    repository.recordHistory(
                        toolId = current.tool.id,
                        title = shortTitle,
                        optionUsed = current.selectedOption,
                        inputPreview = input,
                        outputPreview = finalOutput,
                        actionType = "INLINE_RUN"
                    )
                }
            } catch (e: CancellationException) {
                runnerState.update { state -> state?.copy(isRunning = false) }
                throw e
            } catch (e: Exception) {
                runnerState.update { state ->
                    state?.copy(
                        isRunning = false,
                        errorMessage = e.message?.takeIf { it.isNotBlank() }
                            ?: "Unable to complete ${current.tool.title}. Check your active AI provider in Settings."
                    )
                }
            }
        }
    }

    fun stopInlineTool() {
        inlineJob?.cancel()
        runnerState.update { it?.copy(isRunning = false) }
    }

    fun launchToolInChat(
        onOpenChat: (conversationId: String, autoCheck: Boolean, deepResearch: Boolean) -> Unit
    ) {
        val current = runnerState.value ?: return
        val input = current.inputText.trim()
        val hasExistingOutput = current.outputText.isNotBlank() && !current.isRunning
        if (input.isBlank() && !hasExistingOutput) {
            runnerState.update { it?.copy(errorMessage = "Add a prompt or tap a preset before launching in Chat.") }
            return
        }
        inlineJob?.cancel()
        viewModelScope.launch {
            val convId = repository.createChatConversationForTool(
                spec = current.tool,
                selectedOption = current.selectedOption,
                rawInput = input.ifBlank { current.tool.title },
                existingOutput = if (hasExistingOutput) current.outputText else null
            )
            runnerState.value = null
            onOpenChat(
                convId,
                !hasExistingOutput,
                current.tool.useDeepResearchInChat
            )
        }
    }

    fun saveInlineOutputToWorkspace() {
        val current = runnerState.value ?: return
        val output = current.outputText.trim()
        if (output.isBlank()) return
        viewModelScope.launch {
            val saved = repository.saveToolOutputToWorkspace(
                spec = current.tool,
                selectedOption = current.selectedOption,
                inputText = current.inputText,
                outputText = output
            )
            runnerState.update { it?.copy(savedWorkspaceTitle = saved.title) }
            filterState.update { it.copy(statusBanner = "Saved \"${saved.title}\" to AI Workspace") }
        }
    }

    fun recordReusedModuleLaunch(tool: AiToolSpec, moduleLabel: String) {
        viewModelScope.launch {
            repository.recordHistory(
                toolId = tool.id,
                title = "${tool.title} · $moduleLabel",
                optionUsed = moduleLabel,
                inputPreview = "Opened integrated $moduleLabel",
                outputPreview = "Launched existing Novexa $moduleLabel directly",
                actionType = "MODULE_LAUNCH"
            )
        }
    }

    fun deleteHistoryEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteHistoryEntry(entryId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            filterState.update { it.copy(statusBanner = "Tool history cleared") }
        }
    }

    override fun onCleared() {
        inlineJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun factory(
            repository: AiToolsHubRepository,
            customApiConfigRepository: CustomApiConfigRepository,
            networkMonitor: NetworkMonitor
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AiToolsHubViewModel(
                    repository = repository,
                    customApiConfigRepository = customApiConfigRepository,
                    networkMonitor = networkMonitor
                ) as T
            }
        }
    }
}
