package com.pikaa.ai.data.search

import android.net.Uri
import android.util.Log
import com.pikaa.ai.domain.model.WebSearchResponse
import com.pikaa.ai.domain.model.WebSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "WebSearchService"

/**
 * Clean Search API interface for Chat Web Search mode.
 * Can be backed by live public search endpoints or swapped with any custom Search API.
 */
interface WebSearchService {
    val providerName: String
    suspend fun search(query: String, maxResults: Int = 5): Result<WebSearchResponse>
}

/**
 * Live zero-key Web Search implementation querying DuckDuckGo Instant Answer API
 * and Wikipedia OpenSearch + Search Snippets REST APIs over HTTPS via OkHttp.
 */
class LiveWebSearchService(
    private val customBackendProvider: com.pikaa.ai.data.ai.CustomBackendProvider? = null,
    private val httpClient: OkHttpClient = com.pikaa.ai.data.network.SharedHttpClient.newClientBuilder(
        connectTimeoutSeconds = 10L,
        readTimeoutSeconds = 12L
    ).build()
) : WebSearchService {

    override val providerName: String = "Live Web Search"

    override suspend fun search(query: String, maxResults: Int): Result<WebSearchResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanQuery = query.trim()
                require(cleanQuery.isNotEmpty()) { "Search query cannot be empty." }

                // 0. Prefer Pikaa FastAPI Backend /search when BACKEND_BASE_URL is configured
                if (customBackendProvider?.isConfigured == true) {
                    val backendRes = customBackendProvider.searchWeb(cleanQuery, maxResults)
                    if (backendRes.isSuccess && backendRes.getOrNull()?.results?.isNotEmpty() == true) {
                        return@runCatching backendRes.getOrThrow()
                    }
                }

                val collected = mutableListOf<WebSearchResult>()
                val seenUrls = hashSetOf<String>()

                fun addUnique(result: WebSearchResult) {
                    val normalizedUrl = result.url.trim()
                    if (!normalizedUrl.startsWith("https://")) return
                    if (seenUrls.add(normalizedUrl)) {
                        collected.add(result)
                    }
                }

                // 1. DuckDuckGo Instant Answer API
                runCatching {
                    fetchDuckDuckGo(cleanQuery).forEach { addUnique(it) }
                }.onFailure { err ->
                    Log.w(TAG, "DuckDuckGo lookup skipped: ${err.localizedMessage}")
                }

                // 2. Wikipedia Search API (rich snippets + canonical HTTPS URLs)
                if (collected.size < maxResults) {
                    runCatching {
                        fetchWikipedia(cleanQuery, maxResults).forEach { addUnique(it) }
                    }.onFailure { err ->
                        Log.w(TAG, "Wikipedia lookup skipped: ${err.localizedMessage}")
                    }
                }

                WebSearchResponse(
                    query = cleanQuery,
                    results = collected.take(maxResults),
                    providerName = providerName
                )
            }
        }

    private fun fetchDuckDuckGo(query: String): List<WebSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Novexa-Android/1.0")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return emptyList()

            val json = JSONObject(body)
            val results = mutableListOf<WebSearchResult>()

            val abstractText = json.optString("AbstractText").trim()
            val abstractUrl = json.optString("AbstractURL").trim()
            val heading = json.optString("Heading").trim()
            if (abstractText.isNotEmpty() && abstractUrl.startsWith("https://")) {
                results.add(
                    WebSearchResult(
                        title = heading.ifBlank { extractDomain(abstractUrl) },
                        snippet = abstractText.take(280),
                        url = abstractUrl,
                        domain = extractDomain(abstractUrl)
                    )
                )
            }

            val related = json.optJSONArray("RelatedTopics") ?: JSONArray()
            for (i in 0 until related.length().coerceAtMost(8)) {
                val item = related.optJSONObject(i) ?: continue
                val text = item.optString("Text").trim()
                val firstUrl = item.optString("FirstURL").trim()
                if (text.isNotEmpty() && firstUrl.startsWith("https://")) {
                    val title = text.substringBefore(" - ").take(64).ifBlank { extractDomain(firstUrl) }
                    results.add(
                        WebSearchResult(
                            title = title,
                            snippet = text.take(240),
                            url = firstUrl,
                            domain = extractDomain(firstUrl)
                        )
                    )
                }
            }
            return results
        }
    }

    private fun fetchWikipedia(query: String, limit: Int): List<WebSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=$limit&format=json&utf8=1"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Novexa-Android/1.0")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return emptyList()

            val root = JSONObject(body)
            val searchArr = root.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
            val results = mutableListOf<WebSearchResult>()
            for (i in 0 until searchArr.length()) {
                val item = searchArr.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                val rawSnippet = item.optString("snippet")
                    .replace(Regex("<[^>]*>"), "")
                    .replace("&quot;", "\"")
                    .replace("&amp;", "&")
                    .replace("&#039;", "'")
                    .trim()
                if (title.isNotEmpty()) {
                    val slug = URLEncoder.encode(title.replace(" ", "_"), "UTF-8")
                    val articleUrl = "https://en.wikipedia.org/wiki/$slug"
                    results.add(
                        WebSearchResult(
                            title = title,
                            snippet = rawSnippet.ifBlank { "Wikipedia reference article on $title." },
                            url = articleUrl,
                            domain = "en.wikipedia.org"
                        )
                    )
                }
            }
            return results
        }
    }

    private fun extractDomain(url: String): String {
        return runCatching {
            Uri.parse(url).host?.removePrefix("www.") ?: url
        }.getOrDefault(url)
    }
}
