package com.gyan.agentx.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/** Room database for AGENT X. Version 1 — Phase 2 is the first schema. */
@Database(
    entities = [AgentEntity::class, AgentChatMessageEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun agentDao(): AgentDao
    abstract fun chatMessageDao(): ChatMessageDao
}
