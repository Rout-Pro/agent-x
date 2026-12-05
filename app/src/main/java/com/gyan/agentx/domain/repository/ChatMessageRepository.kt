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

    /** Deletes every message of one agent. */
    suspend fun deleteMessagesForAgent(agentId: String)

    /** Deletes all stored chat history. */
    suspend fun clearAll()
}
