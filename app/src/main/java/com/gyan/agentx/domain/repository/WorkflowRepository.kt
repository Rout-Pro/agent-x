package com.gyan.agentx.domain.repository

import com.gyan.agentx.domain.model.NodeType
import com.gyan.agentx.domain.model.RunStatus
import com.gyan.agentx.domain.model.SavedWorkflow
import com.gyan.agentx.domain.model.SavedWorkflowNode
import com.gyan.agentx.domain.model.WorkflowRun
import com.gyan.agentx.domain.model.WorkflowStep
import kotlinx.coroutines.flow.Flow

/** Saved workflows and their runs, backed by Room from Phase 6. */
interface WorkflowRepository {
    /** All saved workflows, most recently updated first. */
    val workflows: Flow<List<SavedWorkflow>>

    /** Live workflow count (drives the Dashboard stat). */
    val workflowCount: Flow<Int>

    /** All runs of every workflow, most recent first. */
    val runs: Flow<List<WorkflowRun>>

    /** Nodes of one workflow, in canvas order. */
    fun nodesForWorkflow(workflowId: String): Flow<List<SavedWorkflowNode>>

    /** Nodes of one workflow, one-shot, in canvas order. */
    suspend fun getNodesOnce(workflowId: String): List<SavedWorkflowNode>

    /** Runs of one workflow, most recent first. */
    fun runsForWorkflow(workflowId: String): Flow<List<WorkflowRun>>

    /** One run as a live flow (null when the id does not exist). */
    fun runById(id: String): Flow<WorkflowRun?>

    /** One run, one-shot (null when the id does not exist). */
    suspend fun getRunOnce(id: String): WorkflowRun?

    /** All steps of one run, in execution order. */
    fun stepsForRun(runId: String): Flow<List<WorkflowStep>>

    /** All steps of one run, one-shot, in execution order. */
    suspend fun getStepsOnce(runId: String): List<WorkflowStep>

    /** Creates a workflow; returns its id. */
    suspend fun createWorkflow(name: String): String

    /** Renames a workflow. */
    suspend fun renameWorkflow(id: String, name: String)

    /** Deletes a workflow (its nodes are cascade-deleted; its runs are kept). */
    suspend fun deleteWorkflowById(id: String)

    /** Adds a node at the end of a workflow's canvas; returns the node id. */
    suspend fun addNode(workflowId: String, type: NodeType, agentId: String? = null): String

    /** Stores changes to a node (label, agent, order). */
    suspend fun updateNode(node: SavedWorkflowNode)

    /** Deletes one node. */
    suspend fun deleteNodeById(id: String)

    /**
     * Creates a PENDING run for a workflow, with one PENDING step per node
     * (snapshot of the workflow's current canvas, in order).
     * Returns the run id.
     */
    suspend fun createRun(workflow: SavedWorkflow, nodes: List<SavedWorkflowNode>, goal: String): String

    /** Stores changes to a run (status, final result, finished time). */
    suspend fun updateRun(run: WorkflowRun)

    /** Stores changes to a step (status, output, error, attempts). */
    suspend fun updateStep(step: WorkflowStep)
}

/** Convenience: run status after an execution finishes. */
fun WorkflowRun.withStatus(status: RunStatus, finalResult: String? = this.finalResult): WorkflowRun =
    copy(
        status = status,
        finalResult = finalResult,
        finishedAt = if (status == RunStatus.RUNNING || status == RunStatus.PENDING) {
            finishedAt
        } else {
            System.currentTimeMillis()
        }
    )
