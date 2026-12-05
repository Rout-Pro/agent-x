package com.gyan.agentx.agents.orchestration

import com.gyan.agentx.domain.model.RunStatus
import com.gyan.agentx.domain.model.StepStatus
import com.gyan.agentx.domain.model.TaskRun
import com.gyan.agentx.domain.model.TaskStep
import com.gyan.agentx.domain.model.WorkflowRun
import com.gyan.agentx.domain.model.WorkflowStep
import com.gyan.agentx.domain.repository.TaskRunRepository
import com.gyan.agentx.domain.repository.WorkflowRepository
import com.gyan.agentx.domain.repository.withStatus
import javax.inject.Inject

/**
 * Owns every run/step status transition and persists it to Room immediately,
 * so the UI always shows the real state — even if the app is killed mid-run.
 */
class ExecutionStateManager @Inject constructor(
    private val taskRunRepository: TaskRunRepository,
    private val workflowRepository: WorkflowRepository
) {

    // ---- Task runs ----

    suspend fun startTaskRun(run: TaskRun): TaskRun {
        val updated = run.copy(status = RunStatus.RUNNING)
        taskRunRepository.updateRun(updated)
        return updated
    }

    suspend fun finishTaskRun(run: TaskRun, status: RunStatus, finalResult: String?): TaskRun {
        val updated = run.withStatus(status, finalResult)
        taskRunRepository.updateRun(updated)
        return updated
    }

    suspend fun startTaskStep(step: TaskStep): TaskStep {
        val updated = step.copy(
            status = StepStatus.RUNNING,
            startedAt = System.currentTimeMillis(),
            error = null
        )
        taskRunRepository.updateStep(updated)
        return updated
    }

    suspend fun noteTaskStepAttempt(step: TaskStep, input: String): TaskStep {
        val updated = step.copy(attempts = step.attempts + 1, input = input)
        taskRunRepository.updateStep(updated)
        return updated
    }

    suspend fun noteTaskStepTools(step: TaskStep, tools: List<String>, denied: Boolean): TaskStep {
        val updated = step.copy(toolsRequested = tools, toolsDenied = denied)
        taskRunRepository.updateStep(updated)
        return updated
    }

    suspend fun completeTaskStep(step: TaskStep, output: String): TaskStep {
        val updated = step.copy(
            status = StepStatus.DONE,
            output = output,
            error = null,
            finishedAt = System.currentTimeMillis()
        )
        taskRunRepository.updateStep(updated)
        return updated
    }

    suspend fun failTaskStep(step: TaskStep, error: String): TaskStep {
        val updated = step.copy(
            status = StepStatus.FAILED,
            error = error,
            finishedAt = System.currentTimeMillis()
        )
        taskRunRepository.updateStep(updated)
        return updated
    }

    suspend fun skipTaskStep(step: TaskStep): TaskStep {
        val updated = step.copy(
            status = StepStatus.SKIPPED,
            finishedAt = System.currentTimeMillis()
        )
        taskRunRepository.updateStep(updated)
        return updated
    }

    suspend fun cancelTaskStep(step: TaskStep): TaskStep {
        val updated = step.copy(
            status = StepStatus.CANCELLED,
            finishedAt = System.currentTimeMillis()
        )
        taskRunRepository.updateStep(updated)
        return updated
    }

    // ---- Workflow runs ----

    suspend fun startWorkflowRun(run: WorkflowRun): WorkflowRun {
        val updated = run.copy(status = RunStatus.RUNNING)
        workflowRepository.updateRun(updated)
        return updated
    }

    suspend fun finishWorkflowRun(
        run: WorkflowRun,
        status: RunStatus,
        finalResult: String?
    ): WorkflowRun {
        val updated = run.withStatus(status, finalResult)
        workflowRepository.updateRun(updated)
        return updated
    }

    suspend fun startWorkflowStep(step: WorkflowStep): WorkflowStep {
        val updated = step.copy(
            status = StepStatus.RUNNING,
            startedAt = System.currentTimeMillis(),
            error = null
        )
        workflowRepository.updateStep(updated)
        return updated
    }

    suspend fun noteWorkflowStepAttempt(step: WorkflowStep, input: String): WorkflowStep {
        val updated = step.copy(attempts = step.attempts + 1, input = input)
        workflowRepository.updateStep(updated)
        return updated
    }

    suspend fun noteWorkflowStepTools(
        step: WorkflowStep,
        tools: List<String>,
        denied: Boolean
    ): WorkflowStep {
        val updated = step.copy(toolsRequested = tools, toolsDenied = denied)
        workflowRepository.updateStep(updated)
        return updated
    }

    suspend fun completeWorkflowStep(step: WorkflowStep, output: String): WorkflowStep {
        val updated = step.copy(
            status = StepStatus.DONE,
            output = output,
            error = null,
            finishedAt = System.currentTimeMillis()
        )
        workflowRepository.updateStep(updated)
        return updated
    }

    suspend fun failWorkflowStep(step: WorkflowStep, error: String): WorkflowStep {
        val updated = step.copy(
            status = StepStatus.FAILED,
            error = error,
            finishedAt = System.currentTimeMillis()
        )
        workflowRepository.updateStep(updated)
        return updated
    }

    suspend fun skipWorkflowStep(step: WorkflowStep): WorkflowStep {
        val updated = step.copy(
            status = StepStatus.SKIPPED,
            finishedAt = System.currentTimeMillis()
        )
        workflowRepository.updateStep(updated)
        return updated
    }

    suspend fun cancelWorkflowStep(step: WorkflowStep): WorkflowStep {
        val updated = step.copy(
            status = StepStatus.CANCELLED,
            finishedAt = System.currentTimeMillis()
        )
        workflowRepository.updateStep(updated)
        return updated
    }
}
