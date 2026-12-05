package com.gyan.agentx.domain.usecase

import com.gyan.agentx.data.repository.EventLogRepository
import com.gyan.agentx.domain.model.DashboardStats
import com.gyan.agentx.domain.repository.AgentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** Dashboard counters from real local state. Agent count is real from Room (Phase 2). */
class GetDashboardStatsUseCase @Inject constructor(
    private val eventLogRepository: EventLogRepository,
    private val agentRepository: AgentRepository
) {
    operator fun invoke(): Flow<DashboardStats> = combine(
        eventLogRepository.events,
        agentRepository.agentCount
    ) { events, agentCount ->
        DashboardStats(
            agentCount = agentCount,
            taskCount = 0, // Task execution lands in Phase 5
            workflowCount = 0, // Workflow execution lands in Phase 6
            logCount = events.size
        )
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
