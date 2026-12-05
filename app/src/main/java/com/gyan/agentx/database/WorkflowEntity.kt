package com.gyan.agentx.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One saved workflow, stored in Room from Phase 6. */
@Entity(tableName = "workflows")
data class WorkflowEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** One node of a saved workflow. Agent nodes carry the assigned agent id. */
@Entity(
    tableName = "workflow_nodes",
    foreignKeys = [
        ForeignKey(
            entity = WorkflowEntity::class,
            parentColumns = ["id"],
            childColumns = ["workflowId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workflowId")]
)
data class WorkflowNodeEntity(
    @PrimaryKey val id: String,
    val workflowId: String,
    val type: String, // NodeType enum name
    val label: String,
    val agentId: String?,
    val orderIndex: Int,
    /** Reserved for future node settings; "{}" for now. */
    val configJson: String
)

/** One execution of a saved workflow. Runs are kept even if the workflow
 * itself is deleted, so run history survives. */
@Entity(tableName = "workflow_runs")
data class WorkflowRunEntity(
    @PrimaryKey val id: String,
    val workflowId: String,
    val workflowName: String,
    val goal: String,
    val status: String, // RunStatus enum name
    val finalResult: String?,
    val createdAt: Long,
    val finishedAt: Long?
)

/** One node execution inside a workflow run. */
@Entity(
    tableName = "workflow_steps",
    foreignKeys = [
        ForeignKey(
            entity = WorkflowRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["workflowRunId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workflowRunId")]
)
data class WorkflowStepEntity(
    @PrimaryKey val id: String,
    val workflowRunId: String,
    val nodeId: String,
    val nodeType: String, // NodeType enum name
    val nodeLabel: String,
    val agentId: String?,
    val agentName: String?,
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
