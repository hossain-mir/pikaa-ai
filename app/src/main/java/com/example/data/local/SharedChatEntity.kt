package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shared_chats")
data class SharedChatEntity(
    @PrimaryKey
    val shareId: String,
    val conversationId: String,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true,
    val jsonMessages: String
)

data class SharedChatMessageDto(
    val sender: String,
    val content: String,
    val timestamp: Long
)

