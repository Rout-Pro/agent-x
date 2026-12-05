package com.gyan.agentx.agents.orchestration

import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.AgentRole
import javax.inject.Inject

/** Builds and validates the ordered agent chain for a task. */
class TaskPlanner @Inject constructor() {

    companion object {
        /** A task chains at most 5 agents. */
        const val MAX_STEPS = 5
    }

    /** Returns an error message when the plan is invalid, null when it is fine. */
    fun validate(goal: String, agents: List<Agent>): String? = when {
        goal.isBlank() -> "Describe the task first."
        agents.isEmpty() -> "Pick at least one agent for the chain."
        agents.size > MAX_STEPS -> "A task can chain at most $MAX_STEPS agents."
        else -> null
    }

    /** Suggested chain by role: Researcher, then Analyst, then Writer, then the rest. */
    fun suggestChain(agents: List<Agent>): List<Agent> {
        val priority = mapOf(
            AgentRole.RESEARCHER to 0,
            AgentRole.ANALYST to 1,
            AgentRole.WRITER to 2,
            AgentRole.CODER to 3,
            AgentRole.ASSISTANT to 4,
            AgentRole.CUSTOM to 5
        )
        return agents.sortedWith(
            compareBy<Agent> { priority[it.role] ?: 5 }.thenBy { it.name }
        ).take(MAX_STEPS)
    }
}
