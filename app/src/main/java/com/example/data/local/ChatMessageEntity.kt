package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sender: String, // "USER" or "HUMEIRA"
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isCommand: Boolean = false,
    val isError: Boolean = false,
    val imageUri: String? = null,
    val conversationId: String = "default",
    val attachmentsJson: String? = null,
    val requestId: String? = null
) {
    fun getAttachments(): List<AttachmentItem> {
        val fromJson = AttachmentItem.listFromJson(attachmentsJson)
        if (fromJson.isNotEmpty()) return fromJson
        return if (!imageUri.isNullOrBlank()) {
            listOf(
                AttachmentItem(
                    uri = imageUri,
                    name = "Image Attachment",
                    mimeType = "image/jpeg",
                    isImage = true
                )
            )
        } else {
            emptyList()
        }
    }

    companion object {
        const val SENDER_USER = "USER"
        const val SENDER_HUMEIRA = "HUMEIRA"
        const val SENDER_PIKAA = "HUMEIRA" // Keep alias so existing code compiles smoothly
    }
}
