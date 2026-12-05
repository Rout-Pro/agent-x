package com.gyan.agentx.core.util

import com.gyan.agentx.data.repository.EventLogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records real in-app events (navigation, settings changes, form actions)
 * into the local activity log. Never logs secrets or credentials.
 */
@Singleton
class EventLogger @Inject constructor(
    private val repository: EventLogRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun log(action: String, detail: String = "") {
        scope.launch {
            runCatching { repository.log(action, detail) }
        }
    }
}
