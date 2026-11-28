package com.pikaa.ai.ui.image

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.telemetry.AnalyticsAndCrashLogger
import com.pikaa.ai.data.telemetry.LocalAnalyticsAndCrashLogger
import com.pikaa.ai.data.vision.ImageGenerationClient
import com.pikaa.ai.domain.model.GeneratedImageItem
import com.pikaa.ai.domain.model.ImageAspectRatio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ImageStudioMode {
    GENERATE,
    EDIT
}

data class ImageStudioUiState(
    val mode: ImageStudioMode = ImageStudioMode.GENERATE,
    val prompt: String = "",
    val selectedAspectRatio: ImageAspectRatio = ImageAspectRatio.SQUARE,
    val enhancePromptEnabled: Boolean = true,
    val sourceImageBase64: String? = null,
    val isGenerating: Boolean = false,
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val latestResult: GeneratedImageItem? = null,
    val recentResults: List<GeneratedImageItem> = emptyList()
)

class ImageStudioViewModel(
    private val imageGenerationClient: ImageGenerationClient,
    private val networkMonitor: NetworkMonitor,
    private val analyticsAndCrashLogger: AnalyticsAndCrashLogger? = null
) : ViewModel() {

    private val internalState = MutableStateFlow(ImageStudioUiState())
    private var generationJob: Job? = null

    private val isOnlineFlow = networkMonitor.isOnlineFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = networkMonitor.isCurrentlyOnline()
    )

    val uiState: StateFlow<ImageStudioUiState> = combine(
        internalState,
        isOnlineFlow
    ) { state, online ->
        state.copy(isOffline = !online)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ImageStudioUiState(isOffline = !networkMonitor.isCurrentlyOnline())
    )

    fun setMode(mode: ImageStudioMode) {
        internalState.value = internalState.value.copy(mode = mode, errorMessage = null)
    }

    fun onPromptChanged(value: String) {
        internalState.value = internalState.value.copy(prompt = value, errorMessage = null)
    }

    fun appendStylePreset(style: String) {
        val current = internalState.value.prompt.trim()
        val next = if (current.isEmpty()) "$style style: " else "$current, $style style"
        internalState.value = internalState.value.copy(prompt = next, errorMessage = null)
    }

    fun selectAspectRatio(ratio: ImageAspectRatio) {
        internalState.value = internalState.value.copy(selectedAspectRatio = ratio)
    }

    fun toggleEnhancePrompt(enabled: Boolean) {
        internalState.value = internalState.value.copy(enhancePromptEnabled = enabled)
    }

    fun setSourceImageBase64(base64: String?) {
        internalState.value = internalState.value.copy(
            sourceImageBase64 = base64,
            mode = if (!base64.isNullOrBlank()) ImageStudioMode.EDIT else internalState.value.mode,
            errorMessage = null
        )
    }

    fun useGeneratedImageForEdit(item: GeneratedImageItem) {
        internalState.value = internalState.value.copy(
            mode = ImageStudioMode.EDIT,
            sourceImageBase64 = item.imageBase64,
            prompt = "",
            errorMessage = null
        )
    }

    fun selectHistoryItem(item: GeneratedImageItem) {
        internalState.value = internalState.value.copy(latestResult = item)
    }

    fun dismissError() {
        internalState.value = internalState.value.copy(errorMessage = null)
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null
        internalState.value = internalState.value.copy(isGenerating = false)
    }

    fun submitGeneration() {
        val snapshot = internalState.value
        val cleanPrompt = snapshot.prompt.trim()
        if (cleanPrompt.isEmpty() || snapshot.isGenerating) return

        if (snapshot.mode == ImageStudioMode.EDIT && snapshot.sourceImageBase64.isNullOrBlank()) {
            internalState.value = snapshot.copy(
                errorMessage = "Please select a photo from your gallery first to edit it."
            )
            return
        }

        if (!networkMonitor.isCurrentlyOnline()) {
            internalState.value = snapshot.copy(
                errorMessage = "You're offline. Reconnect to the internet to generate or edit images."
            )
            return
        }

        internalState.value = snapshot.copy(
            isGenerating = true,
            errorMessage = null
        )

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            try {
                val result = imageGenerationClient.generateOrEdit(
                    prompt = cleanPrompt,
                    inputImageBase64 = if (snapshot.mode == ImageStudioMode.EDIT) snapshot.sourceImageBase64 else null,
                    aspectRatio = snapshot.selectedAspectRatio,
                    enhancePromptEnabled = snapshot.enhancePromptEnabled
                )
                result.fold(
                    onSuccess = { generated ->
                        analyticsAndCrashLogger?.logEvent(
                            LocalAnalyticsAndCrashLogger.EVENT_IMAGE_GENERATED,
                            LocalAnalyticsAndCrashLogger.CATEGORY_VISION,
                            if (snapshot.mode == ImageStudioMode.EDIT) "edit" else "generate"
                        )
                        val updatedHistory = (listOf(generated) + internalState.value.recentResults).take(12)
                        internalState.value = internalState.value.copy(
                            isGenerating = false,
                            latestResult = generated,
                            recentResults = updatedHistory,
                            errorMessage = null
                        )
                    },
                    onFailure = { err ->
                        if (err is CancellationException) {
                            internalState.value = internalState.value.copy(isGenerating = false)
                            throw err
                        }
                        analyticsAndCrashLogger?.recordNonFatal("ImageStudio", err)
                        internalState.value = internalState.value.copy(
                            isGenerating = false,
                            errorMessage = err.localizedMessage?.takeIf { it.isNotBlank() }
                                ?: "Unable to generate image right now. Please try again."
                        )
                    }
                )
            } catch (_: CancellationException) {
                internalState.value = internalState.value.copy(isGenerating = false)
            } finally {
                generationJob = null
            }
        }
    }

    override fun onCleared() {
        generationJob?.cancel()
        generationJob = null
        super.onCleared()
    }

    companion object {
        fun factory(
            imageGenerationClient: ImageGenerationClient,
            networkMonitor: NetworkMonitor,
            analyticsAndCrashLogger: AnalyticsAndCrashLogger? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ImageStudioViewModel(
                    imageGenerationClient = imageGenerationClient,
                    networkMonitor = networkMonitor,
                    analyticsAndCrashLogger = analyticsAndCrashLogger
                ) as T
            }
        }
    }
}
