package com.gyan.agentx.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatMessageDao {

    @Insert
    suspend fun insert(message: AgentChatMessageEntity)

    /** Replaces a stored message (used to grow a streaming reply in place). */
    @Update
    suspend fun update(message: AgentChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM chat_messages WHERE agentId = :agentId ORDER BY timestamp ASC")
    fun getByAgentId(agentId: String): Flow<List<AgentChatMessageEntity>>

    @Query("DELETE FROM chat_messages WHERE agentId = :agentId")
    suspend fun deleteByAgentId(agentId: String)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}
