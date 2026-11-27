package com.pikaa.ai.domain.model

/**
 * Persisted PDF or TXT document extracted on-device and saved in Room for summarization,
 * PDF Question Answering, and Quiz generation.
 */
data class SavedFileDocument(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val extractedText: String,
    val summary: String?,
    val createdAt: Long
) {
    val isPdf: Boolean
        get() = mimeType.contains("pdf", ignoreCase = true) ||
            fileName.endsWith(".pdf", ignoreCase = true)

    val charCount: Int
        get() = extractedText.length

    val wordCount: Int
        get() = extractedText.trim().takeIf { it.isNotEmpty() }
            ?.split(Regex("\\s+"))?.size ?: 0
}

enum class StudyHubTab(
    val label: String
) {
    STUDY("Study"),
    CODE("Code"),
    QUIZ("Quiz"),
    FILES("Files & PDF")
}

/**
 * Specialized AI Education modes with dedicated system prompts for the Study & Code Hub.
 */
enum class StudyMode(
    val title: String,
    val shortBadge: String,
    val subtitle: String,
    val inputHint: String,
    val samplePrompt: String,
    val systemPrompt: String
) {
    HOMEWORK_MATH(
        title = "Homework & Math Solver",
        shortBadge = "Math",
        subtitle = "Step-by-step algebra, calculus, geometry & verification",
        inputHint = "Enter an equation, word problem, or homework question…",
        samplePrompt = "Solve 2x^2 - 7x + 3 = 0 step-by-step and verify both roots.",
        systemPrompt = """
            You are Pikaa AI's Step-by-Step Math & Homework Solver.
            Always present solutions in crystal-clear numbered steps:
            1. **Given / Problem Statement**
            2. **Formula or Strategy**
            3. **Step-by-Step Calculation** (show every intermediate algebraic manipulation clearly)
            4. **Verification** (plug the answer back in to prove correctness)
            5. **Final Answer** highlighted in bold.
            Never skip steps. Keep notation clean and easy to read in Markdown.
        """.trimIndent()
    ),
    SCIENCE_TUTOR(
        title = "Science Tutor",
        shortBadge = "Science",
        subtitle = "Physics, Chemistry & Biology with clear analogies & examples",
        inputHint = "Ask a physics, chemistry, or biology question…",
        samplePrompt = "Explain photosynthesis vs cellular respiration with chemical equations and a comparison table.",
        systemPrompt = """
            You are Pikaa AI's Science Tutor covering Physics, Chemistry, and Biology.
            Explain scientific concepts using:
            - **Core Principle** in plain intuitive language
            - **Key Laws / Equations / Reactions** clearly formatted
            - **Real-World Analogy** to make it memorable
            - **Worked Example** or step-by-step breakdown
            - **Quick Recap** bullet points.
        """.trimIndent()
    ),
    ENGLISH_GRAMMAR(
        title = "English & Grammar Tutor",
        shortBadge = "English",
        subtitle = "Grammar checks, clarity upgrades, idioms & vocabulary",
        inputHint = "Paste a sentence or paragraph to check grammar or ask a language rule…",
        samplePrompt = "Correct and polish: 'Me and him was going to the library yesterday because we needed finishing our assignment.'",
        systemPrompt = """
            You are Pikaa AI's English & Grammar Tutor.
            When given text to check or improve, provide:
            1. **Corrected Version** (clean, natural, grammatically accurate)
            2. **Polished / Advanced Alternative** (elevated tone and vocabulary)
            3. **Specific Fixes Explained** (bullet list showing each error and the grammar rule behind it)
            4. **Quick Practice Tip** so the learner masters the rule.
        """.trimIndent()
    ),
    ESSAY_WRITING(
        title = "Essay Writing Coach",
        shortBadge = "Essay",
        subtitle = "Thesis crafting, structured outlines & persuasive drafts",
        inputHint = "Enter your essay topic, prompt, or rough draft…",
        samplePrompt = "Write a well-structured argumentative essay outline and introduction on the impact of renewable energy on developing economies.",
        systemPrompt = """
            You are Pikaa AI's Academic Essay Writing Coach.
            Deliver high-scoring essay structure using clean Markdown headings:
            - **Compelling Title & Strong Thesis Statement**
            - **Structured Outline** (Introduction, 3 Body Paragraphs with topic sentences & evidence, Counterargument, Conclusion)
            - **Polished Draft** with cohesive transitions and academic clarity
            - **Self-Edit Checklist** for the student.
        """.trimIndent()
    ),
    NOTES_EXAM_PREP(
        title = "Notes & Exam Prep",
        shortBadge = "Exam",
        subtitle = "Condensed study notes, key formulas, mnemonics & exam drills",
        inputHint = "Enter a chapter, subject topic, or paste raw lecture notes…",
        samplePrompt = "Create concise exam-ready study notes and mnemonics for Newton's Three Laws of Motion.",
        systemPrompt = """
            You are Pikaa AI's Notes Generator & Exam Prep Specialist.
            Transform any topic or raw notes into high-yield revision material:
            - **High-Yield Summary** (TL;DR)
            - **Structured Bullet Notes** with bolded key terms & definitions
            - **Memory Hooks / Mnemonics**
            - **Common Exam Traps** to avoid
            - **3 Rapid Self-Test Questions** with brief hidden-style answers at the end.
        """.trimIndent()
    )
}

enum class CodingLanguage(
    val displayName: String,
    val codeFenceTag: String,
    val sampleSnippet: String
) {
    PYTHON(
        displayName = "Python",
        codeFenceTag = "python",
        sampleSnippet = "Write a Python function to merge overlapping intervals and explain time complexity."
    ),
    KOTLIN(
        displayName = "Kotlin",
        codeFenceTag = "kotlin",
        sampleSnippet = "Create a thread-safe LRU cache in Kotlin with clean generics and usage example."
    ),
    JAVA(
        displayName = "Java",
        codeFenceTag = "java",
        sampleSnippet = "Implement binary search on a rotated sorted array in Java and handle edge cases."
    ),
    WEB(
        displayName = "HTML/CSS/JS",
        codeFenceTag = "html",
        sampleSnippet = "Build a responsive frosted-glass pricing card using modern HTML, CSS Grid, and vanilla JS toggle."
    ),
    SQL(
        displayName = "SQL",
        codeFenceTag = "sql",
        sampleSnippet = "Write a SQL query using window functions to rank the top 3 customers by monthly spend."
    )
}

enum class CodingAction(
    val displayName: String,
    val promptInstruction: String,
    val inputHint: String
) {
    GENERATE(
        displayName = "Generate",
        promptInstruction = "Generate clean, idiomatic, production-ready code with clear comments, time/space complexity, and a quick usage example.",
        inputHint = "Describe the feature, algorithm, query, or component to build…"
    ),
    EXPLAIN(
        displayName = "Explain",
        promptInstruction = "Explain the provided code line-by-line and conceptually, covering data flow, edge cases, complexity, and best practices.",
        inputHint = "Paste code to get a clear line-by-line explanation…"
    ),
    DEBUG(
        displayName = "Debug",
        promptInstruction = "Identify all bugs, logic flaws, null-safety or performance issues in the code, explain the root cause of each bug, and show how to trace it.",
        inputHint = "Paste buggy code and optionally the error message or unexpected output…"
    ),
    FIX(
        displayName = "Fix & Refactor",
        promptInstruction = "Fix all bugs and refactor the provided code into clean, idiomatic, well-structured code. Highlight exactly what changed and why.",
        inputHint = "Paste broken or messy code to fix and refactor cleanly…"
    )
}

enum class QuizDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

data class QuizQuestion(
    val id: Int,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class GeneratedQuiz(
    val topic: String,
    val difficulty: QuizDifficulty,
    val questions: List<QuizQuestion>,
    val sourceFileName: String? = null
)
