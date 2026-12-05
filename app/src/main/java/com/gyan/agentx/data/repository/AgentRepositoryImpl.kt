package com.gyan.agentx.data.repository

import com.gyan.agentx.database.AgentDao
import com.gyan.agentx.database.AgentEntity
import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.AgentRole
import com.gyan.agentx.domain.repository.AgentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private fun AgentEntity.toDomain(): Agent = Agent(
    id = id,
    name = name,
    role = runCatching { AgentRole.valueOf(role) }.getOrDefault(AgentRole.CUSTOM),
    instructions = instructions,
    modelId = modelId,
    tools = toolPermissions.toList().sorted(),
    knowledgeAccess = knowledgeAccess,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun Agent.toEntity(): AgentEntity = AgentEntity(
    id = id,
    name = name,
    role = role.name,
    instructions = instructions,
    modelId = modelId,
    toolPermissions = tools.toSet(),
    knowledgeAccess = knowledgeAccess,
    createdAt = createdAt,
    updatedAt = updatedAt
)

/** Room implementation of [AgentRepository]. */
@Singleton
class AgentRepositoryImpl @Inject constructor(
    private val dao: AgentDao
) : AgentRepository {

    override val agents: Flow<List<Agent>> =
        dao.getAll().map { list -> list.map { it.toDomain() } }

    override val agentCount: Flow<Int> = dao.count()

    override fun agentById(id: String): Flow<Agent?> =
        dao.getById(id).map { it?.toDomain() }

    override suspend fun getAgent(id: String): Agent? =
        dao.getByIdOnce(id)?.toDomain()

    override suspend fun create(agent: Agent): String {
        dao.insert(agent.toEntity())
        return agent.id
    }

    override suspend fun update(agent: Agent) {
        dao.update(agent.toEntity())
    }

    override suspend fun deleteById(id: String) {
        dao.deleteById(id)
    }

    override suspend fun duplicate(agent: Agent): String {
        val now = System.currentTimeMillis()
        val copy = agent.copy(
            id = UUID.randomUUID().toString(),
            name = "${agent.name} (Copy)",
            createdAt = now,
            updatedAt = now
        )
        dao.insert(copy.toEntity())
        return copy.id
    }
}
