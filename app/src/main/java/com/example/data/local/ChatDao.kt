package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :convoId ORDER BY timestamp ASC")
    fun getMessagesForConversation(convoId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT COUNT(*) FROM chat_messages")
    fun getMessageCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM chat_messages WHERE conversationId = :convoId")
    fun getMessageCountForConversation(convoId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :msgId")
    suspend fun deleteMessageById(msgId: Long)

    @Query("DELETE FROM chat_messages WHERE conversationId = :convoId")
    suspend fun deleteMessagesForConversation(convoId: String)

    @Query("DELETE FROM chat_messages")
    suspend fun deleteAllMessages()

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :convoId ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessagesForConversation(convoId: String, limit: Int): List<ChatMessageEntity>

    @Query("SELECT COUNT(*) FROM chat_messages WHERE conversationId = :convoId AND requestId = :reqId")
    suspend fun countMessagesByRequestId(convoId: String, reqId: String): Int

    @Query("SELECT COUNT(*) FROM chat_messages WHERE conversationId = :convoId AND sender = :sender AND message = :msg AND timestamp > :sinceTime")
    suspend fun countIdenticalRecentMessages(convoId: String, sender: String, msg: String, sinceTime: Long): Int

    // Conversations table operations
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun getAllConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE userId = :userId OR userId = '' ORDER BY updatedAt DESC")
    fun getConversationsForUser(userId: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :convoId LIMIT 1")
    suspend fun getConversationById(convoId: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ConversationEntity)

    @Query("UPDATE conversations SET title = :newTitle, updatedAt = :updatedAt WHERE id = :convoId")
    suspend fun renameConversation(convoId: String, newTitle: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE conversations SET preview = :preview, updatedAt = :updatedAt, messageCount = messageCount + 1 WHERE id = :convoId")
    suspend fun updateConversationPreview(convoId: String, preview: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM conversations WHERE id = :convoId")
    suspend fun deleteConversation(convoId: String)

    @Query("DELETE FROM conversations WHERE userId = :userId OR userId = ''")
    suspend fun deleteConversationsForUser(userId: String)

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()

    // Shared Chats operations
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSharedChat(sharedChat: SharedChatEntity)

    @Query("SELECT * FROM shared_chats ORDER BY createdAt DESC")
    fun getAllSharedChats(): Flow<List<SharedChatEntity>>

    @Query("SELECT * FROM shared_chats WHERE shareId = :shareId LIMIT 1")
    suspend fun getSharedChatById(shareId: String): SharedChatEntity?

    @Query("UPDATE shared_chats SET isActive = 0 WHERE shareId = :shareId")
    suspend fun disableSharedChat(shareId: String)

    @Query("DELETE FROM shared_chats WHERE shareId = :shareId")
    suspend fun deleteSharedChat(shareId: String)
}
