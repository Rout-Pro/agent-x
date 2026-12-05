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
    val knowledgeDocs: List<String> = emptyList(),
    /** User-entered provider credentials (Phase 3). Never hardcoded, never logged. */
    val geminiApiKey: String = "",
    val openAiApiKey: String = "",
    val openAiBaseUrl: String = "https://api.openai.com/v1",
    /** Real per-day usage, from provider usageMetadata. Zeros until a real call. */
    val usageDate: String = "",
    val usageRequestsToday: Int = 0,
    val usagePromptTokensToday: Int = 0,
    val usageCompletionTokensToday: Int = 0,
    /** Last agent opened in the Chat Playground. */
    val lastAgentId: String = "",
    /** Local AI master switch (Phase 7). Off disables the on-device provider. */
    val localAiEnabled: Boolean = true,
    /** Supabase project + session (Phase 8). User-entered only; empty = not configured. */
    val supabaseUrl: String = "",
    val supabaseAnonKey: String = "",
    val supabaseAccessToken: String = "",
    val supabaseRefreshToken: String = "",
    val supabaseUserId: String = "",
    val supabaseEmail: String = "",
    /** Epoch millis of the last successful agent sync, 0 = never synced. */
    val supabaseLastSyncMillis: Long = 0L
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

/** Status of a multi-agent run (task or workflow). Stored in Room from Phase 5. */
enum class RunStatus(val displayName: String) {
    PENDING("Pending"),
    RUNNING("Running"),
    DONE("Done"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
    PARTIAL("Partially done")
}

/** Status of one step inside a run. */
enum class StepStatus(val displayName: String) {
    PENDING("Pending"),
    RUNNING("Running"),
    DONE("Done"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
    SKIPPED("Skipped")
}

/** One multi-agent task run. Stored in Room from Phase 5. */
data class TaskRun(
    val id: String,
    val goal: String,
    val agentIds: List<String>,
    val status: RunStatus,
    val finalResult: String?,
    val createdAt: Long,
    val finishedAt: Long?
)

/** One step of a task run — one agent's real provider call. */
data class TaskStep(
    val id: String,
    val taskRunId: String,
    val agentId: String,
    val agentName: String,
    val order: Int,
    val status: StepStatus,
    val input: String,
    val output: String?,
    val error: String?,
    val attempts: Int,
    val toolsRequested: List<String>,
    val toolsDenied: Boolean,
    val startedAt: Long?,
    val finishedAt: Long?
)

/** A tool-use approval prompt shown before an agent step runs. */
data class ToolApprovalRequest(
    val agentName: String,
    val tools: List<String>,
    val stepLabel: String
)

/** What the user chose when a step failed. */
enum class FailureAction {
    RETRY, SKIP, STOP
}

/** A paused run waiting for the user to decide on a failed step. */
data class FailureDecision(
    val stepLabel: String,
    val error: String,
    val canRetry: Boolean
)

enum class NodeType(val displayName: String) {
    TRIGGER("Trigger"),
    RESEARCH("Research"),
    ANALYST("Analyst"),
    WRITER("Writer"),
    OUTPUT("Output")
}

/** One saved workflow. Stored in Room from Phase 6. */
data class SavedWorkflow(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** One node of a saved workflow. Agent nodes carry the assigned agent id. */
data class SavedWorkflowNode(
    val id: String,
    val workflowId: String,
    val type: NodeType,
    val label: String,
    val agentId: String?,
    val order: Int
)

/** One execution of a saved workflow. Stored in Room from Phase 6. */
data class WorkflowRun(
    val id: String,
    val workflowId: String,
    val workflowName: String,
    /** The goal the user entered for this run (also the Trigger node's output). */
    val goal: String,
    val status: RunStatus,
    val finalResult: String?,
    val createdAt: Long,
    val finishedAt: Long?
)

/** One node execution inside a workflow run. */
data class WorkflowStep(
    val id: String,
    val workflowRunId: String,
    val nodeId: String,
    val nodeType: NodeType,
    val nodeLabel: String,
    val agentId: String?,
    val agentName: String?,
    val order: Int,
    val status: StepStatus,
    val input: String,
    val output: String?,
    val error: String?,
    val attempts: Int,
    val toolsRequested: List<String>,
    val toolsDenied: Boolean,
    val startedAt: Long?,
    val finishedAt: Long?
)

/** One downloadable on-device GGUF model. Metadata only — the file downloads
 * on demand, never automatically. URLs are verified against Hugging Face. */
data class LocalModel(
    val id: String,
    val displayName: String,
    val fileName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    /** Minimum total device RAM to download and use this model. */
    val minTotalRamBytes: Long,
    /** RAM the model needs while loaded (weights + 2048-token KV cache), approximate. */
    val estimatedLoadRamBytes: Long,
    val license: String,
    val description: String,
    val contextWindow: String
)

enum class LocalDownloadStatus {
    NOT_DOWNLOADED, DOWNLOADING, PAUSED, DOWNLOADED, FAILED
}

/** Live state of one local model: download progress + load state. */
data class LocalModelState(
    val modelId: String,
    val downloadStatus: LocalDownloadStatus = LocalDownloadStatus.NOT_DOWNLOADED,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val errorMessage: String? = null,
    val isLoaded: Boolean = false,
    /** Approximate RAM the loaded model is using, measured at load time. */
    val memoryUsedBytes: Long? = null
) {
    val progress: Float
        get() = if (totalBytes > 0) {
            (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/** One persisted local-model download record (DataStore, Phase 7). */
data class LocalDownloadRecord(
    val modelId: String,
    val status: LocalDownloadStatus,
    val bytesDownloaded: Long
)

/** Real device numbers for the local-AI compatibility checks. */
data class LocalDeviceInfo(
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val freeSpaceBytes: Long,
    val totalSpaceBytes: Long,
    val modelsUsedBytes: Long,
    val cpuCores: Int
)

/** A third-party integration card. Supabase is live; other connection flows land in later phases. */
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

/** Dashboard counters. Agent count is real from Room (Phase 2); task and
 * workflow counts are real from Room (Phases 5 and 6). */
data class DashboardStats(
    val agentCount: Int = 0,
    val taskCount: Int = 0,
    val workflowCount: Int = 0,
    val logCount: Int = 0
)
