package com.gyan.agentx.agents.orchestration

import com.gyan.agentx.ai.AiException
import javax.inject.Inject

/** Classifies real provider failures so the engine retries only what can recover. */
class ErrorHandler @Inject constructor() {

    /**
     * Transient = worth one automatic retry: network failures, provider 5xx
     * trouble, and timeouts. Bad keys (401/400), quota (429) and unknown
     * models (404) are permanent — retrying them immediately cannot help.
     * Classification is based on the honest mapped messages from AiErrors.
     */
    fun isTransient(error: AiException): Boolean {
        val message = error.message ?: return false
        return message.startsWith("Network error") ||
            message.contains("having trouble right now")
    }

    fun timeoutMessage(): String =
        "Step timed out after 120 seconds. The provider took too long to reply."
}
