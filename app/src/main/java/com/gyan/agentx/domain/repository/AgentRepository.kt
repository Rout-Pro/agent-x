package com.gyan.agentx.domain.repository

import com.gyan.agentx.domain.model.Agent
import kotlinx.coroutines.flow.Flow

/** Agent persistence, backed by Room from Phase 2. */
interface AgentRepository {
    /** All agents, most recently updated first. */
    val agents: Flow<List<Agent>>

    /** Live agent count (drives the Dashboard stat). */
    val agentCount: Flow<Int>

    /** One agent as a live flow (null when the id does not exist). */
    fun agentById(id: String): Flow<Agent?>

    /** One agent, one-shot (null when the id does not exist). */
    suspend fun getAgent(id: String): Agent?

    /** Stores a new agent; returns its id. */
    suspend fun create(agent: Agent): String

    /** Stores changes to an existing agent. */
    suspend fun update(agent: Agent)

    /** Deletes the agent (its chat history is cascade-deleted by Room). */
    suspend fun deleteById(id: String)

    /** Creates a copy named "<name> (Copy)" with a new id; returns the new id. */
    suspend fun duplicate(agent: Agent): String
}
