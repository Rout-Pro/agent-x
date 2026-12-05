package com.gyan.agentx.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One chat message in an agent's history. Stored from Phase 2 so the
 * Phase 4 Chat Playground has real history to show; no chat UI reads it yet.
 * Messages are deleted automatically when their agent is deleted (cascade).
 */
@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = AgentEntity::class,
            parentColumns = ["id"],
            childColumns = ["agentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("agentId")]
)
data class AgentChatMessageEntity(
    @PrimaryKey val id: String,
    val agentId: String,
    val role: String, // "user" | "agent"
    val content: String,
    val timestamp: Long
)
