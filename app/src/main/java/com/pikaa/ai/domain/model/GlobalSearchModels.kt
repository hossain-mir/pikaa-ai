package com.pikaa.ai.domain.model

import java.util.Calendar
import java.util.Locale

enum class GlobalSearchScope(
    val displayName: String,
    val shortLabel: String,
    val description: String
) {
    CONVERSATIONS(
        displayName = "Conversations",
        shortLabel = "Chats",
        description = "Chat titles, summaries & topics"
    ),
    MESSAGES(
        displayName = "Messages",
        shortLabel = "Messages",
        description = "Full-text user & AI replies"
    ),
    FILES(
        displayName = "Files & PDFs",
        shortLabel = "Files",
        description = "Uploaded documents, extracted text & summaries"
    ),
    NOTES(
        displayName = "Notes",
        shortLabel = "Notes",
        description = "Local productivity notes & pinned ideas"
    ),
    MEMORIES(
        displayName = "Memories",
        shortLabel = "Memories",
        description = "Encrypted long-term AI memory facts"
    ),
    WORKSPACE(
        displayName = "Workspace Docs",
        shortLabel = "Workspace",
        description = "Documents, code snippets, drafts & summaries"
    ),
    SAVED_RESEARCH(
        displayName = "Saved Research",
        shortLabel = "Research",
        description = "Deep research chats, reports & saved digests"
    );

    companion object {
        fun fromName(name: String?): GlobalSearchScope? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

enum class SearchDateRangePreset(val label: String) {
    ANY_TIME("Any Time"),
    TODAY("Today"),
    LAST_7_DAYS("Last 7 Days"),
    LAST_30_DAYS("Last 30 Days"),
    LAST_90_DAYS("Last 90 Days"),
    THIS_YEAR("This Year"),
    CUSTOM("Custom");

    fun resolveBounds(
        customStartMillis: Long? = null,
        customEndMillis: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<Long, Long> {
        val endOfToday = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        return when (this) {
            ANY_TIME -> 0L to Long.MAX_VALUE
            TODAY -> {
                val start = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                start to endOfToday
            }
            LAST_7_DAYS -> (nowMillis - 7L * 24L * 60L * 60L * 1000L) to endOfToday
            LAST_30_DAYS -> (nowMillis - 30L * 24L * 60L * 60L * 1000L) to endOfToday
            LAST_90_DAYS -> (nowMillis - 90L * 24L * 60L * 60L * 1000L) to endOfToday
            THIS_YEAR -> {
                val start = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                start to endOfToday
            }
            CUSTOM -> {
                val s = (customStartMillis ?: 0L).coerceAtLeast(0L)
                val e = (customEndMillis ?: endOfToday).coerceAtLeast(s)
                s to e
            }
        }
    }
}

enum class GlobalSearchSortOrder(val label: String) {
    RELEVANCE("Relevance"),
    NEWEST("Newest"),
    OLDEST("Oldest")
}

data class GlobalSearchResult(
    val id: String,
    val entityId: String,
    val scope: GlobalSearchScope,
    val title: String,
    val snippet: String,
    val fullContent: String,
    val subtitleOrMeta: String,
    val timestampMillis: Long,
    val relevanceScore: Int,
    val conversationId: String? = null,
    val targetRoute: String,
    val badges: List<String> = emptyList()
)

data class RecentSearchItem(
    val id: String,
    val query: String,
    val scopeHint: GlobalSearchScope? = null,
    val resultCount: Int = 0,
    val lastSearchedAt: Long = System.currentTimeMillis()
)

data class GlobalSearchIndexStats(
    val conversationCount: Int = 0,
    val messageCount: Int = 0,
    val fileCount: Int = 0,
    val noteCount: Int = 0,
    val memoryCount: Int = 0,
    val workspaceCount: Int = 0,
    val researchCount: Int = 0
) {
    val totalIndexedItems: Int
        get() = conversationCount + messageCount + fileCount + noteCount + memoryCount + workspaceCount

    fun countFor(scope: GlobalSearchScope): Int = when (scope) {
        GlobalSearchScope.CONVERSATIONS -> conversationCount
        GlobalSearchScope.MESSAGES -> messageCount
        GlobalSearchScope.FILES -> fileCount
        GlobalSearchScope.NOTES -> noteCount
        GlobalSearchScope.MEMORIES -> memoryCount
        GlobalSearchScope.WORKSPACE -> workspaceCount
        GlobalSearchScope.SAVED_RESEARCH -> researchCount
    }
}

data class GlobalSearchResponse(
    val results: List<GlobalSearchResult> = emptyList(),
    val countsByScope: Map<GlobalSearchScope, Int> = emptyMap(),
    val elapsedMillis: Long = 0L
)

object SearchHighlightUtil {

    fun tokenizeQuery(query: String): List<String> {
        return query.trim()
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .take(8)
    }

    fun matchesAllTokens(haystack: String, query: String): Boolean {
        val tokens = tokenizeQuery(query)
        if (tokens.isEmpty()) return true
        val lower = haystack.lowercase(Locale.getDefault())
        return tokens.all { lower.contains(it.lowercase(Locale.getDefault())) }
    }

    fun extractContextSnippet(
        text: String,
        query: String,
        maxLength: Int = 180
    ): String {
        val cleaned = text.replace(Regex("\\s+"), " ").trim()
        if (cleaned.isEmpty()) return ""
        if (cleaned.length <= maxLength) return cleaned

        val tokens = tokenizeQuery(query)
        if (tokens.isEmpty()) {
            return cleaned.take(maxLength).trimEnd() + "…"
        }

        val lower = cleaned.lowercase(Locale.getDefault())
        val phrase = query.trim().lowercase(Locale.getDefault())
        var bestIdx = lower.indexOf(phrase)
        if (bestIdx < 0) {
            bestIdx = tokens
                .map { lower.indexOf(it.lowercase(Locale.getDefault())) }
                .filter { it >= 0 }
                .minOrNull() ?: 0
        }

        val leadContext = (maxLength * 0.30f).toInt()
        val start = (bestIdx - leadContext).coerceAtLeast(0)
        val end = (start + maxLength).coerceAtMost(cleaned.length)
        val adjustedStart = if (end - start < maxLength) {
            (end - maxLength).coerceAtLeast(0)
        } else {
            start
        }

        val prefix = if (adjustedStart > 0) "…" else ""
        val suffix = if (end < cleaned.length) "…" else ""
        return prefix + cleaned.substring(adjustedStart, end).trim() + suffix
    }

    fun computeRelevanceScore(
        title: String,
        body: String,
        query: String,
        isPinnedOrImportant: Boolean = false
    ): Int {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return if (isPinnedOrImportant) 20 else 10
        }
        val lowerQuery = trimmed.lowercase(Locale.getDefault())
        val lowerTitle = title.lowercase(Locale.getDefault())
        val lowerBody = body.lowercase(Locale.getDefault())
        val tokens = tokenizeQuery(trimmed).map { it.lowercase(Locale.getDefault()) }

        var score = 0
        if (lowerTitle == lowerQuery) score += 120
        else if (lowerTitle.startsWith(lowerQuery)) score += 90
        else if (lowerTitle.contains(lowerQuery)) score += 70

        if (lowerBody.contains(lowerQuery)) score += 45

        var titleTokenHits = 0
        var bodyTokenHits = 0
        tokens.forEach { token ->
            if (lowerTitle.contains(token)) {
                titleTokenHits++
                score += 22
            }
            if (lowerBody.contains(token)) {
                bodyTokenHits++
                score += 12
            }
        }
        if (tokens.isNotEmpty() && titleTokenHits == tokens.size) score += 25
        if (tokens.isNotEmpty() && bodyTokenHits == tokens.size) score += 15
        if (isPinnedOrImportant) score += 8
        return score
    }
}
