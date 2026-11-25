package com.example.data.local

data class AiProviderConfig(
    val id: String,
    val name: String,
    val apiKey: String,
    val isEnabled: Boolean = true,
    val baseUrl: String = "",
    val description: String = ""
)

data class AiModelConfig(
    val id: String,
    val providerId: String,
    val modelId: String,
    val displayName: String,
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val supportsVision: Boolean = false
)
