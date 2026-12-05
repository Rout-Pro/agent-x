package com.gyan.agentx.domain.usecase

import com.gyan.agentx.data.repository.EventLogRepository
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.DashboardStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** Dashboard counters from real local state. Agents/tasks/workflows are 0 in Phase 1. */
class GetDashboardStatsUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val eventLogRepository: EventLogRepository
) {
    operator fun invoke(): Flow<DashboardStats> = combine(
        settingsRepository.settings,
        eventLogRepository.events
    ) { settings, events ->
        DashboardStats(
            agentCount = 0, // Room lands in Phase 2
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
