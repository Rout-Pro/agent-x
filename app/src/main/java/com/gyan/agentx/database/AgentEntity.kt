package com.gyan.agentx.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One agent, stored in Room.
 * toolPermissions is a Set<String> (web_search, file_access, code_execution,
 * image_generation) persisted via [Converters]; knowledgeAccess holds the
 * ids (document names) of Knowledge Base documents the agent may use.
 */
@Entity(tableName = "agents")
data class AgentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val role: String, // AgentRole enum name
    val instructions: String,
    val modelId: String,
    val toolPermissions: Set<String>,
    val knowledgeAccess: List<String>,
    val createdAt: Long,
    val updatedAt: Long
)
