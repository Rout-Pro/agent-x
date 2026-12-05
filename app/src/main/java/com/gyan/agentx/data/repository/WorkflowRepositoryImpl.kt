package com.gyan.agentx.data.repository

import com.gyan.agentx.database.WorkflowDao
import com.gyan.agentx.database.WorkflowEntity
import com.gyan.agentx.database.WorkflowNodeEntity
import com.gyan.agentx.database.WorkflowRunEntity
import com.gyan.agentx.database.WorkflowStepEntity
import com.gyan.agentx.domain.model.NodeType
import com.gyan.agentx.domain.model.RunStatus
import com.gyan.agentx.domain.model.SavedWorkflow
import com.gyan.agentx.domain.model.SavedWorkflowNode
import com.gyan.agentx.domain.model.StepStatus
import com.gyan.agentx.domain.model.WorkflowRun
import com.gyan.agentx.domain.model.WorkflowStep
import com.gyan.agentx.domain.repository.WorkflowRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private fun WorkflowEntity.toDomain(): SavedWorkflow = SavedWorkflow(
    id = id,
    name = name,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun SavedWorkflow.toEntity(): WorkflowEntity = WorkflowEntity(
    id = id,
    name = name,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun WorkflowNodeEntity.toDomain(): SavedWorkflowNode = SavedWorkflowNode(
    id = id,
    workflowId = workflowId,
    type = runCatching { NodeType.valueOf(type) }.getOrDefault(NodeType.RESEARCH),
    label = label,
    agentId = agentId,
    order = orderIndex
)

private fun SavedWorkflowNode.toEntity(): WorkflowNodeEntity = WorkflowNodeEntity(
    id = id,
    workflowId = workflowId,
    type = type.name,
    label = label,
    agentId = agentId,
    orderIndex = order,
    configJson = "{}"
)

private fun WorkflowRunEntity.toDomain(): WorkflowRun = WorkflowRun(
    id = id,
    workflowId = workflowId,
    workflowName = workflowName,
    goal = goal,
    status = runCatching { RunStatus.valueOf(status) }.getOrDefault(RunStatus.PENDING),
    finalResult = finalResult,
    createdAt = createdAt,
    finishedAt = finishedAt
)

private fun WorkflowRun.toEntity(): WorkflowRunEntity = WorkflowRunEntity(
    id = id,
    workflowId = workflowId,
    workflowName = workflowName,
    goal = goal,
    status = status.name,
    finalResult = finalResult,
    createdAt = createdAt,
    finishedAt = finishedAt
)

private fun WorkflowStepEntity.toDomain(): WorkflowStep = WorkflowStep(
    id = id,
    workflowRunId = workflowRunId,
    nodeId = nodeId,
    nodeType = runCatching { NodeType.valueOf(nodeType) }.getOrDefault(NodeType.RESEARCH),
    nodeLabel = nodeLabel,
    agentId = agentId,
    agentName = agentName,
    order = orderIndex,
    status = runCatching { StepStatus.valueOf(status) }.getOrDefault(StepStatus.PENDING),
    input = input,
    output = output,
    error = error,
    attempts = attempts,
    toolsRequested = toolsRequested,
    toolsDenied = toolsDenied,
    startedAt = startedAt,
    finishedAt = finishedAt
)

private fun WorkflowStep.toEntity(): WorkflowStepEntity = WorkflowStepEntity(
    id = id,
    workflowRunId = workflowRunId,
    nodeId = nodeId,
    nodeType = nodeType.name,
    nodeLabel = nodeLabel,
    agentId = agentId,
    agentName = agentName,
    orderIndex = order,
    status = status.name,
    input = input,
    output = output,
    error = error,
    attempts = attempts,
    toolsRequested = toolsRequested,
    toolsDenied = toolsDenied,
    startedAt = startedAt,
    finishedAt = finishedAt
)

/** Room implementation of [WorkflowRepository]. */
@Singleton
class WorkflowRepositoryImpl @Inject constructor(
    private val dao: WorkflowDao
) : WorkflowRepository {

    override val workflows: Flow<List<SavedWorkflow>> =
        dao.getAllWorkflows().map { list -> list.map { it.toDomain() } }

    override val workflowCount: Flow<Int> = dao.countWorkflows()

    override val runs: Flow<List<WorkflowRun>> =
        dao.getAllRuns().map { list -> list.map { it.toDomain() } }

    override fun nodesForWorkflow(workflowId: String): Flow<List<SavedWorkflowNode>> =
        dao.getNodesForWorkflow(workflowId).map { list -> list.map { it.toDomain() } }

    override suspend fun getNodesOnce(workflowId: String): List<SavedWorkflowNode> =
        dao.getNodesForWorkflowOnce(workflowId).map { it.toDomain() }

    override fun runsForWorkflow(workflowId: String): Flow<List<WorkflowRun>> =
        dao.getRunsForWorkflow(workflowId).map { list -> list.map { it.toDomain() } }

    override fun runById(id: String): Flow<WorkflowRun?> =
        dao.getRunById(id).map { it?.toDomain() }

    override suspend fun getRunOnce(id: String): WorkflowRun? =
        dao.getRunByIdOnce(id)?.toDomain()

    override fun stepsForRun(runId: String): Flow<List<WorkflowStep>> =
        dao.getStepsForRun(runId).map { list -> list.map { it.toDomain() } }

    override suspend fun getStepsOnce(runId: String): List<WorkflowStep> =
        dao.getStepsForRunOnce(runId).map { it.toDomain() }

    override suspend fun createWorkflow(name: String): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        dao.insertWorkflow(
            WorkflowEntity(id = id, name = name, createdAt = now, updatedAt = now)
        )
        return id
    }

    override suspend fun renameWorkflow(id: String, name: String) {
        val current = dao.getWorkflowByIdOnce(id) ?: return
        dao.updateWorkflow(current.copy(name = name, updatedAt = System.currentTimeMillis()))
    }

    override suspend fun deleteWorkflowById(id: String) {
        dao.deleteWorkflowById(id)
    }

    override suspend fun addNode(workflowId: String, type: NodeType, agentId: String?): String {
        val order = dao.getNodesForWorkflowOnce(workflowId).size
        val id = UUID.randomUUID().toString()
        dao.insertNode(
            WorkflowNodeEntity(
                id = id,
                workflowId = workflowId,
                type = type.name,
                label = "${type.displayName} step ${order + 1}",
                agentId = agentId,
                orderIndex = order,
                configJson = "{}"
            )
        )
        dao.getWorkflowByIdOnce(workflowId)?.let {
            dao.updateWorkflow(it.copy(updatedAt = System.currentTimeMillis()))
        }
        return id
    }

    override suspend fun updateNode(node: SavedWorkflowNode) {
        dao.updateNode(node.toEntity())
        dao.getWorkflowByIdOnce(node.workflowId)?.let {
            dao.updateWorkflow(it.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    override suspend fun deleteNodeById(id: String) {
        dao.deleteNodeById(id)
    }

    override suspend fun createRun(
        workflow: SavedWorkflow,
        nodes: List<SavedWorkflowNode>,
        goal: String
    ): String {
        val now = System.currentTimeMillis()
        val runId = UUID.randomUUID().toString()
        dao.insertRun(
            WorkflowRunEntity(
                id = runId,
                workflowId = workflow.id,
                workflowName = workflow.name,
                goal = goal,
                status = RunStatus.PENDING.name,
                finalResult = null,
                createdAt = now,
                finishedAt = null
            )
        )
        nodes.forEachIndexed { index, node ->
            dao.insertStep(
                WorkflowStepEntity(
                    id = UUID.randomUUID().toString(),
                    workflowRunId = runId,
                    nodeId = node.id,
                    nodeType = node.type.name,
                    nodeLabel = node.label,
                    agentId = node.agentId,
                    agentName = null,
                    orderIndex = index,
                    status = StepStatus.PENDING.name,
                    input = "",
                    output = null,
                    error = null,
                    attempts = 0,
                    toolsRequested = emptyList(),
                    toolsDenied = false,
                    startedAt = null,
                    finishedAt = null
                )
            )
        }
        return runId
    }

    override suspend fun updateRun(run: WorkflowRun) {
        dao.updateRun(run.toEntity())
    }

    override suspend fun updateStep(step: WorkflowStep) {
        dao.updateStep(step.toEntity())
    }
}
