package com.gyan.agentx.data.repository

import com.gyan.agentx.database.AgentChatMessageEntity
import com.gyan.agentx.database.ChatMessageDao
import com.gyan.agentx.domain.model.ChatMessage
import com.gyan.agentx.domain.model.ChatRole
import com.gyan.agentx.domain.repository.ChatMessageRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private fun AgentChatMessageEntity.toDomain(): ChatMessage = ChatMessage(
    id = id,
    agentId = agentId,
    role = if (role == "agent") ChatRole.AGENT else ChatRole.USER,
    content = content,
    timestamp = timestamp
)

private fun ChatMessage.toEntity(): AgentChatMessageEntity = AgentChatMessageEntity(
    id = id,
    agentId = agentId,
    role = if (role == ChatRole.AGENT) "agent" else "user",
    content = content,
    timestamp = timestamp
)

/** Room implementation of [ChatMessageRepository]. */
@Singleton
class ChatMessageRepositoryImpl @Inject constructor(
    private val dao: ChatMessageDao
) : ChatMessageRepository {

    override fun messagesForAgent(agentId: String): Flow<List<ChatMessage>> =
        dao.getByAgentId(agentId).map { list -> list.map { it.toDomain() } }

    override suspend fun addMessage(message: ChatMessage) {
        dao.insert(message.toEntity())
    }

    override suspend fun updateMessage(message: ChatMessage) {
        dao.update(message.toEntity())
    }

    override suspend fun deleteMessage(id: String) {
        dao.deleteById(id)
    }

    override suspend fun deleteMessagesForAgent(agentId: String) {
        dao.deleteByAgentId(agentId)
    }

    override suspend fun clearAll() {
        dao.clearAll()
    }
}
