package com.pikaa.ai.ui.compare

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.ai.UniversalAiApiException
import com.pikaa.ai.data.ai.coalesceChunks
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.repository.MultiModelCompareRepository
import com.pikaa.ai.domain.model.CompareLayoutMode
import com.pikaa.ai.domain.model.CompareModelResponse
import com.pikaa.ai.domain.model.CompareModelTarget
import com.pikaa.ai.domain.model.CompareSlotStatus
import com.pikaa.ai.domain.model.CompareStarterPrompt
import com.pikaa.ai.domain.model.ComparisonRound
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds

private const val STREAM_INACTIVITY_TIMEOUT_MS = 65_000L
private const val MAX_SELECTED_MODELS = 4

data class MultiModelCompareUiState(
    val availableTargets: List<CompareModelTarget> = emptyList(),
    val selectedTargetIds: Set<String> = emptySet(),
    val rounds: List<ComparisonRound> = emptyList(),
    val composerText: String = "",
    val layoutMode: CompareLayoutMode = CompareLayoutMode.SIDE_BY_SIDE,
    val isAnyStreaming: Boolean = false,
    val isOffline: Boolean = false,
    val showModelPickerSheet: Boolean = false,
    val starterPrompts: List<CompareStarterPrompt> = emptyList(),
    val statusBanner: String? = null
) {
    val selectedTargets: List<CompareModelTarget>
        get() = availableTargets.filter { it.id in selectedTargetIds }
}

private data class CompareUiControls(
    val composerText: String = "",
    val layoutMode: CompareLayoutMode = CompareLayoutMode.SIDE_BY_SIDE,
    val showModelPickerSheet: Boolean = false,
    val statusBanner: String? = null
)

@OptIn(FlowPreview::class)
class MultiModelCompareViewModel(
    private val repository: MultiModelCompareRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val roundsState = MutableStateFlow<List<ComparisonRound>>(emptyList())
    private val selectedTargetIdsState = MutableStateFlow<Set<String>>(emptySet())
    private val hasUserCustomizedSelection = MutableStateFlow(false)
    private val controlsState = MutableStateFlow(CompareUiControls())
    private val starterPrompts = repository.getStarterPrompts()

    /** Keyed by "${roundId}_${targetId}" so individual models can stream, stop, and retry independently. */
    private val activeSlotJobs = ConcurrentHashMap<String, Job>()

    private val availableTargetsFlow = repository.observeAvailableTargets()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val uiState: StateFlow<MultiModelCompareUiState> = combine(
        availableTargetsFlow,
        selectedTargetIdsState,
        roundsState,
        controlsState,
        networkMonitor.isOnlineFlow
    ) { available, selectedIds, rounds, controls, isOnline ->
        val validIds = available.map { it.id }.toSet()
        val effectiveSelected = selectedIds.filter { it in validIds }.toSet().ifEmpty {
            computeDefaultSelection(available)
        }
        MultiModelCompareUiState(
            availableTargets = available,
            selectedTargetIds = effectiveSelected,
            rounds = rounds,
            composerText = controls.composerText,
            layoutMode = controls.layoutMode,
            isAnyStreaming = rounds.any { it.isAnyStreaming },
            isOffline = !isOnline,
            showModelPickerSheet = controls.showModelPickerSheet,
            starterPrompts = starterPrompts,
            statusBanner = controls.statusBanner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MultiModelCompareUiState(
            isOffline = !networkMonitor.isCurrentlyOnline(),
            starterPrompts = starterPrompts
        )
    )

    init {
        viewModelScope.launch {
            availableTargetsFlow.collect { targets ->
                if (targets.isEmpty()) return@collect
                val validIds = targets.map { it.id }.toSet()
                val current = selectedTargetIdsState.value.filter { it in validIds }.toSet()
                if (!hasUserCustomizedSelection.value || current.isEmpty()) {
                    selectedTargetIdsState.value = computeDefaultSelection(targets)
                } else if (current != selectedTargetIdsState.value) {
                    selectedTargetIdsState.value = current
                }
            }
        }
    }

    fun onComposerTextChanged(value: String) {
        controlsState.update { it.copy(composerText = value) }
    }

    fun toggleLayoutMode() {
        controlsState.update {
            val next = if (it.layoutMode == CompareLayoutMode.SIDE_BY_SIDE) {
                CompareLayoutMode.STACKED
            } else {
                CompareLayoutMode.SIDE_BY_SIDE
            }
            it.copy(layoutMode = next)
        }
    }

    fun openModelPicker() {
        controlsState.update { it.copy(showModelPickerSheet = true) }
    }

    fun closeModelPicker() {
        controlsState.update { it.copy(showModelPickerSheet = false) }
    }

    fun clearStatusBanner() {
        controlsState.update { it.copy(statusBanner = null) }
    }

    fun toggleTargetSelection(targetId: String) {
        val available = availableTargetsFlow.value
        val target = available.firstOrNull { it.id == targetId } ?: return
        hasUserCustomizedSelection.value = true
        val current = selectedTargetIdsState.value.ifEmpty { computeDefaultSelection(available) }

        if (targetId in current) {
            if (current.size <= 1) {
                controlsState.update {
                    it.copy(statusBanner = "Keep at least 1 model selected for comparison.")
                }
                return
            }
            selectedTargetIdsState.value = current - targetId
        } else {
            if (!target.isAvailable && !target.availabilityWarning.isNullOrBlank()) {
                controlsState.update {
                    it.copy(statusBanner = "${target.displayName}: ${target.availabilityWarning}")
                }
                return
            }
            if (current.size >= MAX_SELECTED_MODELS) {
                controlsState.update {
                    it.copy(statusBanner = "Up to $MAX_SELECTED_MODELS models can be compared at once.")
                }
                return
            }
            selectedTargetIdsState.value = current + targetId
        }
    }

    fun sendComparisonPrompt(overridePrompt: String? = null) {
        val rawPrompt = (overridePrompt ?: controlsState.value.composerText).trim()
        if (rawPrompt.isBlank()) return

        val targets = uiState.value.selectedTargets
        if (targets.isEmpty()) {
            controlsState.update {
                it.copy(
                    showModelPickerSheet = true,
                    statusBanner = "Select at least one configured model to start comparing."
                )
            }
            return
        }

        if (!networkMonitor.isCurrentlyOnline()) {
            controlsState.update {
                it.copy(statusBanner = "You appear to be offline. Reconnect to compare AI models.")
            }
            return
        }

        val priorRounds = roundsState.value
        val contextHistory = repository.buildHistoryFromRounds(priorRounds)
        val now = System.currentTimeMillis()
        val roundId = UUID.randomUUID().toString()

        val initialSlots = targets.map { target ->
            if (!target.isAvailable) {
                CompareModelResponse(
                    target = target,
                    status = CompareSlotStatus.ERROR,
                    errorMessage = target.availabilityWarning ?: "Provider is missing configuration.",
                    startedAtMs = now
                )
            } else {
                CompareModelResponse(
                    target = target,
                    status = CompareSlotStatus.STREAMING,
                    content = "",
                    startedAtMs = now
                )
            }
        }

        val newRound = ComparisonRound(
            id = roundId,
            prompt = rawPrompt,
            createdAt = now,
            responses = initialSlots
        )

        controlsState.update { it.copy(composerText = "", statusBanner = null) }
        roundsState.update { it + newRound }

        // Dispatch truly simultaneous parallel coroutines — one per model
        targets.filter { it.isAvailable }.forEach { target ->
            launchSlotStream(
                roundId = roundId,
                target = target,
                prompt = rawPrompt,
                contextHistory = contextHistory
            )
        }
    }

    fun retrySingleModel(roundId: String, targetId: String) {
        if (!networkMonitor.isCurrentlyOnline()) {
            controlsState.update {
                it.copy(statusBanner = "You appear to be offline. Reconnect to retry this model.")
            }
            return
        }
        val currentRounds = roundsState.value
        val roundIndex = currentRounds.indexOfFirst { it.id == roundId }
        if (roundIndex < 0) return
        val round = currentRounds[roundIndex]
        val existingSlot = round.responses.firstOrNull { it.target.id == targetId } ?: return

        // Use latest updated target config in case the user fixed their API key/model in Settings
        val refreshedTarget = availableTargetsFlow.value.firstOrNull { it.id == targetId }
            ?: existingSlot.target
        if (!refreshedTarget.isAvailable) {
            updateSlot(roundId, targetId) { slot ->
                slot.copy(
                    target = refreshedTarget,
                    status = CompareSlotStatus.ERROR,
                    errorMessage = refreshedTarget.availabilityWarning ?: "Provider is not configured."
                )
            }
            return
        }

        val priorRounds = currentRounds.take(roundIndex)
        val contextHistory = repository.buildHistoryFromRounds(priorRounds)
        val startMs = System.currentTimeMillis()

        updateSlot(roundId, targetId) { slot ->
            slot.copy(
                target = refreshedTarget,
                status = CompareSlotStatus.STREAMING,
                content = "",
                errorMessage = null,
                startedAtMs = startMs,
                firstTokenLatencyMs = null,
                totalDurationMs = null,
                wordCount = 0
            )
        }

        launchSlotStream(
            roundId = roundId,
            target = refreshedTarget,
            prompt = round.prompt,
            contextHistory = contextHistory
        )
    }

    fun stopSingleModel(roundId: String, targetId: String) {
        val jobKey = slotJobKey(roundId, targetId)
        activeSlotJobs.remove(jobKey)?.cancel()
        updateSlot(roundId, targetId) { slot ->
            if (slot.status == CompareSlotStatus.STREAMING) {
                val elapsed = (System.currentTimeMillis() - slot.startedAtMs).coerceAtLeast(1L)
                slot.copy(
                    status = CompareSlotStatus.STOPPED,
                    totalDurationMs = elapsed
                )
            } else {
                slot
            }
        }
    }

    fun stopAllStreaming() {
        val keys = activeSlotJobs.keys.toList()
        keys.forEach { key -> activeSlotJobs.remove(key)?.cancel() }
        val now = System.currentTimeMillis()
        roundsState.update { list ->
            list.map { round ->
                round.copy(
                    responses = round.responses.map { slot ->
                        if (slot.status == CompareSlotStatus.STREAMING) {
                            slot.copy(
                                status = CompareSlotStatus.STOPPED,
                                totalDurationMs = (now - slot.startedAtMs).coerceAtLeast(1L)
                            )
                        } else {
                            slot
                        }
                    }
                )
            }
        }
    }

    fun selectPreferredResponse(roundId: String, targetId: String) {
        roundsState.update { list ->
            list.map { round ->
                if (round.id != roundId) {
                    round
                } else {
                    val alreadyPreferred = round.responses.firstOrNull { it.target.id == targetId }?.isPreferred == true
                    round.copy(
                        responses = round.responses.map { slot ->
                            slot.copy(isPreferred = !alreadyPreferred && slot.target.id == targetId)
                        }
                    )
                }
            }
        }
    }

    fun continueInChat(
        roundId: String,
        targetId: String,
        onOpenChat: (conversationId: String) -> Unit
    ) {
        val currentRounds = roundsState.value
        val round = currentRounds.firstOrNull { it.id == roundId } ?: return
        val response = round.responses.firstOrNull { it.target.id == targetId } ?: return
        if (response.content.isBlank()) return

        viewModelScope.launch {
            val convId = repository.promotePreferredToChat(
                rounds = currentRounds,
                selectedRound = round,
                preferredResponse = response
            )
            onOpenChat(convId)
        }
    }

    fun saveResponseToWorkspace(roundId: String, targetId: String) {
        val round = roundsState.value.firstOrNull { it.id == roundId } ?: return
        val response = round.responses.firstOrNull { it.target.id == targetId } ?: return
        if (response.content.isBlank()) return

        viewModelScope.launch {
            val saved = repository.savePreferredToWorkspace(round.prompt, response)
            controlsState.update {
                it.copy(statusBanner = "Saved \"${saved.title}\" to AI Workspace")
            }
        }
    }

    fun clearSession() {
        stopAllStreaming()
        roundsState.value = emptyList()
        controlsState.update { it.copy(statusBanner = "Comparison session cleared") }
    }

    private fun launchSlotStream(
        roundId: String,
        target: CompareModelTarget,
        prompt: String,
        contextHistory: List<com.pikaa.ai.domain.model.ChatMessage>
    ) {
        val jobKey = slotJobKey(roundId, target.id)
        activeSlotJobs.remove(jobKey)?.cancel()

        val startMs = System.currentTimeMillis()
        val job = viewModelScope.launch {
            val buffer = StringBuilder()
            var firstTokenMs: Long? = null
            try {
                repository.streamForTarget(
                    target = target,
                    prompt = prompt,
                    history = contextHistory
                )
                    .timeout(STREAM_INACTIVITY_TIMEOUT_MS.milliseconds)
                    .coalesceChunks(minEmitIntervalMs = 45L)
                    .collect { chunk ->
                        if (chunk.isNotEmpty()) {
                            if (firstTokenMs == null) {
                                firstTokenMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                            }
                            buffer.append(chunk)
                            val liveText = buffer.toString()
                            updateSlot(roundId, target.id) { slot ->
                                slot.copy(
                                    status = CompareSlotStatus.STREAMING,
                                    content = liveText,
                                    firstTokenLatencyMs = firstTokenMs,
                                    wordCount = countWords(liveText),
                                    errorMessage = null
                                )
                            }
                        }
                    }

                val finalText = buffer.toString().trim()
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                if (finalText.isEmpty()) {
                    updateSlot(roundId, target.id) { slot ->
                        slot.copy(
                            status = CompareSlotStatus.ERROR,
                            totalDurationMs = elapsed,
                            errorMessage = "${target.displayName} returned an empty response. Tap Retry to try again."
                        )
                    }
                } else {
                    updateSlot(roundId, target.id) { slot ->
                        slot.copy(
                            status = CompareSlotStatus.COMPLETED,
                            content = finalText,
                            firstTokenLatencyMs = firstTokenMs ?: elapsed,
                            totalDurationMs = elapsed,
                            wordCount = countWords(finalText),
                            errorMessage = null
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                val partial = buffer.toString().trim()
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                updateSlot(roundId, target.id) { slot ->
                    if (partial.isNotEmpty()) {
                        slot.copy(
                            status = CompareSlotStatus.COMPLETED,
                            content = partial,
                            totalDurationMs = elapsed,
                            wordCount = countWords(partial)
                        )
                    } else {
                        slot.copy(
                            status = CompareSlotStatus.ERROR,
                            totalDurationMs = elapsed,
                            errorMessage = "${target.displayName} timed out before responding. Tap Retry."
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val friendlyError = when (e) {
                    is UniversalAiApiException -> e.userFriendlyMessage
                    is IOException -> e.message?.take(180)?.ifBlank { null }
                        ?: "Network error while contacting ${target.displayName}."
                    else -> e.message?.take(180)?.ifBlank { null }
                        ?: "${target.displayName} failed to respond. Check API settings or retry."
                }
                updateSlot(roundId, target.id) { slot ->
                    slot.copy(
                        status = CompareSlotStatus.ERROR,
                        content = buffer.toString().trim(),
                        totalDurationMs = elapsed,
                        errorMessage = friendlyError
                    )
                }
            } finally {
                activeSlotJobs.remove(jobKey)
            }
        }
        activeSlotJobs[jobKey] = job
    }

    private fun updateSlot(
        roundId: String,
        targetId: String,
        transform: (CompareModelResponse) -> CompareModelResponse
    ) {
        roundsState.update { list ->
            list.map { round ->
                if (round.id != roundId) {
                    round
                } else {
                    round.copy(
                        responses = round.responses.map { slot ->
                            if (slot.target.id == targetId) transform(slot) else slot
                        }
                    )
                }
            }
        }
    }

    private fun computeDefaultSelection(available: List<CompareModelTarget>): Set<String> {
        val ready = available.filter { it.isAvailable }
        val customReady = ready.filter { it.id.startsWith("custom_") }
        return when {
            customReady.size >= 2 -> customReady.take(3).map { it.id }.toSet()
            customReady.size == 1 -> buildSet {
                add(customReady.first().id)
                ready.firstOrNull { it.id == MultiModelCompareRepository.TARGET_BUILTIN_GEMINI_FLASH }
                    ?.let { add(it.id) }
            }
            else -> ready.take(2).map { it.id }.toSet()
        }
    }

    private fun slotJobKey(roundId: String, targetId: String): String = "${roundId}_$targetId"

    private fun countWords(text: String): Int {
        var count = 0
        var inWord = false
        for (i in 0 until text.length) {
            if (text[i].isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                count++
            }
        }
        return count
    }

    override fun onCleared() {
        activeSlotJobs.values.forEach { it.cancel() }
        activeSlotJobs.clear()
        super.onCleared()
    }

    companion object {
        fun factory(
            repository: MultiModelCompareRepository,
            networkMonitor: NetworkMonitor
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MultiModelCompareViewModel(
                    repository = repository,
                    networkMonitor = networkMonitor
                ) as T
            }
        }
    }
}
