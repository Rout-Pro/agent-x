package com.gyan.agentx.data.repository

import com.gyan.agentx.data.local.EventLogStore
import com.gyan.agentx.domain.model.LogEvent
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Activity-log access used by ViewModels and the EventLogger. */
interface EventLogRepository {
    val events: Flow<List<LogEvent>>
    suspend fun log(action: String, detail: String = "")
    suspend fun clear()
}

@Singleton
class EventLogRepositoryImpl @Inject constructor(
    private val store: EventLogStore
) : EventLogRepository {
    override val events: Flow<List<LogEvent>> = store.events

    override suspend fun log(action: String, detail: String) {
        store.append(
            LogEvent(
                id = UUID.randomUUID().toString(),
                timestamp = System.currentTimeMillis(),
                action = action,
                detail = detail
            )
        )
    }

    override suspend fun clear() = store.clear()
}
