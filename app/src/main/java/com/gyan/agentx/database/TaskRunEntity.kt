package com.gyan.agentx.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One multi-agent task run, stored in Room from Phase 5. */
@Entity(tableName = "task_runs")
data class TaskRunEntity(
    @PrimaryKey val id: String,
    val goal: String,
    /** Ordered agent ids, persisted as a JSON array via [Converters]. */
    val agentIds: List<String>,
    val status: String, // RunStatus enum name
    val finalResult: String?,
    val createdAt: Long,
    val finishedAt: Long?
)

/** One step of a task run — one agent's real provider call. */
@Entity(
    tableName = "task_steps",
    foreignKeys = [
        ForeignKey(
            entity = TaskRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskRunId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskRunId")]
)
data class TaskStepEntity(
    @PrimaryKey val id: String,
    val taskRunId: String,
    val agentId: String,
    val agentName: String,
    val orderIndex: Int,
    val status: String, // StepStatus enum name
    val input: String,
    val output: String?,
    val error: String?,
    val attempts: Int,
    val toolsRequested: List<String>,
    val toolsDenied: Boolean,
    val startedAt: Long?,
    val finishedAt: Long?
)
