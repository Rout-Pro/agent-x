package com.gyan.agentx.agents.orchestration

import com.gyan.agentx.ai.AiException
import com.gyan.agentx.ai.AiProvider
import com.gyan.agentx.ai.AiRequest
import com.gyan.agentx.domain.model.Agent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

/** One step outcome. */
sealed class StepOutcome {
    data class Success(val output: String) : StepOutcome()
    data class Failure(val error: String, val transient: Boolean) : StepOutcome()
}

/** Runs one agent step: a real provider call with a 120s timeout. */
class TaskExecutor @Inject constructor(
    private val errorHandler: ErrorHandler
) {

    companion object {
        /** Per-step timeout: the provider call is cancelled after 120 seconds. */
        const val STEP_TIMEOUT_MS = 120_000L

        /** 1 try + 2 retries. */
        const val MAX_ATTEMPTS = 3
    }

    suspend fun execute(agent: Agent, input: String, provider: AiProvider): StepOutcome {
        return try {
            val response = withTimeout(STEP_TIMEOUT_MS) {
                provider.generate(
                    AiRequest(
                        prompt = input,
                        modelId = agent.modelId,
                        systemPrompt = agent.instructions.ifBlank { null }
                    )
                )
            }
            StepOutcome.Success(response.text)
        } catch (e: TimeoutCancellationException) {
            StepOutcome.Failure(errorHandler.timeoutMessage(), transient = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            StepOutcome.Failure(
                e.message ?: "Provider error. Try again.",
                transient = errorHandler.isTransient(e)
            )
        } catch (e: Exception) {
            StepOutcome.Failure("Something went wrong. Try again.", transient = false)
        }
    }
}
