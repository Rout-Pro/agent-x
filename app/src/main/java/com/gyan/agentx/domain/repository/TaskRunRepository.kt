package com.gyan.agentx.domain.repository

import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.RunStatus
import com.gyan.agentx.domain.model.TaskRun
import com.gyan.agentx.domain.model.TaskStep
import kotlinx.coroutines.flow.Flow

/** Multi-agent task runs, backed by Room from Phase 5. */
interface TaskRunRepository {
    /** All runs, most recent first. */
    val runs: Flow<List<TaskRun>>

    /** Live run count (drives the Dashboard stat). */
    val runCount: Flow<Int>

    /** One run as a live flow (null when the id does not exist). */
    fun runById(id: String): Flow<TaskRun?>

    /** One run, one-shot (null when the id does not exist). */
    suspend fun getRunOnce(id: String): TaskRun?

    /** All steps of one run, in execution order. */
    fun stepsForRun(runId: String): Flow<List<TaskStep>>

    /** All steps of one run, one-shot, in execution order. */
    suspend fun getStepsOnce(runId: String): List<TaskStep>

    /**
     * Creates a PENDING run with one PENDING step per agent, in order.
     * Returns the run id. The orchestration engine flips the run to RUNNING.
     */
    suspend fun createRun(goal: String, agents: List<Agent>): String

    /** Stores changes to a run (status, final result, finished time). */
    suspend fun updateRun(run: TaskRun)

    /** Stores changes to a step (status, output, error, attempts). */
    suspend fun updateStep(step: TaskStep)

    /** Deletes the run (its steps are cascade-deleted by Room). */
    suspend fun deleteRunById(id: String)
}

/** Convenience: run status after an execution finishes. */
fun TaskRun.withStatus(status: RunStatus, finalResult: String? = this.finalResult): TaskRun =
    copy(
        status = status,
        finalResult = finalResult,
        finishedAt = if (status == RunStatus.RUNNING || status == RunStatus.PENDING) {
            finishedAt
        } else {
            System.currentTimeMillis()
        }
    )
