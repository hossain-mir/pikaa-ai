package com.pikaa.ai.data.repository

import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.local.PikaaDao
import com.pikaa.ai.data.local.PromptCollectionEntity
import com.pikaa.ai.data.local.PromptTemplateEntity
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AiToolId
import com.pikaa.ai.domain.model.ChatCategory
import com.pikaa.ai.domain.model.PromptCategory
import com.pikaa.ai.domain.model.PromptCollection
import com.pikaa.ai.domain.model.PromptTemplate
import com.pikaa.ai.domain.model.ResponseStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Phase 27: Prompt Studio repository backed by Room local persistence,
 * reusing [AiProvider] for prompt optimization and [ChatRepository] for direct chat launches.
 */
class PromptStudioRepository(
    private val dao: PikaaDao,
    private val aiProvider: AiProvider,
    private val chatRepository: ChatRepository,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val seedMutex = Mutex()
    @Volatile
    private var seeded = false

    val activeProviderDisplayName: String
        get() = aiProvider.displayName

    fun observeCollections(): Flow<List<PromptCollection>> =
        dao.observePromptCollections().map { list -> list.map { it.toDomain() } }

    fun observeTemplates(): Flow<List<PromptTemplate>> =
        dao.observePromptTemplates().map { list -> list.map { it.toDomain() } }

    suspend fun ensureSeeded() {
        if (seeded) return
        seedMutex.withLock {
            if (seeded) return
            val existingCount = dao.getPromptTemplatesCount()
            if (existingCount == 0) {
                val now = System.currentTimeMillis()
                dao.insertPromptCollectionsIgnore(defaultCollections(now))
                dao.insertPromptTemplatesIgnore(defaultTemplates(now))
            }
            seeded = true
        }
    }

    suspend fun saveCollection(
        id: String? = null,
        name: String,
        description: String,
        accentHex: String = "#56C8FF"
    ): PromptCollection {
        val now = System.currentTimeMillis()
        val cleanName = name.trim().ifBlank { "My Collection" }.take(48)
        val cleanDesc = description.trim().ifBlank { "Reusable custom prompt pack" }.take(140)
        val targetId = id?.takeIf { it.isNotBlank() } ?: "col_${UUID.randomUUID()}"
        val entity = PromptCollectionEntity(
            id = targetId,
            name = cleanName,
            description = cleanDesc,
            accentHex = accentHex,
            isBuiltIn = false,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertPromptCollection(entity)
        return entity.toDomain()
    }

    suspend fun deleteCollection(collectionId: String) {
        dao.clearCollectionFromPromptTemplates(collectionId)
        dao.deletePromptCollectionById(collectionId)
    }

    suspend fun saveTemplate(
        id: String? = null,
        title: String,
        description: String,
        templateText: String,
        category: PromptCategory,
        collectionId: String?,
        recommendedToolId: AiToolId?,
        tags: List<String>,
        isFavorite: Boolean = false
    ): PromptTemplate {
        val now = System.currentTimeMillis()
        val existing = id?.let { dao.getPromptTemplateById(it) }
        val cleanCategory = if (category == PromptCategory.ALL) PromptCategory.CUSTOM else category
        val cleanTags = tags
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .distinct()
            .take(8)
        val entity = PromptTemplateEntity(
            id = existing?.id ?: "prm_${UUID.randomUUID()}",
            title = title.trim().ifBlank { "Untitled Prompt" }.take(72),
            description = description.trim().ifBlank { "Reusable custom prompt template" }.take(180),
            templateText = templateText.trim(),
            category = cleanCategory.name,
            collectionId = collectionId?.takeIf { it.isNotBlank() },
            recommendedToolId = recommendedToolId?.name,
            tags = cleanTags.joinToString(","),
            isFavorite = existing?.isFavorite ?: isFavorite,
            isCustom = existing?.isCustom ?: true,
            usageCount = existing?.usageCount ?: 0,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        dao.upsertPromptTemplate(entity)
        return entity.toDomain()
    }

    suspend fun duplicateTemplate(template: PromptTemplate): PromptTemplate {
        return saveTemplate(
            id = null,
            title = "${template.title} (Copy)",
            description = template.description,
            templateText = template.templateText,
            category = template.category,
            collectionId = template.collectionId,
            recommendedToolId = template.recommendedToolId,
            tags = template.tags,
            isFavorite = false
        )
    }

    suspend fun toggleFavorite(templateId: String, nextFavorite: Boolean) {
        dao.updatePromptTemplateFavorite(
            templateId = templateId,
            isFavorite = nextFavorite,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteTemplate(templateId: String) {
        dao.deletePromptTemplateById(templateId)
    }

    suspend fun markPromptUsed(templateId: String) {
        dao.incrementPromptTemplateUsage(
            templateId = templateId,
            updatedAt = System.currentTimeMillis()
        )
    }

    /**
     * Streams an AI-optimized rewrite of [rawPrompt], preserving existing {{variables}}
     * while adding clear role framing, constraints, and structured output guidance.
     */
    fun streamOptimizePrompt(
        rawPrompt: String,
        goalHint: String = "",
        category: PromptCategory = PromptCategory.CUSTOM
    ): Flow<String> = flow {
        val prefs = preferencesRepository.preferencesFlow.first()
        val systemInstruction = """
            You are a Principal Prompt Engineer. Rewrite and optimize the user's prompt so any modern LLM produces dramatically higher-quality, structured, accurate results.
            STRICT RULES:
            1. Preserve every existing {{variable}} placeholder verbatim (or introduce clean {{snake_case}} placeholders if key inputs are missing).
            2. Add clear Role/Persona framing, explicit Task Instructions, Constraints/Quality Checks, and Desired Output Format.
            3. Keep the optimized prompt concise, crisp, and ready to copy or launch directly.
            4. Output ONLY the optimized prompt text itself — no preamble, no explanation, no surrounding markdown fences.
        """.trimIndent()

        val userPayload = buildString {
            appendLine("Category: ${category.label}")
            if (goalHint.isNotBlank()) {
                appendLine("Goal / Context: ${goalHint.trim()}")
            }
            appendLine()
            appendLine("Draft Prompt to Optimize:")
            append(rawPrompt.trim())
        }

        aiProvider.streamResponse(
            prompt = userPayload,
            history = emptyList(),
            responseStyle = ResponseStyle.TECHNICAL,
            language = prefs.language,
            persona = AiPersona.DEFAULT,
            customInstructions = systemInstruction
        ).collect { chunk ->
            emit(chunk)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Launches a rendered prompt directly into a new Chat conversation via [ChatRepository].
     */
    suspend fun launchPromptIntoChat(
        templateId: String?,
        title: String,
        category: PromptCategory,
        renderedPrompt: String
    ): String {
        if (!templateId.isNullOrBlank()) {
            markPromptUsed(templateId)
        }
        val chatCategory = when (category) {
            PromptCategory.CODING -> ChatCategory.CODING
            PromptCategory.WRITING, PromptCategory.MARKETING -> ChatCategory.WRITING
            PromptCategory.RESEARCH, PromptCategory.STUDY -> ChatCategory.RESEARCH
            PromptCategory.PRODUCTIVITY -> ChatCategory.WORK
            else -> ChatCategory.GENERAL
        }
        val conversation = chatRepository.createConversation(
            initialTitle = title.trim().ifBlank { "Prompt Launch" }.take(48),
            category = chatCategory
        )
        chatRepository.addUserMessage(
            conversationId = conversation.id,
            content = renderedPrompt.trim()
        )
        return conversation.id
    }

    private fun defaultCollections(now: Long): List<PromptCollectionEntity> = listOf(
        PromptCollectionEntity(
            id = "col_dev_pack",
            name = "Developer Powerpack",
            description = "Architecture reviews, debugging, refactoring & unit test generation",
            accentHex = "#6366F1",
            isBuiltIn = true,
            createdAt = now,
            updatedAt = now
        ),
        PromptCollectionEntity(
            id = "col_study_mastery",
            name = "Study & Research Lab",
            description = "Feynman explanations, exam prep drills, and structured deep-dives",
            accentHex = "#22D3EE",
            isBuiltIn = true,
            createdAt = now,
            updatedAt = now - 1_000L
        ),
        PromptCollectionEntity(
            id = "col_exec_work",
            name = "Executive & Productivity",
            description = "Crisp emails, meeting briefs, decision matrices & project specs",
            accentHex = "#34D399",
            isBuiltIn = true,
            createdAt = now,
            updatedAt = now - 2_000L
        ),
        PromptCollectionEntity(
            id = "col_creative_studio",
            name = "Content & Marketing",
            description = "High-converting copy, storytelling hooks, translations & visual prompts",
            accentHex = "#A78BFA",
            isBuiltIn = true,
            createdAt = now,
            updatedAt = now - 3_000L
        )
    )

    private fun defaultTemplates(now: Long): List<PromptTemplateEntity> = listOf(
        PromptTemplateEntity(
            id = "prm_code_review",
            title = "Senior Code Review & Refactor",
            description = "Audits code for bugs, edge cases, complexity & idiomatic improvements",
            templateText = "Act as a Principal {{language}} Engineer. Review the code below for:\n1. Bugs, race conditions, or edge cases\n2. Performance & readability improvements\n3. Security or error-handling gaps\n\nFocus area: {{focus_area}}\n\nCode:\n```\n{{code}}\n```\n\nProvide prioritized findings first, followed by the clean refactored code.",
            category = PromptCategory.CODING.name,
            collectionId = "col_dev_pack",
            recommendedToolId = AiToolId.CODING_ASSISTANT.name,
            tags = "code-review,refactor,quality",
            isFavorite = true,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now
        ),
        PromptTemplateEntity(
            id = "prm_bug_root_cause",
            title = "Root Cause Bug Investigator",
            description = "Diagnoses stack traces or unexpected behavior with step-by-step fix",
            templateText = "Help me debug an issue in {{framework_or_stack}}.\n\nExpected behavior: {{expected_behavior}}\nActual behavior / error:\n{{error_or_symptoms}}\n\nRelevant snippet:\n{{code_snippet}}\n\nExplain the root cause clearly, provide the exact fix, and list 2 ways to prevent regression.",
            category = PromptCategory.CODING.name,
            collectionId = "col_dev_pack",
            recommendedToolId = AiToolId.CODING_ASSISTANT.name,
            tags = "debug,fix,stacktrace",
            isFavorite = false,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 1000L
        ),
        PromptTemplateEntity(
            id = "prm_unit_test_suite",
            title = "Edge-Case Unit Test Suite",
            description = "Generates structured unit tests covering happy paths and boundary conditions",
            templateText = "Write comprehensive unit tests in {{language}} using {{test_framework}} for the component below.\nInclude happy paths, null/empty boundaries, and error-state tests with descriptive test names.\n\nTarget code:\n{{source_code}}",
            category = PromptCategory.CODING.name,
            collectionId = "col_dev_pack",
            recommendedToolId = AiToolId.CODING_ASSISTANT.name,
            tags = "tests,qa,tdd",
            isFavorite = false,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 2000L
        ),
        PromptTemplateEntity(
            id = "prm_feynman_mastery",
            title = "Feynman Concept Breakdown",
            description = "Explains tough concepts simply with analogies and self-test questions",
            templateText = "Teach me {{topic}} for a {{learner_level}} learner.\n\nStructure your explanation as:\n1. One-sentence core intuition\n2. Everyday analogy\n3. Step-by-step mental model\n4. Common misconception to avoid\n5. 3 quick self-check questions with answers.",
            category = PromptCategory.STUDY.name,
            collectionId = "col_study_mastery",
            recommendedToolId = AiToolId.MATH_SOLVER.name,
            tags = "learning,feynman,clarity",
            isFavorite = true,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 3000L
        ),
        PromptTemplateEntity(
            id = "prm_exam_quiz",
            title = "Targeted Exam Drill & Key",
            description = "Builds custom practice questions at any difficulty with explanations",
            templateText = "Create {{question_count}} {{difficulty}} practice questions on {{subject_topic}}.\nInclude a mix of conceptual traps and applied scenarios. Place the full Answer Key with 2-sentence explanations at the bottom.",
            category = PromptCategory.STUDY.name,
            collectionId = "col_study_mastery",
            recommendedToolId = AiToolId.QUIZ_GENERATOR.name,
            tags = "quiz,exam,flashcards",
            isFavorite = false,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 4000L
        ),
        PromptTemplateEntity(
            id = "prm_deep_compare",
            title = "Structured Deep Research Matrix",
            description = "Compares technologies, vendors, or papers across clear criteria",
            templateText = "Conduct a balanced research comparison of {{options_to_compare}} for {{use_case}}.\n\nEvaluate across: {{criteria}}.\n\nDeliver:\n- Markdown comparison table\n- Strengths & hidden trade-offs for each\n- Clear final recommendation based on priorities.",
            category = PromptCategory.RESEARCH.name,
            collectionId = "col_study_mastery",
            recommendedToolId = AiToolId.RESEARCH_ASSISTANT.name,
            tags = "research,matrix,comparison",
            isFavorite = true,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 5000L
        ),
        PromptTemplateEntity(
            id = "prm_pdf_extract",
            title = "Document & Paper Synthesizer",
            description = "Extracts thesis, metrics, obligations & open questions from pasted text",
            templateText = "Analyze the {{document_type}} excerpt below for {{reader_goal}}.\n\nExtract:\n- Executive summary (3 bullets)\n- Key numbers, dates & commitments in a table\n- Risks or unanswered questions\n\nDocument text:\n{{document_text}}",
            category = PromptCategory.RESEARCH.name,
            collectionId = "col_study_mastery",
            recommendedToolId = AiToolId.PDF_ASSISTANT.name,
            tags = "pdf,summary,analysis",
            isFavorite = false,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 6000L
        ),
        PromptTemplateEntity(
            id = "prm_exec_email",
            title = "Crisp Executive Email",
            description = "Crafts a high-clarity email with subject line, context & clear CTA",
            templateText = "Write a {{tone}} email to {{recipient}} regarding {{subject_matter}}.\n\nKey points to cover:\n{{key_points}}\n\nRequested next step / deadline: {{call_to_action}}\n\nKeep it scannable under 160 words with 2 subject line options.",
            category = PromptCategory.PRODUCTIVITY.name,
            collectionId = "col_exec_work",
            recommendedToolId = AiToolId.WRITING_ASSISTANT.name,
            tags = "email,work,communication",
            isFavorite = true,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 7000L
        ),
        PromptTemplateEntity(
            id = "prm_meeting_action",
            title = "Meeting Notes to Action Plan",
            description = "Turns messy notes into decisions, owners, blockers & follow-ups",
            templateText = "Convert these rough notes from {{meeting_name}} into crisp executive minutes:\n- Decisions Made\n- Action Items table (Task | Owner | Due Date)\n- Blockers & Open Questions\n\nRaw notes:\n{{notes}}",
            category = PromptCategory.PRODUCTIVITY.name,
            collectionId = "col_exec_work",
            recommendedToolId = AiToolId.SUMMARIZER.name,
            tags = "meeting,notes,actions",
            isFavorite = false,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 8000L
        ),
        PromptTemplateEntity(
            id = "prm_decision_brief",
            title = "1-Page Decision Memo",
            description = "Frames any strategic choice with options, risks & recommendation",
            templateText = "Draft a 1-page decision memo for {{stakeholder_audience}} on: {{decision_topic}}.\n\nContext & constraints: {{constraints}}\n\nInclude Problem Statement, 3 Options with Pros/Cons, Risk Mitigation, and Recommended Path.",
            category = PromptCategory.PRODUCTIVITY.name,
            collectionId = "col_exec_work",
            recommendedToolId = AiToolId.SUMMARIZER.name,
            tags = "strategy,memo,leadership",
            isFavorite = false,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 9000L
        ),
        PromptTemplateEntity(
            id = "prm_grammar_elevate",
            title = "Clarity & Style Copy Editor",
            description = "Polishes grammar, flow & tone while explaining every key refinement",
            templateText = "Proofread and elevate the text below for {{target_audience}} in a {{desired_tone}} tone.\n\nText:\n{{draft_text}}\n\nOutput:\n1. Polished version ready to send\n2. Concise bullet list of key grammar and clarity improvements.",
            category = PromptCategory.WRITING.name,
            collectionId = "col_creative_studio",
            recommendedToolId = AiToolId.GRAMMAR_CHECKER.name,
            tags = "grammar,editing,polish",
            isFavorite = false,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 10000L
        ),
        PromptTemplateEntity(
            id = "prm_localize_translate",
            title = "Cultural Nuance Translator",
            description = "Translates text naturally with cultural adaptation and key term notes",
            templateText = "Translate the text below into {{target_language}} with a {{tone}} register for {{audience}}.\nPreserve natural idioms rather than literal word-for-word phrasing.\n\nSource text:\n{{text_to_translate}}",
            category = PromptCategory.WRITING.name,
            collectionId = "col_creative_studio",
            recommendedToolId = AiToolId.TRANSLATOR.name,
            tags = "translate,localization,tone",
            isFavorite = false,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 11000L
        ),
        PromptTemplateEntity(
            id = "prm_launch_campaign",
            title = "Product Launch Copy Kit",
            description = "Generates positioning hook, headline variations & social launch posts",
            templateText = "Create a launch copy kit for {{product_name}} aimed at {{target_customer}}.\nCore value proposition: {{value_prop}}\nKey differentiator: {{differentiator}}\n\nDeliver: 3 hero headlines, a 50-word elevator pitch, and 2 social launch posts.",
            category = PromptCategory.MARKETING.name,
            collectionId = "col_creative_studio",
            recommendedToolId = AiToolId.WRITING_ASSISTANT.name,
            tags = "marketing,launch,copywriting",
            isFavorite = false,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 12000L
        ),
        PromptTemplateEntity(
            id = "prm_image_prompt_architect",
            title = "Visual Art Prompt Architect",
            description = "Transforms rough image ideas into detailed camera, lighting & style prompts",
            templateText = "Expand this visual concept into 3 rich AI image generation prompts:\nSubject: {{subject}}\nVisual style: {{art_style}}\nMood & lighting: {{lighting_mood}}\n\nInclude composition, lens/camera details, texture, and color palette for each variation.",
            category = PromptCategory.MARKETING.name,
            collectionId = "col_creative_studio",
            recommendedToolId = AiToolId.IMAGE_AI.name,
            tags = "image,art-direction,visual",
            isFavorite = false,
            isCustom = false,
            usageCount = 0,
            createdAt = now,
            updatedAt = now - 13000L
        )
    )
}

private fun PromptCollectionEntity.toDomain(): PromptCollection = PromptCollection(
    id = id,
    name = name,
    description = description,
    accentHex = accentHex,
    isBuiltIn = isBuiltIn,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun PromptTemplateEntity.toDomain(): PromptTemplate = PromptTemplate(
    id = id,
    title = title,
    description = description,
    templateText = templateText,
    category = PromptCategory.fromStored(category),
    collectionId = collectionId,
    recommendedToolId = recommendedToolId?.let { stored ->
        AiToolId.entries.firstOrNull { it.name.equals(stored, ignoreCase = true) }
    },
    tags = tags.split(',').map { it.trim() }.filter { it.isNotBlank() },
    isFavorite = isFavorite,
    isCustom = isCustom,
    usageCount = usageCount,
    createdAt = createdAt,
    updatedAt = updatedAt
)
