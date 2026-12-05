package com.gyan.agentx.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/** Room database for AGENT X. Version 2 — Phase 5 adds task runs, Phase 6 adds workflows. */
@Database(
    entities = [
        AgentEntity::class,
        AgentChatMessageEntity::class,
        TaskRunEntity::class,
        TaskStepEntity::class,
        WorkflowEntity::class,
        WorkflowNodeEntity::class,
        WorkflowRunEntity::class,
        WorkflowStepEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun agentDao(): AgentDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun taskRunDao(): TaskRunDao
    abstract fun workflowDao(): WorkflowDao
}
