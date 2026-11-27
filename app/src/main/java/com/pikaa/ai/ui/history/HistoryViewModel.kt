package com.pikaa.ai.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.repository.ChatRepository
import com.pikaa.ai.domain.model.ChatCategory
import com.pikaa.ai.domain.model.Conversation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryFilterTab(val label: String) {
    ALL("All"),
    PINNED("Pinned"),
    FAVORITES("Favorites")
}

data class HistoryUiState(
    val searchQuery: String = "",
    val selectedTab: HistoryFilterTab = HistoryFilterTab.ALL,
    val selectedCategory: ChatCategory? = null,
    val conversations: List<Conversation> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedTab = MutableStateFlow(HistoryFilterTab.ALL)
    private val selectedCategory = MutableStateFlow<ChatCategory?>(null)

    private val searchedConversations = searchQuery.flatMapLatest { query ->
        chatRepository.searchConversations(query)
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        searchQuery,
        selectedTab,
        selectedCategory,
        searchedConversations
    ) { query, tab, category, items ->
        val filtered = items.filter { conv ->
            val matchesTab = when (tab) {
                HistoryFilterTab.ALL -> true
                HistoryFilterTab.PINNED -> conv.isPinned
                HistoryFilterTab.FAVORITES -> conv.isFavorite
            }
            val matchesCategory = category == null || conv.category == category
            matchesTab && matchesCategory
        }
        HistoryUiState(
            searchQuery = query,
            selectedTab = tab,
            selectedCategory = category,
            conversations = filtered
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HistoryUiState()
    )

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun onSelectFilterTab(tab: HistoryFilterTab) {
        selectedTab.value = tab
    }

    fun onSelectCategory(category: ChatCategory?) {
        selectedCategory.value = if (selectedCategory.value == category) null else category
    }

    fun togglePinned(conversation: Conversation) {
        viewModelScope.launch {
            chatRepository.toggleConversationPinned(conversation.id, !conversation.isPinned)
        }
    }

    fun toggleFavorite(conversation: Conversation) {
        viewModelScope.launch {
            chatRepository.toggleConversationFavorite(conversation.id, !conversation.isFavorite)
        }
    }

    fun setConversationCategory(conversationId: String, category: ChatCategory) {
        viewModelScope.launch {
            chatRepository.setConversationCategory(conversationId, category)
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            chatRepository.renameConversation(conversationId, newTitle)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            chatRepository.deleteConversation(conversationId)
        }
    }

    companion object {
        fun factory(chatRepository: ChatRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HistoryViewModel(chatRepository) as T
                }
            }
    }
}
