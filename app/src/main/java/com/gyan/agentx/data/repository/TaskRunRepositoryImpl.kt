package com.gyan.agentx.data.repository

import com.gyan.agentx.database.TaskRunDao
import com.gyan.agentx.database.TaskRunEntity
import com.gyan.agentx.database.TaskStepEntity
import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.RunStatus
import com.gyan.agentx.domain.model.StepStatus
import com.gyan.agentx.domain.model.TaskRun
import com.gyan.agentx.domain.model.TaskStep
import com.gyan.agentx.domain.repository.TaskRunRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private fun TaskRunEntity.toDomain(agentIds: List<String>): TaskRun = TaskRun(
    id = id,
    goal = goal,
    agentIds = agentIds,
    status = runCatching { RunStatus.valueOf(status) }.getOrDefault(RunStatus.PENDING),
    finalResult = finalResult,
    createdAt = createdAt,
    finishedAt = finishedAt
)

private fun TaskRun.toEntity(): TaskRunEntity = TaskRunEntity(
    id = id,
    goal = goal,
    agentIds = agentIds,
    status = status.name,
    finalResult = finalResult,
    createdAt = createdAt,
    finishedAt = finishedAt
)

private fun TaskStepEntity.toDomain(): TaskStep = TaskStep(
    id = id,
    taskRunId = taskRunId,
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

private fun TaskStep.toEntity(): TaskStepEntity = TaskStepEntity(
    id = id,
    taskRunId = taskRunId,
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

/** Room implementation of [TaskRunRepository]. */
@Singleton
class TaskRunRepositoryImpl @Inject constructor(
    private val dao: TaskRunDao
) : TaskRunRepository {

    override val runs: Flow<List<TaskRun>> =
        dao.getAllRuns().map { list -> list.map { it.toDomain(it.agentIds) } }

    override val runCount: Flow<Int> = dao.countRuns()

    override fun runById(id: String): Flow<TaskRun?> =
        dao.getRunById(id).map { it?.toDomain(it.agentIds) }

    override suspend fun getRunOnce(id: String): TaskRun? =
        dao.getRunByIdOnce(id)?.let { it.toDomain(it.agentIds) }

    override fun stepsForRun(runId: String): Flow<List<TaskStep>> =
        dao.getStepsForRun(runId).map { list -> list.map { it.toDomain() } }

    override suspend fun getStepsOnce(runId: String): List<TaskStep> =
        dao.getStepsForRunOnce(runId).map { it.toDomain() }

    override suspend fun createRun(goal: String, agents: List<Agent>): String {
        val now = System.currentTimeMillis()
        val runId = UUID.randomUUID().toString()
        dao.insertRun(
            TaskRunEntity(
                id = runId,
                goal = goal,
                agentIds = agents.map { it.id },
                status = RunStatus.PENDING.name,
                finalResult = null,
                createdAt = now,
                finishedAt = null
            )
        )
        agents.forEachIndexed { index, agent ->
            dao.insertStep(
                TaskStepEntity(
                    id = UUID.randomUUID().toString(),
                    taskRunId = runId,
                    agentId = agent.id,
                    agentName = agent.name,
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

    override suspend fun updateRun(run: TaskRun) {
        dao.updateRun(run.toEntity())
    }

    override suspend fun updateStep(step: TaskStep) {
        dao.updateStep(step.toEntity())
    }

    override suspend fun deleteRunById(id: String) {
        dao.deleteRunById(id)
    }
}
