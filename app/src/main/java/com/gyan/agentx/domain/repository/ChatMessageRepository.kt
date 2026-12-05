package com.gyan.agentx.domain.repository

import com.gyan.agentx.domain.model.ChatMessage
import kotlinx.coroutines.flow.Flow

/**
 * Agent chat history storage, backed by Room from Phase 2.
 * Only storage — the Phase 4 Chat Playground will read and write it.
 */
interface ChatMessageRepository {
    /** All messages for one agent, oldest first. */
    fun messagesForAgent(agentId: String): Flow<List<ChatMessage>>

    /** Stores one message. */
    suspend fun addMessage(message: ChatMessage)

    /** Replaces a stored message (used to grow a streaming reply in place). */
    suspend fun updateMessage(message: ChatMessage)

    /** Deletes one stored message by id. */
    suspend fun deleteMessage(id: String)

    /** Deletes every message of one agent. */
    suspend fun deleteMessagesForAgent(agentId: String)

    /** Deletes all stored chat history. */
    suspend fun clearAll()
}
