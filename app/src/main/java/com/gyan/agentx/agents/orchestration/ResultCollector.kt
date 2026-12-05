package com.gyan.agentx.agents.orchestration

import javax.inject.Inject

/** Accumulates step outputs and builds the next step's input from them. */
class ResultCollector @Inject constructor() {

    /** Input for a step: the original goal plus every earlier step's real output. */
    fun buildInput(goal: String, priorOutputs: List<Pair<String, String>>): String {
        if (priorOutputs.isEmpty()) return goal
        val context = priorOutputs.joinToString("\n\n") { (label, output) ->
            "Result from $label:\n$output"
        }
        return "$goal\n\nPrevious steps produced:\n$context"
    }

    /** The final result is the last successful step's output, if any. */
    fun finalResult(outputs: List<String>): String? = outputs.lastOrNull()
}
