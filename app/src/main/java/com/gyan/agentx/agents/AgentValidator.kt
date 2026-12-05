package com.gyan.agentx.agents

/** Pure validation for the Create Agent form. No side effects. */
object AgentValidator {

    data class ValidationResult(
        val isValid: Boolean,
        val nameError: String? = null,
        val instructionsError: String? = null
    )

    fun validate(name: String, instructions: String): ValidationResult {
        val nameError = when {
            name.isBlank() -> "Agent name is required."
            name.trim().length < 3 -> "Name must be at least 3 characters."
            name.trim().length > 40 -> "Name must be under 40 characters."
            else -> null
        }
        val instructionsError = when {
            instructions.isBlank() -> "Instructions are required — tell the agent what to do."
            instructions.trim().length < 10 -> "Instructions must be at least 10 characters."
            else -> null
        }
        return ValidationResult(
            isValid = nameError == null && instructionsError == null,
            nameError = nameError,
            instructionsError = instructionsError
        )
    }
}
