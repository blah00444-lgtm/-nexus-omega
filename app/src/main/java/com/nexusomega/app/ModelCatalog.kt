package com.nexusomega.app

/**
 * Source-pinned LiteRT-LM model metadata.
 *
 * Only entries with a verified immutable artifact revision, byte count and SHA-256
 * may be marked downloadable. Keep the legacy Qwen2 entry as the safe fallback
 * until a replacement has passed device validation.
 */
data class ModelSpec(
    val id: String,
    val displayName: String,
    val fileName: String,
    val downloadUrl: String,
    val expectedBytes: Long,
    val sha256: String,
    val runtimeVersion: String,
    val isDefault: Boolean = false
) {
    fun isValid(): Boolean =
        id.isNotBlank() &&
        fileName.endsWith(".litertlm") &&
        downloadUrl.startsWith("https://") &&
        expectedBytes > 0L &&
        sha256.matches(Regex("^[a-fA-F0-9]{64}$"))
}

object ModelCatalog {
    const val DEFAULT_MODEL_ID = "qwen2-0.5b-instruct"

    // This is the already verified model used by V2. Keep its exact pinned URL,
    // size and digest unchanged while V2.1's replacement model is being validated.
    val models: List<ModelSpec> = listOf(
        ModelSpec(
            id = DEFAULT_MODEL_ID,
            displayName = "Qwen2 0.5B Instruct • Stable fallback",
            fileName = "Qwen2_0.5B_Instruct.litertlm",
            downloadUrl = "https://huggingface.co/litert-community/Qwen2-0.5B-Instruct/resolve/0e209e163e1bc302c19d0fb67101e6ca2cdd1fcb/Qwen2_0.5B_Instruct.litertlm",
            expectedBytes = 647377840L,
            sha256 = "0f01cc004b8eb62b92ba6be85ed05a248ba0d2f78af94c4949b313eccfb4c157",
            runtimeVersion = "0.16.1",
            isDefault = true
        )
    )

    fun byId(id: String?): ModelSpec =
        models.firstOrNull { it.id == id } ?: models.first { it.isDefault }

    fun indexOf(id: String?): Int = models.indexOfFirst { it.id == id }.let { if (it < 0) 0 else it }
}
