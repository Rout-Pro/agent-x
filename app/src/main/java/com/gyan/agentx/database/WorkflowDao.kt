package com.gyan.agentx.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkflowDao {

    // ---- Saved workflows ----

    @Insert
    suspend fun insertWorkflow(workflow: WorkflowEntity)

    @Update
    suspend fun updateWorkflow(workflow: WorkflowEntity)

    @Query("DELETE FROM workflows WHERE id = :id")
    suspend fun deleteWorkflowById(id: String)

    @Query("SELECT * FROM workflows ORDER BY updatedAt DESC")
    fun getAllWorkflows(): Flow<List<WorkflowEntity>>

    @Query("SELECT * FROM workflows WHERE id = :id")
    suspend fun getWorkflowByIdOnce(id: String): WorkflowEntity?

    @Query("SELECT COUNT(*) FROM workflows")
    fun countWorkflows(): Flow<Int>

    // ---- Workflow nodes ----

    @Insert
    suspend fun insertNode(node: WorkflowNodeEntity)

    @Update
    suspend fun updateNode(node: WorkflowNodeEntity)

    @Query("DELETE FROM workflow_nodes WHERE id = :id")
    suspend fun deleteNodeById(id: String)

    @Query("SELECT * FROM workflow_nodes WHERE workflowId = :workflowId ORDER BY orderIndex ASC")
    fun getNodesForWorkflow(workflowId: String): Flow<List<WorkflowNodeEntity>>

    @Query("SELECT * FROM workflow_nodes WHERE workflowId = :workflowId ORDER BY orderIndex ASC")
    suspend fun getNodesForWorkflowOnce(workflowId: String): List<WorkflowNodeEntity>

    // ---- Workflow runs ----

    @Insert
    suspend fun insertRun(run: WorkflowRunEntity)

    @Update
    suspend fun updateRun(run: WorkflowRunEntity)

    @Query("SELECT * FROM workflow_runs ORDER BY createdAt DESC")
    fun getAllRuns(): Flow<List<WorkflowRunEntity>>

    @Query("SELECT * FROM workflow_runs WHERE workflowId = :workflowId ORDER BY createdAt DESC")
    fun getRunsForWorkflow(workflowId: String): Flow<List<WorkflowRunEntity>>

    @Query("SELECT * FROM workflow_runs WHERE id = :id")
    fun getRunById(id: String): Flow<WorkflowRunEntity?>

    @Query("SELECT * FROM workflow_runs WHERE id = :id")
    suspend fun getRunByIdOnce(id: String): WorkflowRunEntity?

    @Query("SELECT COUNT(*) FROM workflow_runs")
    fun countRuns(): Flow<Int>

    // ---- Workflow steps ----

    @Insert
    suspend fun insertStep(step: WorkflowStepEntity)

    @Update
    suspend fun updateStep(step: WorkflowStepEntity)

    @Query("SELECT * FROM workflow_steps WHERE workflowRunId = :runId ORDER BY orderIndex ASC")
    fun getStepsForRun(runId: String): Flow<List<WorkflowStepEntity>>

    @Query("SELECT * FROM workflow_steps WHERE workflowRunId = :runId ORDER BY orderIndex ASC")
    suspend fun getStepsForRunOnce(runId: String): List<WorkflowStepEntity>

    @Query("SELECT * FROM workflow_steps WHERE id = :id")
    suspend fun getStepByIdOnce(id: String): WorkflowStepEntity?
}
