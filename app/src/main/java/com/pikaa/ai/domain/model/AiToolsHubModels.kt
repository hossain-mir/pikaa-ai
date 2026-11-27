package com.pikaa.ai.domain.model

/**
 * Phase 25: Unified AI Tools Hub domain models.
 * Covers all 10 core tools with tool-specific prompt presets, option chips,
 * reuse targets (so existing Pikaa AI modules are never duplicated), and persisted history.
 */
enum class AiToolId(val displayName: String) {
    TRANSLATOR("Translator"),
    SUMMARIZER("Summarizer"),
    WRITING_ASSISTANT("Writing Assistant"),
    MATH_SOLVER("Math Solver"),
    GRAMMAR_CHECKER("Grammar Checker"),
    PDF_ASSISTANT("PDF Assistant"),
    IMAGE_AI("Image AI"),
    CODING_ASSISTANT("Coding Assistant"),
    QUIZ_GENERATOR("Quiz Generator"),
    RESEARCH_ASSISTANT("Research Assistant");

    companion object {
        fun fromStored(value: String?): AiToolId =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: TRANSLATOR
    }
}

enum class AiToolCategory(val label: String) {
    ALL("All Tools"),
    WRITING_LANG("Language & Writing"),
    STUDY_RESEARCH("Study & Research"),
    CODE_CREATE("Code & Create"),
    DOCS_MEDIA("Docs & Media")
}

sealed class AiToolReuseTarget {
    data object None : AiToolReuseTarget()
    data class StudyHub(val tab: StudyHubTab, val buttonLabel: String) : AiToolReuseTarget()
    data class Productivity(val tab: ProductivityTab, val buttonLabel: String) : AiToolReuseTarget()
    data class Workspace(val buttonLabel: String) : AiToolReuseTarget()
    data class ImageStudio(val buttonLabel: String) : AiToolReuseTarget()
    data class DeepResearchChat(val buttonLabel: String) : AiToolReuseTarget()
}

data class ToolPromptPreset(
    val id: String,
    val title: String,
    val badge: String,
    val promptTemplate: String
)

data class AiToolSpec(
    val id: AiToolId,
    val title: String,
    val shortSubtitle: String,
    val category: AiToolCategory,
    val badgeText: String,
    val accentHex: String,
    val inputHint: String,
    val optionGroupLabel: String,
    val options: List<String>,
    val defaultOption: String,
    val systemInstruction: String,
    val preferredChatCategory: ChatCategory,
    val preferredWorkspaceType: WorkspaceItemType,
    val preferredPersona: AiPersona,
    val useDeepResearchInChat: Boolean = false,
    val primaryReuseTarget: AiToolReuseTarget = AiToolReuseTarget.None,
    val secondaryReuseTarget: AiToolReuseTarget = AiToolReuseTarget.None,
    val presets: List<ToolPromptPreset>
)

data class ToolHistoryEntry(
    val id: String,
    val toolId: AiToolId,
    val title: String,
    val optionUsed: String,
    val inputPreview: String,
    val outputPreview: String,
    val conversationId: String? = null,
    val actionType: String = "INLINE_RUN",
    val createdAt: Long
)

object AiToolCatalog {
    val allTools: List<AiToolSpec> = listOf(
        AiToolSpec(
            id = AiToolId.TRANSLATOR,
            title = "Translator",
            shortSubtitle = "Natural multilingual translation with tone & nuance",
            category = AiToolCategory.WRITING_LANG,
            badgeText = "Instant AI",
            accentHex = "#56C8FF",
            inputHint = "Paste text or a phrase to translate…",
            optionGroupLabel = "Target Language",
            options = listOf("English", "Spanish", "French", "Hindi", "Bengali", "Japanese", "German", "Arabic"),
            defaultOption = "English",
            systemInstruction = "You are an expert human-grade translator. Preserve tone, idioms, and formatting. Provide the clean translation first, followed by a brief pronunciation or nuance note only if genuinely helpful.",
            preferredChatCategory = ChatCategory.GENERAL,
            preferredWorkspaceType = WorkspaceItemType.DOCUMENT,
            preferredPersona = AiPersona.DEFAULT,
            presets = listOf(
                ToolPromptPreset(
                    id = "tr_natural",
                    title = "Natural Fluency",
                    badge = "Idiomatic",
                    promptTemplate = "Translate naturally while keeping the original tone and intent:\n\n"
                ),
                ToolPromptPreset(
                    id = "tr_business",
                    title = "Formal Business",
                    badge = "Pro",
                    promptTemplate = "Translate into polite, executive-ready business language:\n\n"
                ),
                ToolPromptPreset(
                    id = "tr_breakdown",
                    title = "Word-by-Word Breakdown",
                    badge = "Learn",
                    promptTemplate = "Translate and include a concise vocabulary & grammar breakdown table:\n\n"
                )
            )
        ),
        AiToolSpec(
            id = AiToolId.SUMMARIZER,
            title = "Summarizer",
            shortSubtitle = "Condense long text into TL;DR, bullets & action items",
            category = AiToolCategory.WRITING_LANG,
            badgeText = "Instant AI",
            accentHex = "#7C83FF",
            inputHint = "Paste an article, meeting notes, or transcript…",
            optionGroupLabel = "Summary Style",
            options = listOf("Executive TL;DR", "Bullet Points", "Action Items", "1-Paragraph", "Study Outline"),
            defaultOption = "Executive TL;DR",
            systemInstruction = "You are a crisp executive summarizer. Distill key ideas accurately without hallucinating facts. Use clean Markdown headings and bullet points.",
            preferredChatCategory = ChatCategory.RESEARCH,
            preferredWorkspaceType = WorkspaceItemType.SUMMARY,
            preferredPersona = AiPersona.DEFAULT,
            secondaryReuseTarget = AiToolReuseTarget.Workspace("Open AI Workspace"),
            presets = listOf(
                ToolPromptPreset(
                    id = "sum_exec",
                    title = "Executive Brief",
                    badge = "TL;DR",
                    promptTemplate = "Create a crisp TL;DR, 5 key takeaways, and next steps from:\n\n"
                ),
                ToolPromptPreset(
                    id = "sum_meeting",
                    title = "Meeting Decisions",
                    badge = "Work",
                    promptTemplate = "Extract decisions made, open questions, and owner action items from these notes:\n\n"
                ),
                ToolPromptPreset(
                    id = "sum_eli5",
                    title = "Simple Takeaways",
                    badge = "Clear",
                    promptTemplate = "Summarize this in plain, jargon-free language anyone can grasp in 30 seconds:\n\n"
                )
            )
        ),
        AiToolSpec(
            id = AiToolId.WRITING_ASSISTANT,
            title = "Writing Assistant",
            shortSubtitle = "Draft emails, essays, posts & workspace docs",
            category = AiToolCategory.WRITING_LANG,
            badgeText = "Templates + Studio",
            accentHex = "#A78BFA",
            inputHint = "Describe what you want to write or paste a rough draft…",
            optionGroupLabel = "Writing Tone",
            options = listOf("Professional", "Persuasive", "Friendly", "Academic", "Creative"),
            defaultOption = "Professional",
            systemInstruction = "You are an accomplished editor and co-writer. Craft clear, engaging, publication-ready prose tailored to the requested tone and audience.",
            preferredChatCategory = ChatCategory.WRITING,
            preferredWorkspaceType = WorkspaceItemType.DRAFT,
            preferredPersona = AiPersona.CREATIVE_WRITER,
            primaryReuseTarget = AiToolReuseTarget.Productivity(
                tab = ProductivityTab.TEMPLATES,
                buttonLabel = "Open Writing Templates"
            ),
            secondaryReuseTarget = AiToolReuseTarget.Workspace("Open AI Workspace"),
            presets = listOf(
                ToolPromptPreset(
                    id = "wr_email",
                    title = "Polished Email",
                    badge = "Email",
                    promptTemplate = "Write a clear, concise email with a strong subject line about:\n\n"
                ),
                ToolPromptPreset(
                    id = "wr_rewrite",
                    title = "Elevate Draft",
                    badge = "Polish",
                    promptTemplate = "Rewrite this draft to improve clarity, flow, and impact while preserving my voice:\n\n"
                ),
                ToolPromptPreset(
                    id = "wr_outline",
                    title = "Article Outline",
                    badge = "Blog",
                    promptTemplate = "Create a structured outline with a compelling hook and subheadings for:\n\n"
                )
            )
        ),
        AiToolSpec(
            id = AiToolId.MATH_SOLVER,
            title = "Math Solver",
            shortSubtitle = "Step-by-step algebra, calculus, stats & verification",
            category = AiToolCategory.STUDY_RESEARCH,
            badgeText = "Study Hub",
            accentHex = "#38BDF8",
            inputHint = "Enter an equation, word problem, or proof…",
            optionGroupLabel = "Solution Mode",
            options = listOf("Step-by-Step", "Verify My Work", "Formula Breakdown", "Intuitive Guide"),
            defaultOption = "Step-by-Step",
            systemInstruction = "You are a patient, rigorous mathematics tutor. Show every algebraic or calculus step clearly, double-check arithmetic, and highlight the final answer clearly.",
            preferredChatCategory = ChatCategory.RESEARCH,
            preferredWorkspaceType = WorkspaceItemType.NOTE,
            preferredPersona = AiPersona.STUDY_TUTOR,
            primaryReuseTarget = AiToolReuseTarget.StudyHub(
                tab = StudyHubTab.STUDY,
                buttonLabel = "Open Math & Study Hub"
            ),
            presets = listOf(
                ToolPromptPreset(
                    id = "math_steps",
                    title = "Solve Step-by-Step",
                    badge = "Algebra",
                    promptTemplate = "Solve this problem step by step and explain each rule used:\n\n"
                ),
                ToolPromptPreset(
                    id = "math_check",
                    title = "Check My Solution",
                    badge = "Verify",
                    promptTemplate = "Check my math solution below, point out any mistake, and show the corrected steps:\n\n"
                ),
                ToolPromptPreset(
                    id = "math_word",
                    title = "Word Problem Model",
                    badge = "Applied",
                    promptTemplate = "Define variables, set up the equations, and solve this word problem:\n\n"
                )
            )
        ),
        AiToolSpec(
            id = AiToolId.GRAMMAR_CHECKER,
            title = "Grammar Checker",
            shortSubtitle = "Fix grammar, punctuation, clarity & phrasing",
            category = AiToolCategory.WRITING_LANG,
            badgeText = "Instant AI",
            accentHex = "#34D399",
            inputHint = "Paste text to proofread and polish…",
            optionGroupLabel = "Edit Depth",
            options = listOf("Fix Grammar Only", "Clarity & Flow", "Academic Polish", "Concise Rewrite"),
            defaultOption = "Clarity & Flow",
            systemInstruction = "You are a meticulous copy editor. Output the corrected text first, then provide a concise bullet list of the key grammar, punctuation, or clarity fixes made.",
            preferredChatCategory = ChatCategory.WRITING,
            preferredWorkspaceType = WorkspaceItemType.DRAFT,
            preferredPersona = AiPersona.DEFAULT,
            presets = listOf(
                ToolPromptPreset(
                    id = "gr_proof",
                    title = "Proofread & Fix",
                    badge = "Clean",
                    promptTemplate = "Fix all grammar, spelling, and punctuation errors, then list what changed:\n\n"
                ),
                ToolPromptPreset(
                    id = "gr_concise",
                    title = "Cut Wordiness",
                    badge = "Tight",
                    promptTemplate = "Tighten this text by removing filler words while keeping every key detail:\n\n"
                ),
                ToolPromptPreset(
                    id = "gr_academic",
                    title = "Academic Tone",
                    badge = "Formal",
                    promptTemplate = "Proofread and refine this passage for formal academic writing:\n\n"
                )
            )
        ),
        AiToolSpec(
            id = AiToolId.PDF_ASSISTANT,
            title = "PDF Assistant",
            shortSubtitle = "Upload PDFs/TXT, extract text, summarize & Q&A",
            category = AiToolCategory.DOCS_MEDIA,
            badgeText = "PDF Workspace",
            accentHex = "#F59E0B",
            inputHint = "Paste a PDF excerpt to analyze, or tap Open PDF Workspace…",
            optionGroupLabel = "Analysis Mode",
            options = listOf("Key Insights", "Q&A Prep", "Extract Data Table", "Critique & Notes"),
            defaultOption = "Key Insights",
            systemInstruction = "You are a document analyst specializing in PDFs, reports, and papers. Extract structured insights, highlight key figures/dates, and answer accurately from the provided text.",
            preferredChatCategory = ChatCategory.RESEARCH,
            preferredWorkspaceType = WorkspaceItemType.SUMMARY,
            preferredPersona = AiPersona.DEFAULT,
            primaryReuseTarget = AiToolReuseTarget.StudyHub(
                tab = StudyHubTab.FILES,
                buttonLabel = "Open PDF & File Workspace"
            ),
            presets = listOf(
                ToolPromptPreset(
                    id = "pdf_brief",
                    title = "Document Brief",
                    badge = "Summary",
                    promptTemplate = "Analyze this document excerpt and extract the main thesis, key points, and conclusions:\n\n"
                ),
                ToolPromptPreset(
                    id = "pdf_table",
                    title = "Extract Key Facts Table",
                    badge = "Table",
                    promptTemplate = "Extract all dates, numbers, names, and key obligations into a clean Markdown table:\n\n"
                ),
                ToolPromptPreset(
                    id = "pdf_qa",
                    title = "Study Q&A Sheet",
                    badge = "Q&A",
                    promptTemplate = "Turn this document excerpt into 6 focused Q&A pairs for quick review:\n\n"
                )
            )
        ),
        AiToolSpec(
            id = AiToolId.IMAGE_AI,
            title = "Image AI",
            shortSubtitle = "Generate images, edit photos & craft pro prompts",
            category = AiToolCategory.DOCS_MEDIA,
            badgeText = "Image Studio",
            accentHex = "#EC4899",
            inputHint = "Describe an image idea to enhance, or open Image Studio…",
            optionGroupLabel = "Visual Style",
            options = listOf("Cinematic", "Minimal 3D", "Editorial Photo", "Anime / Art", "UI Concept"),
            defaultOption = "Cinematic",
            systemInstruction = "You are an expert AI art director and prompt engineer. Transform the user's idea into 3 vivid, camera-and-lighting-aware image generation prompts ready for Image Studio.",
            preferredChatCategory = ChatCategory.CREATIVE,
            preferredWorkspaceType = WorkspaceItemType.DRAFT,
            preferredPersona = AiPersona.CREATIVE_WRITER,
            primaryReuseTarget = AiToolReuseTarget.ImageStudio("Open AI Image Studio"),
            presets = listOf(
                ToolPromptPreset(
                    id = "img_enhance",
                    title = "Enhance Prompt",
                    badge = "Prompt Pro",
                    promptTemplate = "Expand this concept into 3 rich, detailed image generation prompts with lighting, composition, and lens details:\n\n"
                ),
                ToolPromptPreset(
                    id = "img_edit",
                    title = "Photo Edit Recipe",
                    badge = "Edit",
                    promptTemplate = "Write a precise image-editing instruction to restyle or transform a photo for:\n\n"
                ),
                ToolPromptPreset(
                    id = "img_brand",
                    title = "Product Visual Concept",
                    badge = "Brand",
                    promptTemplate = "Design a studio-lit product hero shot prompt for:\n\n"
                )
            )
        ),
        AiToolSpec(
            id = AiToolId.CODING_ASSISTANT,
            title = "Coding Assistant",
            shortSubtitle = "Write, debug, refactor & explain code cleanly",
            category = AiToolCategory.CODE_CREATE,
            badgeText = "Code Studio",
            accentHex = "#6366F1",
            inputHint = "Paste code or describe the function/bug to solve…",
            optionGroupLabel = "Language",
            options = listOf("Kotlin", "Python", "TypeScript", "Java", "SQL", "C++"),
            defaultOption = "Kotlin",
            systemInstruction = "You are a principal software engineer. Provide clean, idiomatic, production-ready code with clear edge-case handling and concise explanations.",
            preferredChatCategory = ChatCategory.CODING,
            preferredWorkspaceType = WorkspaceItemType.CODE,
            preferredPersona = AiPersona.SOFTWARE_ARCHITECT,
            primaryReuseTarget = AiToolReuseTarget.StudyHub(
                tab = StudyHubTab.CODE,
                buttonLabel = "Open Code Studio"
            ),
            secondaryReuseTarget = AiToolReuseTarget.Workspace("Open AI Workspace"),
            presets = listOf(
                ToolPromptPreset(
                    id = "code_debug",
                    title = "Find & Fix Bug",
                    badge = "Debug",
                    promptTemplate = "Identify the root cause of bugs or edge cases in this code and provide the fixed version:\n\n"
                ),
                ToolPromptPreset(
                    id = "code_refactor",
                    title = "Clean Refactor",
                    badge = "Clean",
                    promptTemplate = "Refactor this code for readability, modularity, and performance:\n\n"
                ),
                ToolPromptPreset(
                    id = "code_tests",
                    title = "Generate Unit Tests",
                    badge = "Tests",
                    promptTemplate = "Write comprehensive unit tests covering normal and edge cases for:\n\n"
                )
            )
        ),
        AiToolSpec(
            id = AiToolId.QUIZ_GENERATOR,
            title = "Quiz Generator",
            shortSubtitle = "Interactive MCQs, flashcards & exam drills",
            category = AiToolCategory.STUDY_RESEARCH,
            badgeText = "Quiz Studio",
            accentHex = "#22D3EE",
            inputHint = "Enter a topic, chapter, or paste study notes…",
            optionGroupLabel = "Difficulty",
            options = listOf("Beginner", "Intermediate", "Advanced", "Exam Prep"),
            defaultOption = "Intermediate",
            systemInstruction = "You are an expert educator. Create crisp, unambiguous multiple-choice or active-recall quiz questions with an answer key and 1-sentence explanations at the end.",
            preferredChatCategory = ChatCategory.RESEARCH,
            preferredWorkspaceType = WorkspaceItemType.NOTE,
            preferredPersona = AiPersona.STUDY_TUTOR,
            primaryReuseTarget = AiToolReuseTarget.StudyHub(
                tab = StudyHubTab.QUIZ,
                buttonLabel = "Open Interactive MCQ Quiz"
            ),
            presets = listOf(
                ToolPromptPreset(
                    id = "quiz_mcq",
                    title = "5-Question MCQ Drill",
                    badge = "MCQ",
                    promptTemplate = "Create 5 multiple-choice questions (4 options each) with an answer key and explanations on:\n\n"
                ),
                ToolPromptPreset(
                    id = "quiz_flash",
                    title = "Flashcards Table",
                    badge = "Cards",
                    promptTemplate = "Create a 10-card Question/Answer study flashcards table for:\n\n"
                ),
                ToolPromptPreset(
                    id = "quiz_tricky",
                    title = "Tricky Concept Check",
                    badge = "Hard",
                    promptTemplate = "Write 5 tricky conceptual exam questions that test common misconceptions about:\n\n"
                )
            )
        ),
        AiToolSpec(
            id = AiToolId.RESEARCH_ASSISTANT,
            title = "Research Assistant",
            shortSubtitle = "Deep multi-step web research, tables & citations",
            category = AiToolCategory.STUDY_RESEARCH,
            badgeText = "Deep Research",
            accentHex = "#818CF8",
            inputHint = "Ask a research question to investigate thoroughly…",
            optionGroupLabel = "Report Format",
            options = listOf("Deep Research Report", "Comparison Matrix", "Fact-Check Brief", "Trend Analysis"),
            defaultOption = "Deep Research Report",
            systemInstruction = "You are a senior research analyst. Structure findings with an executive summary, evidence-backed breakdown, a Markdown comparison table when helpful, and clearly separated key takeaways.",
            preferredChatCategory = ChatCategory.RESEARCH,
            preferredWorkspaceType = WorkspaceItemType.SUMMARY,
            preferredPersona = AiPersona.DEFAULT,
            useDeepResearchInChat = true,
            primaryReuseTarget = AiToolReuseTarget.DeepResearchChat("Launch Deep Research Mode"),
            presets = listOf(
                ToolPromptPreset(
                    id = "res_deep",
                    title = "Full Investigation",
                    badge = "Deep",
                    promptTemplate = "Conduct a thorough, structured research report with pros, cons, data points, and conclusions on:\n\n"
                ),
                ToolPromptPreset(
                    id = "res_compare",
                    title = "Compare A vs B",
                    badge = "Matrix",
                    promptTemplate = "Compare the top options side by side in a Markdown table covering features, trade-offs, and best use cases for:\n\n"
                ),
                ToolPromptPreset(
                    id = "res_trends",
                    title = "State of the Field",
                    badge = "Trends",
                    promptTemplate = "Summarize the current landscape, major breakthroughs, and open challenges in:\n\n"
                )
            )
        )
    )

    fun byId(id: AiToolId): AiToolSpec = allTools.first { it.id == id }
}
