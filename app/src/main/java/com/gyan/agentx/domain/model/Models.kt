package com.gyan.agentx.domain.model

/** Everything DataStore holds for the app, in one snapshot. */
data class AppSettings(
    val onboardingDone: Boolean = false,
    val guestMode: Boolean = false,
    val userName: String = "",
    val themeMode: String = "black", // black | dark
    val notificationsEnabled: Boolean = true,
    val selectedModelId: String = "gemini-2.0-flash",
    val integrationToggles: Map<String, Boolean> = emptyMap(),
    val knowledgeDocs: List<String> = emptyList()
)

enum class ProviderType {
    GEMINI, OPENAI_COMPATIBLE, LOCAL
}

enum class ModelStatus {
    /** Model metadata is known; the provider is not connected yet (Phase 3). */
    NOT_CONNECTED,
    AVAILABLE,
    COMING_SOON
}

/** An AI model entry in the catalog. Metadata only — no credentials, no calls. */
data class AiModel(
    val id: String,
    val name: String,
    val provider: ProviderType,
    val description: String,
    val isFreeTier: Boolean,
    val contextWindow: String,
    val status: ModelStatus = ModelStatus.NOT_CONNECTED
)

enum class AgentRole(val displayName: String) {
    RESEARCHER("Researcher"),
    ANALYST("Analyst"),
    WRITER("Writer"),
    CODER("Coder"),
    ASSISTANT("Assistant"),
    CUSTOM("Custom")
}

/** An agent configuration. Stored in Room from Phase 2. */
data class Agent(
    val id: String,
    val name: String,
    val role: AgentRole,
    val instructions: String,
    val modelId: String,
    val tools: List<String>,
    val knowledgeAccess: List<String> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long = createdAt
)

enum class ChatRole {
    USER, AGENT
}

/** One chat message in an agent's history. Stored in Room from Phase 2; the Phase 4 Playground reads it. */
data class ChatMessage(
    val id: String,
    val agentId: String,
    val role: ChatRole,
    val content: String,
    val timestamp: Long
)

enum class TaskStatus(val displayName: String) {
    PENDING("Pending"),
    RUNNING("Running"),
    DONE("Done"),
    FAILED("Failed")
}

/** A task in the Task Center. Execution lands in Phase 5. */
data class TaskItem(
    val id: String,
    val title: String,
    val status: TaskStatus,
    val createdAt: Long
)

enum class NodeType(val displayName: String) {
    TRIGGER("Trigger"),
    RESEARCH("Research"),
    ANALYST("Analyst"),
    WRITER("Writer"),
    OUTPUT("Output")
}

/** One node on the Workflow Builder canvas (in-memory in Phase 1). */
data class WorkflowNode(
    val id: String,
    val type: NodeType,
    val label: String
)

/** A third-party integration card. Connection flows land in Phase 8. */
data class Integration(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val connectPhase: String
)

/** A knowledge-base document name stored locally (content indexing is a later phase). */
data class KnowledgeDocument(
    val name: String,
    val addedAt: Long
)

/** One real in-app event shown in Activity Logs. */
data class LogEvent(
    val id: String,
    val timestamp: Long,
    val action: String,
    val detail: String = ""
)

/** Dashboard counters. Agent count is real from Room (Phase 2); task/workflow counts stay 0 until their phases. */
data class DashboardStats(
    val agentCount: Int = 0,
    val taskCount: Int = 0,
    val workflowCount: Int = 0,
    val logCount: Int = 0
)
