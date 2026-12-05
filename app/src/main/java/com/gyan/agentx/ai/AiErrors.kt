package com.gyan.agentx.ai

import com.gyan.agentx.domain.model.ChatMessage
import com.gyan.agentx.domain.model.ChatRole

/**
 * Maps provider HTTP failures to honest, user-facing messages.
 * Never leaks key material or raw server internals.
 */
fun mapProviderError(
    code: Int,
    serverMessage: String?,
    invalidKeyCodes: Set<Int> = setOf(401)
): String {
    val detail = serverMessage?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        code in invalidKeyCodes ->
            "Your API key was rejected. Check the key in AI Model Settings and try again."
        code == 403 ->
            "Access denied by the provider. This key may not have access to the selected model."
        code == 404 ->
            "Model not found on this provider. Pick another model and try again."
        code == 429 ->
            "Free-tier limit reached. Wait a little and try again."
        code in 500..599 ->
            "The provider is having trouble right now. Try again in a moment."
        code == 400 ->
            "The request was rejected by the provider." +
                (detail?.let { " $it" } ?: " Check the model and try again.")
        else ->
            detail ?: "Provider error ($code). Try again."
    }
}

/**
 * One normalized turn for a provider request: a role and its text.
 * Consecutive messages with the same role are merged and leading assistant
 * turns are dropped, because Gemini requires the conversation to start with
 * a user turn and to alternate roles.
 */
data class NormalizedTurn(val role: String, val text: String)

/**
 * Normalizes chat history for providers: drops leading assistant turns,
 * merges consecutive turns with the same role, skips empty turns.
 * [userRole]/[assistantRole] are the provider's role names
 * ("user"/"model" for Gemini, "user"/"assistant" for OpenAI-compatible).
 */
fun normalizeHistory(
    history: List<ChatMessage>,
    userRole: String,
    assistantRole: String
): List<NormalizedTurn> {
    val turns = mutableListOf<NormalizedTurn>()
    for (message in history) {
        val text = message.content.trim()
        if (text.isEmpty()) continue
        val role = if (message.role == ChatRole.USER) userRole else assistantRole
        val last = turns.lastOrNull()
        if (last != null && last.role == role) {
            turns[turns.lastIndex] = last.copy(text = last.text + "\n" + text)
        } else {
            turns.add(NormalizedTurn(role, text))
        }
    }
    // The conversation must start with a user turn.
    while (turns.isNotEmpty() && turns.first().role != userRole) {
        turns.removeAt(0)
    }
    return turns
}
