package com.gyan.agentx.ai

import com.gyan.agentx.domain.model.LocalModel

/**
 * Local model catalog — real GGUF models with real Hugging Face download URLs.
 * Every URL below was verified to return HTTP 200 before it was added here;
 * never add a URL without verifying it first. All four models are Apache 2.0
 * licensed and public (no account or token needed to download).
 *
 * Sizes were read from the Hugging Face file metadata at catalog time:
 * SmolLM2 360M Q8_0 = 386,404,992 bytes; Qwen2.5 0.5B Q4_K_M = 491,400,032;
 * Qwen2.5 1.5B Q4_K_M = 1,117,320,736; Qwen2.5 3B Q4_K_M = 2,104,932,768.
 * Downloads never start automatically — only when the user taps Download.
 */
object LocalModelCatalog {

    private const val GB = 1024L * 1024L * 1024L
    private const val MB = 1024L * 1024L

    val models: List<LocalModel> = listOf(
        LocalModel(
            id = "smollm2-360m-q8",
            displayName = "SmolLM2 360M (Local, GGUF Q8)",
            fileName = "smollm2-360m-instruct-q8_0.gguf",
            downloadUrl = "https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct-GGUF/resolve/main/smollm2-360m-instruct-q8_0.gguf",
            sizeBytes = 386_404_992L,
            minTotalRamBytes = 3L * GB,
            estimatedLoadRamBytes = 700L * MB,
            license = "Apache 2.0",
            description = "Smallest on-device model. Fast on most phones; best for short answers.",
            contextWindow = "8K tokens"
        ),
        LocalModel(
            id = "qwen2.5-0.5b-q4",
            displayName = "Qwen 2.5 0.5B (Local, GGUF Q4)",
            fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            sizeBytes = 491_400_032L,
            minTotalRamBytes = 3L * GB,
            estimatedLoadRamBytes = 750L * MB,
            license = "Apache 2.0",
            description = "Tiny on-device model. Quick replies, small download.",
            contextWindow = "32K tokens"
        ),
        LocalModel(
            id = "qwen2.5-1.5b-q4",
            displayName = "Qwen 2.5 1.5B (Local, GGUF Q4)",
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            sizeBytes = 1_117_320_736L,
            minTotalRamBytes = 4L * GB,
            estimatedLoadRamBytes = 1600L * MB,
            license = "Apache 2.0",
            description = "Small on-device model with solid answers. Good balance of size and quality.",
            contextWindow = "32K tokens"
        ),
        LocalModel(
            id = "qwen2.5-3b-q4",
            displayName = "Qwen 2.5 3B (Local, GGUF Q4)",
            fileName = "qwen2.5-3b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
            sizeBytes = 2_104_932_768L,
            minTotalRamBytes = 6L * GB,
            estimatedLoadRamBytes = 2900L * MB,
            license = "Apache 2.0",
            description = "Most capable on-device model here. Needs a phone with 6 GB+ RAM.",
            contextWindow = "32K tokens"
        )
    )

    fun byId(id: String): LocalModel? = models.firstOrNull { it.id == id }

    /** Human-readable size: "469 MB" or "1.0 GB". */
    fun formatSize(bytes: Long): String = when {
        bytes >= GB -> "%.1f GB".format(bytes.toDouble() / GB)
        bytes >= MB -> "%.0f MB".format(bytes.toDouble() / MB)
        bytes >= 1024L -> "%.0f KB".format(bytes.toDouble() / 1024L)
        else -> "$bytes B"
    }

    /** "3 GB" style RAM label. */
    fun formatRam(bytes: Long): String = "%.0f GB".format(bytes.toDouble() / GB)
}
