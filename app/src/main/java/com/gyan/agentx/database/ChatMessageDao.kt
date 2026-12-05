package com.gyan.agentx.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatMessageDao {

    @Insert
    suspend fun insert(message: AgentChatMessageEntity)

    @Query("SELECT * FROM chat_messages WHERE agentId = :agentId ORDER BY timestamp ASC")
    fun getByAgentId(agentId: String): Flow<List<AgentChatMessageEntity>>

    @Query("DELETE FROM chat_messages WHERE agentId = :agentId")
    suspend fun deleteByAgentId(agentId: String)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}
