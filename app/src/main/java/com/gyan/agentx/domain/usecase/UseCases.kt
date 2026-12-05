package com.gyan.agentx.domain.usecase

import com.gyan.agentx.data.repository.EventLogRepository
import com.gyan.agentx.domain.model.DashboardStats
import com.gyan.agentx.domain.model.LogEvent
import com.gyan.agentx.domain.repository.AgentRepository
import com.gyan.agentx.domain.repository.TaskRunRepository
import com.gyan.agentx.domain.repository.WorkflowRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** Dashboard counters from real local state. All four counts are real from Room. */
class GetDashboardStatsUseCase @Inject constructor(
    private val eventLogRepository: EventLogRepository,
    private val agentRepository: AgentRepository,
    private val taskRunRepository: TaskRunRepository,
    private val workflowRepository: WorkflowRepository
) {
    @Suppress("UNCHECKED_CAST")
    operator fun invoke(): Flow<DashboardStats> {
        // Array form with explicit casts (the proven pattern from the
        // 10-flow combine fix): the typed combine overload cannot infer
        // four heterogeneous flows.
        val flows = arrayOf(
            eventLogRepository.events,
            agentRepository.agentCount,
            taskRunRepository.runCount,
            workflowRepository.workflowCount
        )
        return combine(*flows) { values ->
            DashboardStats(
                agentCount = values[1] as Int,
                taskCount = values[2] as Int,
                workflowCount = values[3] as Int,
                logCount = (values[0] as List<LogEvent>).size
            )
        }
    }
}

/** Thin use case so ViewModels log events through the domain layer. */
class LogEventUseCase @Inject constructor(
    private val eventLogRepository: EventLogRepository
) {
    suspend operator fun invoke(action: String, detail: String = "") {
        eventLogRepository.log(action, detail)
    }
}
