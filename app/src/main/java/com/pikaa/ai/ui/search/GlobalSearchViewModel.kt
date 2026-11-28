package com.pikaa.ai.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.repository.GlobalSearchRepository
import com.pikaa.ai.domain.model.GlobalSearchIndexStats
import com.pikaa.ai.domain.model.GlobalSearchResult
import com.pikaa.ai.domain.model.GlobalSearchScope
import com.pikaa.ai.domain.model.GlobalSearchSortOrder
import com.pikaa.ai.domain.model.RecentSearchItem
import com.pikaa.ai.domain.model.SearchDateRangePreset
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GlobalSearchUiState(
    val query: String = "",
    val selectedScope: GlobalSearchScope? = null,
    val dateRangePreset: SearchDateRangePreset = SearchDateRangePreset.ANY_TIME,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val sortOrder: GlobalSearchSortOrder = GlobalSearchSortOrder.RELEVANCE,
    val isSearching: Boolean = false,
    val hasExecutedSearch: Boolean = false,
    val results: List<GlobalSearchResult> = emptyList(),
    val countsByScope: Map<GlobalSearchScope, Int> = emptyMap(),
    val elapsedMillis: Long = 0L,
    val recentSearches: List<RecentSearchItem> = emptyList(),
    val indexStats: GlobalSearchIndexStats = GlobalSearchIndexStats(),
    val previewResult: GlobalSearchResult? = null
) {
    val hasActiveFilter: Boolean
        get() = selectedScope != null || dateRangePreset != SearchDateRangePreset.ANY_TIME

    val isShowingResults: Boolean
        get() = query.isNotBlank() || hasActiveFilter

    val totalMatchesAcrossScopes: Int
        get() = countsByScope.values.sum()
}

private data class SearchQueryState(
    val query: String = "",
    val selectedScope: GlobalSearchScope? = null,
    val dateRangePreset: SearchDateRangePreset = SearchDateRangePreset.ANY_TIME,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val sortOrder: GlobalSearchSortOrder = GlobalSearchSortOrder.RELEVANCE,
    val isSearching: Boolean = false,
    val hasExecutedSearch: Boolean = false,
    val results: List<GlobalSearchResult> = emptyList(),
    val countsByScope: Map<GlobalSearchScope, Int> = emptyMap(),
    val elapsedMillis: Long = 0L,
    val indexStats: GlobalSearchIndexStats = GlobalSearchIndexStats(),
    val previewResult: GlobalSearchResult? = null
)

class GlobalSearchViewModel(
    private val repository: GlobalSearchRepository
) : ViewModel() {

    private val internalState = MutableStateFlow(SearchQueryState())
    private var searchJob: Job? = null

    val uiState: StateFlow<GlobalSearchUiState> = combine(
        internalState,
        repository.observeRecentSearches(limit = 12)
    ) { state, recent ->
        GlobalSearchUiState(
            query = state.query,
            selectedScope = state.selectedScope,
            dateRangePreset = state.dateRangePreset,
            customStartMillis = state.customStartMillis,
            customEndMillis = state.customEndMillis,
            sortOrder = state.sortOrder,
            isSearching = state.isSearching,
            hasExecutedSearch = state.hasExecutedSearch,
            results = state.results,
            countsByScope = state.countsByScope,
            elapsedMillis = state.elapsedMillis,
            recentSearches = recent,
            indexStats = state.indexStats,
            previewResult = state.previewResult
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = GlobalSearchUiState()
    )

    init {
        refreshIndexStats()
    }

    fun refreshIndexStats() {
        viewModelScope.launch {
            val stats = repository.loadIndexStats()
            internalState.update { it.copy(indexStats = stats) }
        }
    }

    fun onQueryChanged(newQuery: String) {
        internalState.update { it.copy(query = newQuery) }
        triggerSearch(debounceMs = 160L, saveRecent = false)
    }

    fun submitSearch() {
        triggerSearch(debounceMs = 0L, saveRecent = true)
    }

    fun clearQuery() {
        internalState.update { it.copy(query = "") }
        if (internalState.value.selectedScope != null ||
            internalState.value.dateRangePreset != SearchDateRangePreset.ANY_TIME
        ) {
            triggerSearch(debounceMs = 0L, saveRecent = false)
        } else {
            searchJob?.cancel()
            internalState.update {
                it.copy(
                    isSearching = false,
                    hasExecutedSearch = false,
                    results = emptyList(),
                    countsByScope = emptyMap(),
                    elapsedMillis = 0L
                )
            }
        }
    }

    fun selectScope(scope: GlobalSearchScope?) {
        internalState.update { it.copy(selectedScope = scope) }
        triggerSearch(debounceMs = 0L, saveRecent = false)
    }

    fun selectDateRangePreset(preset: SearchDateRangePreset) {
        internalState.update {
            it.copy(
                dateRangePreset = preset,
                customStartMillis = if (preset == SearchDateRangePreset.CUSTOM) it.customStartMillis else null,
                customEndMillis = if (preset == SearchDateRangePreset.CUSTOM) it.customEndMillis else null
            )
        }
        triggerSearch(debounceMs = 0L, saveRecent = false)
    }

    fun setCustomDateRange(startMillis: Long, endMillis: Long) {
        internalState.update {
            it.copy(
                dateRangePreset = SearchDateRangePreset.CUSTOM,
                customStartMillis = startMillis,
                customEndMillis = endMillis
            )
        }
        triggerSearch(debounceMs = 0L, saveRecent = false)
    }

    fun selectSortOrder(order: GlobalSearchSortOrder) {
        internalState.update { it.copy(sortOrder = order) }
        if (uiState.value.isShowingResults) {
            triggerSearch(debounceMs = 0L, saveRecent = false)
        }
    }

    fun resetAllFilters() {
        internalState.update {
            it.copy(
                selectedScope = null,
                dateRangePreset = SearchDateRangePreset.ANY_TIME,
                customStartMillis = null,
                customEndMillis = null,
                sortOrder = GlobalSearchSortOrder.RELEVANCE
            )
        }
        if (internalState.value.query.isNotBlank()) {
            triggerSearch(debounceMs = 0L, saveRecent = false)
        } else {
            searchJob?.cancel()
            internalState.update {
                it.copy(
                    isSearching = false,
                    hasExecutedSearch = false,
                    results = emptyList(),
                    countsByScope = emptyMap(),
                    elapsedMillis = 0L
                )
            }
        }
    }

    fun applyRecentSearch(item: RecentSearchItem) {
        internalState.update {
            it.copy(
                query = item.query,
                selectedScope = item.scopeHint
            )
        }
        triggerSearch(debounceMs = 0L, saveRecent = true)
    }

    fun deleteRecentSearch(id: String) {
        viewModelScope.launch {
            repository.deleteRecentSearch(id)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            repository.clearRecentSearches()
        }
    }

    fun recordCurrentQueryAsRecent() {
        val current = internalState.value
        val trimmed = current.query.trim()
        if (trimmed.length >= 2) {
            viewModelScope.launch {
                repository.recordRecentSearch(
                    query = trimmed,
                    scopeHint = current.selectedScope,
                    resultCount = current.results.size
                )
            }
        }
    }

    fun openResultPreview(result: GlobalSearchResult) {
        recordCurrentQueryAsRecent()
        internalState.update { it.copy(previewResult = result) }
    }

    fun dismissResultPreview() {
        internalState.update { it.copy(previewResult = null) }
    }

    private fun triggerSearch(debounceMs: Long, saveRecent: Boolean) {
        searchJob?.cancel()
        val snapshot = internalState.value
        val shouldSearch = snapshot.query.isNotBlank() ||
            snapshot.selectedScope != null ||
            snapshot.dateRangePreset != SearchDateRangePreset.ANY_TIME

        if (!shouldSearch) {
            internalState.update {
                it.copy(
                    isSearching = false,
                    hasExecutedSearch = false,
                    results = emptyList(),
                    countsByScope = emptyMap(),
                    elapsedMillis = 0L
                )
            }
            return
        }

        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            internalState.update { it.copy(isSearching = true) }
            val current = internalState.value
            val (startMillis, endMillis) = current.dateRangePreset.resolveBounds(
                customStartMillis = current.customStartMillis,
                customEndMillis = current.customEndMillis
            )
            val response = repository.search(
                query = current.query,
                selectedScope = current.selectedScope,
                startMillis = startMillis,
                endMillis = endMillis,
                sortOrder = current.sortOrder
            )
            internalState.update {
                it.copy(
                    isSearching = false,
                    hasExecutedSearch = true,
                    results = response.results,
                    countsByScope = response.countsByScope,
                    elapsedMillis = response.elapsedMillis
                )
            }
            if (saveRecent && current.query.trim().length >= 2) {
                repository.recordRecentSearch(
                    query = current.query,
                    scopeHint = current.selectedScope,
                    resultCount = response.results.size
                )
            }
        }
    }

    companion object {
        fun factory(repository: GlobalSearchRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return GlobalSearchViewModel(repository) as T
                }
            }
    }
}
