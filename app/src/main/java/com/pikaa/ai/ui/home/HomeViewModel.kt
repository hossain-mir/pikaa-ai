package com.pikaa.ai.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.repository.ChatRepository
import com.pikaa.ai.data.repository.IntelligentNotificationsRepository
import com.pikaa.ai.domain.model.Conversation
import com.pikaa.ai.domain.model.SuggestedPrompt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val recentConversations: List<Conversation> = emptyList(),
    val suggestedPrompts: List<SuggestedPrompt> = emptyList(),
    val composerInput: String = "",
    val unreadNotificationCount: Int = 0
)

class HomeViewModel(
    private val chatRepository: ChatRepository,
    private val notificationsRepository: IntelligentNotificationsRepository
) : ViewModel() {

    private val composerInput = MutableStateFlow("")
    private val suggestedPrompts = chatRepository.getSuggestedPrompts()

    val uiState: StateFlow<HomeUiState> = combine(
        chatRepository.observeRecentConversations(limit = 4),
        composerInput,
        notificationsRepository.unreadCountFlow
    ) { recent, input, unreadNotifications ->
        HomeUiState(
            recentConversations = recent,
            suggestedPrompts = suggestedPrompts,
            composerInput = input,
            unreadNotificationCount = unreadNotifications
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(suggestedPrompts = suggestedPrompts)
    )

    fun onComposerInputChanged(value: String) {
        composerInput.value = value
    }

    fun startNewBlankChat(onCreated: (String) -> Unit) {
        onCreated("")
    }

    fun startChatWithPrompt(prompt: String, onCreated: (String) -> Unit) {
        val cleaned = prompt.trim()
        if (cleaned.isEmpty()) return
        composerInput.value = ""
        viewModelScope.launch {
            val conversation = chatRepository.createConversation()
            chatRepository.addUserMessage(conversation.id, cleaned)
            onCreated(conversation.id)
        }
    }

    companion object {
        fun factory(
            chatRepository: ChatRepository,
            notificationsRepository: IntelligentNotificationsRepository
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(chatRepository, notificationsRepository) as T
                }
            }
    }
}
