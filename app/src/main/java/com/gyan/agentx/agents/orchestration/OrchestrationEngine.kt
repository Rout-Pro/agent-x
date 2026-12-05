package com.gyan.agentx.agents.orchestration

import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.FailureAction
import com.gyan.agentx.domain.model.NodeType
import com.gyan.agentx.domain.model.RunStatus
import com.gyan.agentx.domain.model.StepStatus
import com.gyan.agentx.domain.model.TaskRun
import com.gyan.agentx.domain.model.TaskStep
import com.gyan.agentx.domain.model.ToolApprovalRequest
import com.gyan.agentx.domain.model.WorkflowRun
import com.gyan.agentx.domain.model.WorkflowStep
import com.gyan.agentx.domain.repository.AgentRepository
import com.gyan.agentx.domain.repository.TaskRunRepository
import com.gyan.agentx.domain.repository.WorkflowRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/** Asks the user to allow or deny tool use for one step. */
typealias ToolApprovalHandler = suspend (ToolApprovalRequest) -> Boolean

/** Asks the user what to do when a step fails. */
typealias FailureHandler = suspend (stepLabel: String, error: String, canRetry: Boolean) -> FailureAction

/** What one step's execution decided for the run. */
private enum class StepFlow {
    CONTINUE,
    STOP_FAILED
}

/**
 * Multi-agent orchestration engine (Phases 5 + 6). Runs task chains and
 * workflow pipelines sequentially: each step is a REAL provider call with
 * that agent's instructions and model, and the previous step's real output
 * becomes context for the next. Nothing is claimed done unless its provider
 * call actually succeeded.
 *
 * The engine pauses for two kinds of user input, delivered through suspending
 * callbacks the ViewModel implements with dialogs:
 * - tool approval before a step whose agent holds tool permissions,
 * - a failure decision (retry / skip / stop) when a step fails.
 *
 * runTask is resumable: calling it again on a FAILED run continues from the
 * first unfinished step.
 */
@Singleton
class OrchestrationEngine @Inject constructor(
    private val agentRepository: AgentRepository,
    private val taskRunRepository: TaskRunRepository,
    private val workflowRepository: WorkflowRepository,
    private val selector: AgentSelector,
    private val executor: TaskExecutor,
    private val collector: ResultCollector,
    private val stateManager: ExecutionStateManager,
    private val eventLogger: EventLogger
) {

    // ================= Task runs (Phase 5) =================

    suspend fun runTask(
        runId: String,
        onApproval: ToolApprovalHandler,
        onFailure: FailureHandler
    ) {
        val run = taskRunRepository.getRunOnce(runId) ?: return
        var currentRun = stateManager.startTaskRun(run)
        val priorOutputs = mutableListOf<Pair<String, String>>()
        try {
            // Rebuild context from already-DONE steps (resume support).
            taskRunRepository.getStepsOnce(runId)
                .filter { it.status == StepStatus.DONE && it.output != null }
                .forEach { priorOutputs.add(it.agentName to it.output!!) }
            while (true) {
                val next = taskRunRepository.getStepsOnce(runId)
                    .firstOrNull { it.status == StepStatus.PENDING || it.status == StepStatus.FAILED }
                    ?: break
                // A FAILED step with exhausted attempts cannot be retried.
                if (next.status == StepStatus.FAILED &&
                    next.attempts >= TaskExecutor.MAX_ATTEMPTS
                ) {
                    stopTaskRunFailed(currentRun)
                    return
                }
                when (runTaskStep(currentRun, next, priorOutputs, onApproval, onFailure)) {
                    StepFlow.CONTINUE -> {
                        val done = taskRunRepository.getStepsOnce(runId)
                            .firstOrNull { it.id == next.id }
                        if (done != null && done.status == StepStatus.DONE && done.output != null) {
                            priorOutputs.add(done.agentName to done.output!!)
                        }
                    }
                    StepFlow.STOP_FAILED -> {
                        stopTaskRunFailed(currentRun)
                        return
                    }
                }
            }
            val finalSteps = taskRunRepository.getStepsOnce(runId)
            val anyFailed = finalSteps.any { it.status == StepStatus.FAILED }
            val anySkipped = finalSteps.any { it.status == StepStatus.SKIPPED }
            val finalResult = collector.finalResult(priorOutputs.map { it.second })
            val status = when {
                anyFailed -> RunStatus.FAILED
                anySkipped -> RunStatus.PARTIAL
                else -> RunStatus.DONE
            }
            currentRun = stateManager.finishTaskRun(currentRun, status, finalResult)
            eventLogger.log("Task run finished", "${currentRun.goal} — ${status.displayName}")
        } catch (e: CancellationException) {
            cancelRemainingTaskSteps(runId)
            val latest = taskRunRepository.getRunOnce(runId) ?: currentRun
            stateManager.finishTaskRun(latest, RunStatus.CANCELLED, latest.finalResult)
            eventLogger.log("Task run cancelled", currentRun.goal)
            throw e
        }
    }

    /** Resuming a FAILED run is the same as running it: it continues from the
     * first unfinished step. */
    suspend fun resumeTask(
        runId: String,
        onApproval: ToolApprovalHandler,
        onFailure: FailureHandler
    ) = runTask(runId, onApproval, onFailure)

    private suspend fun runTaskStep(
        run: TaskRun,
        step: TaskStep,
        priorOutputs: MutableList<Pair<String, String>>,
        onApproval: ToolApprovalHandler,
        onFailure: FailureHandler
    ): StepFlow {
        var current = stateManager.startTaskStep(step)
        val agent = agentRepository.getAgent(step.agentId)
        if (agent == null) {
            current = stateManager.failTaskStep(
                current,
                "Agent “${step.agentName}” no longer exists. It may have been deleted."
            )
            return decideTaskFailure(current, onFailure)
        }
        val selection = selector.select(agent)
        if (selection is SelectionResult.NotReady) {
            current = stateManager.failTaskStep(current, selection.message)
            return decideTaskFailure(current, onFailure)
        }
        val provider = (selection as SelectionResult.Ready).provider
        var approvalAsked = false
        var autoRetried = false
        while (true) {
            if (!approvalAsked && agent.tools.isNotEmpty()) {
                approvalAsked = true
                val allowed = onApproval(
                    ToolApprovalRequest(agent.name, agent.tools, step.agentName)
                )
                current = stateManager.noteTaskStepTools(current, agent.tools, denied = !allowed)
            }
            val input = collector.buildInput(run.goal, priorOutputs)
            current = stateManager.noteTaskStepAttempt(current, input)
            when (val outcome = executor.execute(agent, input, provider)) {
                is StepOutcome.Success -> {
                    stateManager.completeTaskStep(current, outcome.output)
                    return StepFlow.CONTINUE
                }
                is StepOutcome.Failure -> {
                    if (outcome.transient && !autoRetried) {
                        autoRetried = true
                        continue
                    }
                    current = stateManager.failTaskStep(current, outcome.error)
                    val canRetry = current.attempts < TaskExecutor.MAX_ATTEMPTS
                    val action = onFailure(current.agentName, outcome.error, canRetry)
                    when (action) {
                        FailureAction.RETRY -> {
                            if (!canRetry) return StepFlow.STOP_FAILED
                            current = stateManager.startTaskStep(current)
                        }
                        FailureAction.SKIP -> {
                            stateManager.skipTaskStep(current)
                            return StepFlow.CONTINUE
                        }
                        FailureAction.STOP -> return StepFlow.STOP_FAILED
                    }
                }
            }
        }
    }

    /**
     * Setup failures (missing agent, missing key) cannot be fixed without
     * leaving the screen, so Retry is not offered here — the user can fix the
     * setup and Resume the run from the Task Center instead.
     */
    private suspend fun decideTaskFailure(step: TaskStep, onFailure: FailureHandler): StepFlow {
        val action = onFailure(step.agentName, step.error ?: "Step failed.", false)
        return when (action) {
            FailureAction.SKIP -> {
                stateManager.skipTaskStep(step)
                StepFlow.CONTINUE
            }
            else -> StepFlow.STOP_FAILED
        }
    }

    private suspend fun stopTaskRunFailed(run: TaskRun) {
        taskRunRepository.getStepsOnce(run.id)
            .filter { it.status == StepStatus.PENDING }
            .forEach { stateManager.cancelTaskStep(it) }
        stateManager.finishTaskRun(run, RunStatus.FAILED, run.finalResult)
        eventLogger.log("Task run failed", run.goal)
    }

    private suspend fun cancelRemainingTaskSteps(runId: String) {
        taskRunRepository.getStepsOnce(runId)
            .filter { it.status == StepStatus.PENDING || it.status == StepStatus.RUNNING }
            .forEach { stateManager.cancelTaskStep(it) }
    }

    // ================= Workflow runs (Phase 6) =================

    suspend fun runWorkflow(
        runId: String,
        goal: String,
        onApproval: ToolApprovalHandler,
        onFailure: FailureHandler
    ) {
        val run = workflowRepository.getRunOnce(runId) ?: return
        var currentRun = stateManager.startWorkflowRun(run)
        val priorOutputs = mutableListOf<Pair<String, String>>()
        try {
            workflowRepository.getStepsOnce(runId)
                .filter { it.status == StepStatus.DONE && it.output != null }
                .forEach { priorOutputs.add(it.nodeLabel to it.output!!) }
            while (true) {
                val next = workflowRepository.getStepsOnce(runId)
                    .firstOrNull { it.status == StepStatus.PENDING || it.status == StepStatus.FAILED }
                    ?: break
                if (next.status == StepStatus.FAILED &&
                    next.attempts >= TaskExecutor.MAX_ATTEMPTS
                ) {
                    stopWorkflowRunFailed(currentRun)
                    return
                }
                when (runWorkflowStep(currentRun, next, goal, priorOutputs, onApproval, onFailure)) {
                    StepFlow.CONTINUE -> {
                        val done = workflowRepository.getStepsOnce(runId)
                            .firstOrNull { it.id == next.id }
                        if (done != null && done.status == StepStatus.DONE && done.output != null) {
                            priorOutputs.add(done.nodeLabel to done.output!!)
                        }
                    }
                    StepFlow.STOP_FAILED -> {
                        stopWorkflowRunFailed(currentRun)
                        return
                    }
                }
            }
            val finalSteps = workflowRepository.getStepsOnce(runId)
            val anyFailed = finalSteps.any { it.status == StepStatus.FAILED }
            val anySkipped = finalSteps.any { it.status == StepStatus.SKIPPED }
            val finalResult = collector.finalResult(priorOutputs.map { it.second })
            val status = when {
                anyFailed -> RunStatus.FAILED
                anySkipped -> RunStatus.PARTIAL
                else -> RunStatus.DONE
            }
            currentRun = stateManager.finishWorkflowRun(currentRun, status, finalResult)
            eventLogger.log("Workflow run finished", "${currentRun.workflowName} — ${status.displayName}")
        } catch (e: CancellationException) {
            cancelRemainingWorkflowSteps(runId)
            val latest = workflowRepository.getRunOnce(runId) ?: currentRun
            stateManager.finishWorkflowRun(latest, RunStatus.CANCELLED, latest.finalResult)
            eventLogger.log("Workflow run cancelled", currentRun.workflowName)
            throw e
        }
    }

    /** Resuming a FAILED workflow run continues from the first unfinished node. */
    suspend fun resumeWorkflow(
        runId: String,
        goal: String,
        onApproval: ToolApprovalHandler,
        onFailure: FailureHandler
    ) = runWorkflow(runId, goal, onApproval, onFailure)

    private suspend fun runWorkflowStep(
        run: WorkflowRun,
        step: WorkflowStep,
        goal: String,
        priorOutputs: MutableList<Pair<String, String>>,
        onApproval: ToolApprovalHandler,
        onFailure: FailureHandler
    ): StepFlow {
        when (step.nodeType) {
            NodeType.TRIGGER -> {
                val started = stateManager.startWorkflowStep(step)
                stateManager.completeWorkflowStep(started, goal)
                return StepFlow.CONTINUE
            }
            NodeType.OUTPUT -> {
                val started = stateManager.startWorkflowStep(step)
                val result = collector.finalResult(priorOutputs.map { it.second })
                    ?: "No agent step produced a result yet."
                stateManager.completeWorkflowStep(started, result)
                return StepFlow.CONTINUE
            }
            else -> {
                // Agent node — handled below.
            }
        }
        val agentId = step.agentId
        if (agentId == null) {
            var current = stateManager.startWorkflowStep(step)
            current = stateManager.failWorkflowStep(
                current,
                "No agent assigned to “${step.nodeLabel}”. Assign an agent in the builder, then retry."
            )
            return decideWorkflowFailure(current, onFailure)
        }
        val agent = agentRepository.getAgent(agentId)
        if (agent == null) {
            var current = stateManager.startWorkflowStep(step)
            current = stateManager.failWorkflowStep(
                current,
                "The agent assigned to “${step.nodeLabel}” no longer exists."
            )
            return decideWorkflowFailure(current, onFailure)
        }
        return runAgentWorkflowStep(
            run,
            step.copy(agentName = agent.name),
            agent,
            goal,
            priorOutputs,
            onApproval,
            onFailure
        )
    }

    private suspend fun runAgentWorkflowStep(
        run: WorkflowRun,
        step: WorkflowStep,
        agent: Agent,
        goal: String,
        priorOutputs: MutableList<Pair<String, String>>,
        onApproval: ToolApprovalHandler,
        onFailure: FailureHandler
    ): StepFlow {
        var current = stateManager.startWorkflowStep(step)
        val selection = selector.select(agent)
        if (selection is SelectionResult.NotReady) {
            current = stateManager.failWorkflowStep(current, selection.message)
            return decideWorkflowFailure(current, onFailure)
        }
        val provider = (selection as SelectionResult.Ready).provider
        var approvalAsked = false
        var autoRetried = false
        while (true) {
            if (!approvalAsked && agent.tools.isNotEmpty()) {
                approvalAsked = true
                val allowed = onApproval(
                    ToolApprovalRequest(agent.name, agent.tools, step.nodeLabel)
                )
                current = stateManager.noteWorkflowStepTools(current, agent.tools, denied = !allowed)
            }
            val input = collector.buildInput(goal, priorOutputs)
            current = stateManager.noteWorkflowStepAttempt(current, input)
            when (val outcome = executor.execute(agent, input, provider)) {
                is StepOutcome.Success -> {
                    stateManager.completeWorkflowStep(current, outcome.output)
                    return StepFlow.CONTINUE
                }
                is StepOutcome.Failure -> {
                    if (outcome.transient && !autoRetried) {
                        autoRetried = true
                        continue
                    }
                    current = stateManager.failWorkflowStep(current, outcome.error)
                    val canRetry = current.attempts < TaskExecutor.MAX_ATTEMPTS
                    val action = onFailure(current.nodeLabel, outcome.error, canRetry)
                    when (action) {
                        FailureAction.RETRY -> {
                            if (!canRetry) return StepFlow.STOP_FAILED
                            current = stateManager.startWorkflowStep(current)
                        }
                        FailureAction.SKIP -> {
                            stateManager.skipWorkflowStep(current)
                            return StepFlow.CONTINUE
                        }
                        FailureAction.STOP -> return StepFlow.STOP_FAILED
                    }
                }
            }
        }
    }

    private suspend fun decideWorkflowFailure(
        step: WorkflowStep,
        onFailure: FailureHandler
    ): StepFlow {
        val action = onFailure(step.nodeLabel, step.error ?: "Step failed.", false)
        return when (action) {
            FailureAction.SKIP -> {
                stateManager.skipWorkflowStep(step)
                StepFlow.CONTINUE
            }
            else -> StepFlow.STOP_FAILED
        }
    }

    private suspend fun stopWorkflowRunFailed(run: WorkflowRun) {
        workflowRepository.getStepsOnce(run.id)
            .filter { it.status == StepStatus.PENDING }
            .forEach { stateManager.cancelWorkflowStep(it) }
        stateManager.finishWorkflowRun(run, RunStatus.FAILED, run.finalResult)
        eventLogger.log("Workflow run failed", run.workflowName)
    }

    private suspend fun cancelRemainingWorkflowSteps(runId: String) {
        workflowRepository.getStepsOnce(runId)
            .filter { it.status == StepStatus.PENDING || it.status == StepStatus.RUNNING }
            .forEach { stateManager.cancelWorkflowStep(it) }
    }
}
