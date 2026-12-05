package com.gyan.agentx.agents

/** Tool permission ids an agent may hold (stored as a Set<String> in Room). */
object AgentTools {
    const val WEB_SEARCH = "web_search"
    const val FILE_ACCESS = "file_access"
    const val CODE_EXECUTION = "code_execution"
    const val IMAGE_GENERATION = "image_generation"

    val ALL = listOf(WEB_SEARCH, FILE_ACCESS, CODE_EXECUTION, IMAGE_GENERATION)

    fun displayName(tool: String): String = when (tool) {
        WEB_SEARCH -> "Web search"
        FILE_ACCESS -> "File access"
        CODE_EXECUTION -> "Code execution"
        IMAGE_GENERATION -> "Image generation"
        else -> tool
    }

    /** Builds the tool list from the four form toggles. */
    fun fromToggles(
        webSearch: Boolean,
        fileAccess: Boolean,
        codeExecution: Boolean,
        imageGeneration: Boolean
    ): List<String> = buildList {
        if (webSearch) add(WEB_SEARCH)
        if (fileAccess) add(FILE_ACCESS)
        if (codeExecution) add(CODE_EXECUTION)
        if (imageGeneration) add(IMAGE_GENERATION)
    }
}
