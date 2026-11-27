package com.pikaa.ai.domain.model

/**
 * Aspect ratio presets for Pikaa AI Image Generation & Editing Studio.
 */
enum class ImageAspectRatio(
    val apiValue: String,
    val displayLabel: String,
    val widthPx: Int,
    val heightPx: Int
) {
    SQUARE("1:1", "1:1 Square", 1024, 1024),
    PORTRAIT("3:4", "3:4 Portrait", 768, 1024),
    LANDSCAPE("4:3", "4:3 Landscape", 1024, 768),
    WIDE("16:9", "16:9 Wide", 1280, 720)
}

/**
 * Result returned by [com.pikaa.ai.data.vision.ImageGenerationClient] for text-to-image or image editing.
 */
data class GeneratedImageItem(
    val id: String,
    val imageBase64: String,
    val originalPrompt: String,
    val enhancedPrompt: String?,
    val caption: String,
    val providerLabel: String,
    val aspectRatio: ImageAspectRatio,
    val isEdit: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

enum class ResearchStepStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    FAILED
}

data class ResearchStep(
    val stepNumber: Int,
    val title: String,
    val detail: String,
    val status: ResearchStepStatus
)

/**
 * Live progress state for the 3-step Deep Research multi-agent loop.
 */
data class DeepResearchProgress(
    val query: String,
    val steps: List<ResearchStep>,
    val subQuestions: List<String> = emptyList(),
    val sourcesFoundCount: Int = 0,
    val isComplete: Boolean = false,
    val isExpanded: Boolean = true
)
