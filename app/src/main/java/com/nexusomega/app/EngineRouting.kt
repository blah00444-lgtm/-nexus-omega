package com.nexusomega.app

/**
 * V2 engine contract. Implementations must report unavailable rather than pretending
 * to run inference when a model/runtime is not installed.
 */
enum class EngineMode { AUTO, LOCAL_ONLY, CLOUD_ONLY }

sealed class LocalInferenceResult {
    data class Success(val text: String) : LocalInferenceResult()
    data class Unavailable(val reason: String) : LocalInferenceResult()
    data class Failure(val reason: String) : LocalInferenceResult()
}

interface LocalAiEngine {
    fun isReady(): Boolean
    fun generate(prompt: String): LocalInferenceResult
}

/** Safe placeholder until a verified on-device runtime/model is integrated. */
class NotInstalledLocalEngine : LocalAiEngine {
    override fun isReady(): Boolean = false
    override fun generate(prompt: String): LocalInferenceResult =
        LocalInferenceResult.Unavailable("No compatible on-device model is installed yet.")
}

sealed class EngineRoute {
    data object TryLocalThenCloud : EngineRoute()
    data object LocalOnly : EngineRoute()
    data object CloudOnly : EngineRoute()
}

object EngineRouter {
    fun route(mode: EngineMode, cloudFallbackEnabled: Boolean): EngineRoute = when (mode) {
        EngineMode.LOCAL_ONLY -> EngineRoute.LocalOnly
        EngineMode.CLOUD_ONLY -> EngineRoute.CloudOnly
        EngineMode.AUTO -> if (cloudFallbackEnabled) EngineRoute.TryLocalThenCloud else EngineRoute.LocalOnly
    }
}
