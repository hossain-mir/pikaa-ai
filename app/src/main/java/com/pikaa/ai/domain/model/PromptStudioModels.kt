package com.pikaa.ai.domain.model

/**
 * Phase 27: Prompt Studio domain models.
 * Supports reusable prompt collections, categorized templates, dynamic {{variable}} extraction
 * and live preview rendering, favorites, AI prompt optimization, custom creation,
 * and direct launch into Chat or any AI Tool.
 */
enum class PromptCategory(val label: String) {
    ALL("All"),
    WRITING("Writing"),
    CODING("Coding"),
    RESEARCH("Research"),
    PRODUCTIVITY("Productivity"),
    STUDY("Study"),
    MARKETING("Marketing"),
    CUSTOM("Custom");

    companion object {
        val editableEntries: List<PromptCategory>
            get() = entries.filter { it != ALL }

        fun fromStored(value: String?): PromptCategory =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CUSTOM
    }
}

data class PromptVariableSpec(
    val key: String,
    val label: String,
    val placeholder: String
)

data class PromptCollection(
    val id: String,
    val name: String,
    val description: String,
    val accentHex: String,
    val isBuiltIn: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class PromptTemplate(
    val id: String,
    val title: String,
    val description: String,
    val templateText: String,
    val category: PromptCategory,
    val collectionId: String?,
    val recommendedToolId: AiToolId? = null,
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false,
    val usageCount: Int = 0,
    val createdAt: Long,
    val updatedAt: Long
) {
    val variables: List<PromptVariableSpec>
        get() = PromptVariableParser.extractVariables(templateText)
}

object PromptVariableParser {
    private val variableRegex = Regex("\\{\\{\\s*([a-zA-Z0-9_\\- ]+?)\\s*\\}\\}")

    fun extractVariables(templateText: String): List<PromptVariableSpec> {
        if (templateText.isBlank()) return emptyList()
        val seen = linkedSetOf<String>()
        val result = mutableListOf<PromptVariableSpec>()
        variableRegex.findAll(templateText).forEach { match ->
            val rawKey = match.groupValues[1].trim()
            val normalizedKey = rawKey.lowercase().replace(Regex("\\s+"), "_")
            if (normalizedKey.isNotBlank() && seen.add(normalizedKey)) {
                val humanLabel = rawKey
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .trim()
                    .split(Regex("\\s+"))
                    .joinToString(" ") { part ->
                        part.replaceFirstChar { ch ->
                            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                        }
                    }
                result.add(
                    PromptVariableSpec(
                        key = normalizedKey,
                        label = humanLabel,
                        placeholder = "Enter $humanLabel…"
                    )
                )
            }
        }
        return result
    }

    fun render(
        templateText: String,
        values: Map<String, String>,
        keepBlankPlaceholders: Boolean = true
    ): String {
        if (templateText.isBlank()) return ""
        return variableRegex.replace(templateText) { match ->
            val rawKey = match.groupValues[1].trim()
            val normalizedKey = rawKey.lowercase().replace(Regex("\\s+"), "_")
            val value = values[normalizedKey]?.trim().orEmpty()
            when {
                value.isNotEmpty() -> value
                keepBlankPlaceholders -> "{{$normalizedKey}}"
                else -> ""
            }
        }.trim()
    }
}
