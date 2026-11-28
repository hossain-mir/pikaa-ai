package com.pikaa.ai.data.repository

import com.pikaa.ai.data.local.PikaaDao
import com.pikaa.ai.data.local.RecentSearchEntity
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.domain.model.GlobalSearchIndexStats
import com.pikaa.ai.domain.model.GlobalSearchResponse
import com.pikaa.ai.domain.model.GlobalSearchResult
import com.pikaa.ai.domain.model.GlobalSearchScope
import com.pikaa.ai.domain.model.GlobalSearchSortOrder
import com.pikaa.ai.domain.model.MemoryCategory
import com.pikaa.ai.domain.model.MemoryImportance
import com.pikaa.ai.domain.model.ProductivityTab
import com.pikaa.ai.domain.model.RecentSearchItem
import com.pikaa.ai.domain.model.SearchHighlightUtil
import com.pikaa.ai.domain.model.StudyHubTab
import com.pikaa.ai.domain.model.WorkspaceItemType
import com.pikaa.ai.navigation.PikaaRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

class GlobalSearchRepository(
    private val dao: PikaaDao,
    private val secretStore: EncryptedSecretStore
) {

    fun observeRecentSearches(limit: Int = 15): Flow<List<RecentSearchItem>> =
        dao.observeRecentSearches(limit).map { list ->
            list.map { entity ->
                RecentSearchItem(
                    id = entity.id,
                    query = entity.query,
                    scopeHint = GlobalSearchScope.fromName(entity.scopeHint),
                    resultCount = entity.resultCount,
                    lastSearchedAt = entity.lastSearchedAt
                )
            }
        }

    suspend fun loadIndexStats(): GlobalSearchIndexStats = withContext(Dispatchers.IO) {
        coroutineScope {
            val convs = async { dao.countAllConversations() }
            val msgs = async { dao.countAllMessages() }
            val files = async { dao.countAllSavedFiles() }
            val notes = async { dao.countAllNotes() }
            val memories = async { dao.countAllMemoryFacts() }
            val workspace = async { dao.countAllWorkspaceItems() }
            val resConvs = async { dao.countResearchConversations() }
            val resTools = async { dao.countResearchToolHistory() }
            val resWork = async { dao.countResearchWorkspaceItems() }

            GlobalSearchIndexStats(
                conversationCount = convs.await(),
                messageCount = msgs.await(),
                fileCount = files.await(),
                noteCount = notes.await(),
                memoryCount = memories.await(),
                workspaceCount = workspace.await(),
                researchCount = resConvs.await() + resTools.await() + resWork.await()
            )
        }
    }

    suspend fun search(
        query: String,
        selectedScope: GlobalSearchScope?,
        startMillis: Long,
        endMillis: Long,
        sortOrder: GlobalSearchSortOrder
    ): GlobalSearchResponse = withContext(Dispatchers.IO) {
        val startedAtNs = System.nanoTime()
        val trimmed = query.trim()
        val tokens = SearchHighlightUtil.tokenizeQuery(trimmed)
        // Use the longest token for fast SQL pre-filtering, then refine multi-token matches accurately in memory.
        val sqlFilterToken = tokens.maxByOrNull { it.length }.orEmpty()
        val sqlPattern = if (sqlFilterToken.isEmpty()) "%%" else "%$sqlFilterToken%"

        val perScopeBuckets = coroutineScope {
            val conversationsDeferred = async {
                dao.searchConversationsGlobal(sqlPattern, startMillis, endMillis, limit = 60)
                    .mapNotNull { c ->
                        val combined = "${c.title} ${c.previewText} ${c.category}"
                        if (!SearchHighlightUtil.matchesAllTokens(combined, trimmed)) return@mapNotNull null
                        val score = SearchHighlightUtil.computeRelevanceScore(
                            title = c.title,
                            body = c.previewText,
                            query = trimmed,
                            isPinnedOrImportant = c.isPinned || c.isFavorite
                        )
                        GlobalSearchResult(
                            id = "conv_${c.id}",
                            entityId = c.id,
                            scope = GlobalSearchScope.CONVERSATIONS,
                            title = c.title.ifBlank { "Untitled Chat" },
                            snippet = SearchHighlightUtil.extractContextSnippet(
                                text = c.previewText.ifBlank { "${c.messageCount} messages in ${c.category}" },
                                query = trimmed
                            ),
                            fullContent = c.previewText.ifBlank { c.title },
                            subtitleOrMeta = "${c.messageCount} messages · ${c.category}",
                            timestampMillis = c.updatedAt,
                            relevanceScore = score,
                            conversationId = c.id,
                            targetRoute = PikaaRoute.chatRoute(conversationId = c.id),
                            badges = buildList {
                                add(c.category)
                                if (c.isPinned) add("Pinned")
                                if (c.isFavorite) add("Favorite")
                            }
                        )
                    }
            }

            val messagesDeferred = async {
                dao.searchMessagesGlobal(sqlPattern, startMillis, endMillis, limit = 80)
                    .mapNotNull { m ->
                        val combined = "${m.conversationTitle} ${m.content}"
                        if (!SearchHighlightUtil.matchesAllTokens(combined, trimmed)) return@mapNotNull null
                        val score = SearchHighlightUtil.computeRelevanceScore(
                            title = m.conversationTitle,
                            body = m.content,
                            query = trimmed
                        )
                        val senderLabel = if (m.role.equals("USER", ignoreCase = true)) "You" else "Novexa"
                        GlobalSearchResult(
                            id = "msg_${m.id}",
                            entityId = m.id,
                            scope = GlobalSearchScope.MESSAGES,
                            title = m.conversationTitle.ifBlank { "Chat Message" },
                            snippet = SearchHighlightUtil.extractContextSnippet(m.content, trimmed),
                            fullContent = m.content,
                            subtitleOrMeta = "$senderLabel · ${m.conversationCategory}",
                            timestampMillis = m.timestamp,
                            relevanceScore = score,
                            conversationId = m.conversationId,
                            targetRoute = PikaaRoute.chatRoute(conversationId = m.conversationId),
                            badges = listOf(senderLabel)
                        )
                    }
            }

            val filesDeferred = async {
                dao.searchSavedFilesGlobal(sqlPattern, startMillis, endMillis, limit = 50)
                    .mapNotNull { f ->
                        val summaryText = f.summary.orEmpty()
                        val combined = "${f.fileName} $summaryText ${f.extractedText} ${f.mimeType}"
                        if (!SearchHighlightUtil.matchesAllTokens(combined, trimmed)) return@mapNotNull null
                        val bodySource = if (summaryText.isNotBlank() &&
                            (trimmed.isEmpty() || summaryText.contains(sqlFilterToken, ignoreCase = true))
                        ) {
                            summaryText
                        } else {
                            f.extractedText.ifBlank { summaryText }
                        }
                        val score = SearchHighlightUtil.computeRelevanceScore(
                            title = f.fileName,
                            body = bodySource,
                            query = trimmed
                        )
                        val sizeKb = (f.fileSizeBytes / 1024L).coerceAtLeast(1L)
                        GlobalSearchResult(
                            id = "file_${f.id}",
                            entityId = f.id,
                            scope = GlobalSearchScope.FILES,
                            title = f.fileName,
                            snippet = SearchHighlightUtil.extractContextSnippet(
                                text = bodySource.ifBlank { "${f.pageCount} pages · ${sizeKb} KB" },
                                query = trimmed
                            ),
                            fullContent = buildString {
                                if (summaryText.isNotBlank()) {
                                    append("Summary:\n")
                                    append(summaryText)
                                    append("\n\n")
                                }
                                if (f.extractedText.isNotBlank()) {
                                    append("Extracted Content:\n")
                                    append(f.extractedText.take(3000))
                                }
                            }.ifBlank { f.fileName },
                            subtitleOrMeta = "${f.pageCount} pages · ${sizeKb} KB",
                            timestampMillis = f.createdAt,
                            relevanceScore = score,
                            targetRoute = PikaaRoute.studyHubRoute(StudyHubTab.FILES),
                            badges = buildList {
                                add(if (f.mimeType.contains("pdf", ignoreCase = true)) "PDF" else "TXT")
                                if (f.pageCount > 0) add("${f.pageCount}p")
                            }
                        )
                    }
            }

            val notesDeferred = async {
                dao.searchNotesGlobal(sqlPattern, startMillis, endMillis, limit = 60)
                    .mapNotNull { n ->
                        val combined = "${n.title} ${n.body} ${n.category}"
                        if (!SearchHighlightUtil.matchesAllTokens(combined, trimmed)) return@mapNotNull null
                        val score = SearchHighlightUtil.computeRelevanceScore(
                            title = n.title,
                            body = n.body,
                            query = trimmed,
                            isPinnedOrImportant = n.isPinned
                        )
                        GlobalSearchResult(
                            id = "note_${n.id}",
                            entityId = n.id,
                            scope = GlobalSearchScope.NOTES,
                            title = n.title.ifBlank { "Untitled Note" },
                            snippet = SearchHighlightUtil.extractContextSnippet(
                                text = n.body.ifBlank { n.category },
                                query = trimmed
                            ),
                            fullContent = n.body.ifBlank { n.title },
                            subtitleOrMeta = n.category,
                            timestampMillis = n.updatedAt,
                            relevanceScore = score,
                            targetRoute = PikaaRoute.productivityRoute(ProductivityTab.NOTES),
                            badges = buildList {
                                add(n.category)
                                if (n.isPinned) add("Pinned")
                            }
                        )
                    }
            }

            val memoriesDeferred = async {
                dao.getMemoryFactsInDateRange(startMillis, endMillis, limit = 150)
                    .mapNotNull { raw ->
                        val decrypted = secretStore.decryptInlineValue(raw.content).ifBlank { raw.content }
                        val cat = MemoryCategory.fromName(raw.category)
                        val importance = MemoryImportance.fromName(raw.importance)
                        val combined = "$decrypted ${cat.label} ${raw.tags} ${importance.label}"
                        if (!SearchHighlightUtil.matchesAllTokens(combined, trimmed)) return@mapNotNull null
                        val score = SearchHighlightUtil.computeRelevanceScore(
                            title = cat.label,
                            body = "$decrypted ${raw.tags}",
                            query = trimmed,
                            isPinnedOrImportant = importance == MemoryImportance.CRITICAL || importance == MemoryImportance.HIGH
                        )
                        GlobalSearchResult(
                            id = "mem_${raw.id}",
                            entityId = raw.id,
                            scope = GlobalSearchScope.MEMORIES,
                            title = "${cat.label} Memory",
                            snippet = SearchHighlightUtil.extractContextSnippet(decrypted, trimmed),
                            fullContent = decrypted,
                            subtitleOrMeta = buildString {
                                append(importance.label)
                                if (raw.tags.isNotBlank()) append(" · ${raw.tags}")
                            },
                            timestampMillis = if (raw.updatedAt > 0L) raw.updatedAt else raw.createdAt,
                            relevanceScore = score,
                            conversationId = raw.sourceConversationId,
                            targetRoute = PikaaRoute.MEMORY_HUB,
                            badges = buildList {
                                add(importance.label)
                                if (raw.isEncrypted) add("Encrypted")
                            }
                        )
                    }
            }

            val workspaceDeferred = async {
                dao.searchWorkspaceItemsGlobal(sqlPattern, startMillis, endMillis, limit = 60)
                    .mapNotNull { w ->
                        val itemType = WorkspaceItemType.fromStored(w.itemType)
                        val combined = "${w.title} ${w.content} ${w.languageOrTag} ${itemType.displayName} ${w.lastAiPrompt}"
                        if (!SearchHighlightUtil.matchesAllTokens(combined, trimmed)) return@mapNotNull null
                        val score = SearchHighlightUtil.computeRelevanceScore(
                            title = w.title,
                            body = w.content,
                            query = trimmed,
                            isPinnedOrImportant = w.isPinned || w.isFavorite
                        )
                        GlobalSearchResult(
                            id = "ws_${w.id}",
                            entityId = w.id,
                            scope = GlobalSearchScope.WORKSPACE,
                            title = w.title.ifBlank { itemType.defaultTitlePrefix },
                            snippet = SearchHighlightUtil.extractContextSnippet(
                                text = w.content.ifBlank { w.lastAiPrompt },
                                query = trimmed
                            ),
                            fullContent = w.content,
                            subtitleOrMeta = buildString {
                                append(itemType.displayName)
                                append(" · ${w.wordCount} words")
                                if (w.languageOrTag.isNotBlank()) append(" · ${w.languageOrTag}")
                            },
                            timestampMillis = w.updatedAt,
                            relevanceScore = score,
                            targetRoute = PikaaRoute.WORKSPACE,
                            badges = buildList {
                                add(itemType.badgeLabel)
                                if (w.languageOrTag.isNotBlank()) add(w.languageOrTag)
                                if (w.isPinned) add("Pinned")
                            }
                        )
                    }
            }

            val savedResearchDeferred = async {
                val results = mutableListOf<GlobalSearchResult>()
                val seenConvIds = mutableSetOf<String>()

                dao.searchResearchConversationsGlobal(sqlPattern, startMillis, endMillis, limit = 40)
                    .forEach { c ->
                        val combined = "${c.title} ${c.previewText}"
                        if (SearchHighlightUtil.matchesAllTokens(combined, trimmed)) {
                            seenConvIds.add(c.id)
                            results.add(
                                GlobalSearchResult(
                                    id = "res_conv_${c.id}",
                                    entityId = c.id,
                                    scope = GlobalSearchScope.SAVED_RESEARCH,
                                    title = c.title.ifBlank { "Research Thread" },
                                    snippet = SearchHighlightUtil.extractContextSnippet(
                                        text = c.previewText.ifBlank { "Deep research conversation (${c.messageCount} messages)" },
                                        query = trimmed
                                    ),
                                    fullContent = c.previewText.ifBlank { c.title },
                                    subtitleOrMeta = "Research Chat · ${c.messageCount} messages",
                                    timestampMillis = c.updatedAt,
                                    relevanceScore = SearchHighlightUtil.computeRelevanceScore(
                                        title = c.title,
                                        body = c.previewText,
                                        query = trimmed,
                                        isPinnedOrImportant = c.isPinned
                                    ),
                                    conversationId = c.id,
                                    targetRoute = PikaaRoute.chatRoute(conversationId = c.id, deepResearch = false),
                                    badges = listOf("Research Chat")
                                )
                            )
                        }
                    }

                dao.searchResearchToolHistoryGlobal(sqlPattern, startMillis, endMillis, limit = 40)
                    .forEach { h ->
                        if (h.conversationId != null && h.conversationId in seenConvIds) return@forEach
                        val combined = "${h.title} ${h.inputPreview} ${h.outputPreview} ${h.optionUsed}"
                        if (SearchHighlightUtil.matchesAllTokens(combined, trimmed)) {
                            val body = h.outputPreview.ifBlank { h.inputPreview }
                            results.add(
                                GlobalSearchResult(
                                    id = "res_tool_${h.id}",
                                    entityId = h.id,
                                    scope = GlobalSearchScope.SAVED_RESEARCH,
                                    title = h.title.ifBlank { "Research Report" },
                                    snippet = SearchHighlightUtil.extractContextSnippet(body, trimmed),
                                    fullContent = buildString {
                                        if (h.inputPreview.isNotBlank()) {
                                            append("Query: ${h.inputPreview}\n\n")
                                        }
                                        append(h.outputPreview)
                                    }.trim(),
                                    subtitleOrMeta = "Research Assistant · ${h.optionUsed}",
                                    timestampMillis = h.createdAt,
                                    relevanceScore = SearchHighlightUtil.computeRelevanceScore(
                                        title = h.title,
                                        body = body,
                                        query = trimmed
                                    ),
                                    conversationId = h.conversationId,
                                    targetRoute = h.conversationId?.let {
                                        PikaaRoute.chatRoute(conversationId = it, deepResearch = false)
                                    } ?: PikaaRoute.TOOLS_HUB,
                                    badges = listOf("Research Digest")
                                )
                            )
                        }
                    }

                dao.searchResearchWorkspaceItemsGlobal(sqlPattern, startMillis, endMillis, limit = 40)
                    .forEach { w ->
                        val combined = "${w.title} ${w.content} ${w.languageOrTag}"
                        if (SearchHighlightUtil.matchesAllTokens(combined, trimmed)) {
                            results.add(
                                GlobalSearchResult(
                                    id = "res_ws_${w.id}",
                                    entityId = w.id,
                                    scope = GlobalSearchScope.SAVED_RESEARCH,
                                    title = w.title.ifBlank { "Research Summary" },
                                    snippet = SearchHighlightUtil.extractContextSnippet(w.content, trimmed),
                                    fullContent = w.content,
                                    subtitleOrMeta = "Saved Summary · ${w.wordCount} words",
                                    timestampMillis = w.updatedAt,
                                    relevanceScore = SearchHighlightUtil.computeRelevanceScore(
                                        title = w.title,
                                        body = w.content,
                                        query = trimmed,
                                        isPinnedOrImportant = w.isPinned
                                    ),
                                    targetRoute = PikaaRoute.WORKSPACE,
                                    badges = listOf("Saved Research")
                                )
                            )
                        }
                    }

                results
            }

            mapOf(
                GlobalSearchScope.CONVERSATIONS to conversationsDeferred.await(),
                GlobalSearchScope.MESSAGES to messagesDeferred.await(),
                GlobalSearchScope.FILES to filesDeferred.await(),
                GlobalSearchScope.NOTES to notesDeferred.await(),
                GlobalSearchScope.MEMORIES to memoriesDeferred.await(),
                GlobalSearchScope.WORKSPACE to workspaceDeferred.await(),
                GlobalSearchScope.SAVED_RESEARCH to savedResearchDeferred.await()
            )
        }

        val countsByScope = perScopeBuckets.mapValues { it.value.size }
        val filtered = if (selectedScope != null) {
            perScopeBuckets[selectedScope].orEmpty()
        } else {
            perScopeBuckets.values.flatten()
        }

        val sorted = when (sortOrder) {
            GlobalSearchSortOrder.RELEVANCE -> filtered.sortedWith(
                compareByDescending<GlobalSearchResult> { it.relevanceScore }
                    .thenByDescending { it.timestampMillis }
            )
            GlobalSearchSortOrder.NEWEST -> filtered.sortedByDescending { it.timestampMillis }
            GlobalSearchSortOrder.OLDEST -> filtered.sortedBy { it.timestampMillis }
        }

        val elapsedMs = ((System.nanoTime() - startedAtNs) / 1_000_000L).coerceAtLeast(1L)
        GlobalSearchResponse(
            results = sorted,
            countsByScope = countsByScope,
            elapsedMillis = elapsedMs
        )
    }

    suspend fun recordRecentSearch(
        query: String,
        scopeHint: GlobalSearchScope?,
        resultCount: Int
    ) = withContext(Dispatchers.IO) {
        val cleaned = query.trim().take(120)
        if (cleaned.length < 2) return@withContext
        val normalized = cleaned.lowercase(Locale.getDefault())
        dao.deleteRecentSearchByNormalizedQuery(normalized)
        dao.upsertRecentSearch(
            RecentSearchEntity(
                id = UUID.randomUUID().toString(),
                query = cleaned,
                normalizedQuery = normalized,
                scopeHint = scopeHint?.name,
                resultCount = resultCount,
                lastSearchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteRecentSearch(id: String) = withContext(Dispatchers.IO) {
        dao.deleteRecentSearchById(id)
    }

    suspend fun clearRecentSearches() = withContext(Dispatchers.IO) {
        dao.clearRecentSearches()
    }
}
