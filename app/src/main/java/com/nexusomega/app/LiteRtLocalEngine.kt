package com.nexusomega.app

import android.app.ActivityManager
import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.ConversationConfig

/**
 * LiteRT-LM adapter. All load/generate/close calls are made by MainActivity's
 * single background executor, never on the UI thread.
 */
class LiteRtLocalEngine(private val context: Context) : LocalAiEngine {
    @Volatile private var engine: Engine? = null
    @Volatile private var outputTokenLimit: Int = 256

    @Synchronized
    fun load(modelPath: String): Boolean {
        if (engine != null) return true
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memory)
        if (memory.lowMemory || memory.availMem < 900L * 1024L * 1024L) return false
        val contextLimit = if (memory.availMem < 1400L * 1024L * 1024L) 1024 else 2048
        outputTokenLimit = if (contextLimit == 1024) 256 else 512

        val gpuCandidate = Engine(
            EngineConfig(
                modelPath = modelPath,
                backend = Backend.GPU(),
                maxNumTokens = contextLimit,
                cacheDir = context.cacheDir.absolutePath
            )
        )
        try {
            gpuCandidate.initialize()
            engine = gpuCandidate
            return true
        } catch (_: Exception) {
            try { gpuCandidate.close() } catch (_: Exception) { }
            // Do not attempt a memory-heavy CPU fallback unless Android reports
            // substantial free memory. The target phone has only 3 GB total RAM.
        }

        activityManager.getMemoryInfo(memory)
        if (memory.lowMemory || memory.availMem < 1400L * 1024L * 1024L) return false

        val cpuCandidate = Engine(
            EngineConfig(
                modelPath = modelPath,
                backend = Backend.CPU(),
                maxNumTokens = contextLimit,
                cacheDir = context.cacheDir.absolutePath
            )
        )
        return try {
            cpuCandidate.initialize()
            engine = cpuCandidate
            true
        } catch (_: Exception) {
            try { cpuCandidate.close() } catch (_: Exception) { }
            false
        }
    }

    override fun isReady(): Boolean = engine != null

    override fun generate(prompt: String): LocalInferenceResult {
        val active = engine ?: return LocalInferenceResult.Unavailable("Local model is not loaded.")
        return try {
            val answer = active.createConversation(ConversationConfig(maxOutputToken = outputTokenLimit)).use { conversation ->
                conversation.sendMessage(Message.user(prompt)).toString()
            }
            if (answer.isBlank()) LocalInferenceResult.Failure("The local model returned an empty response.")
            else LocalInferenceResult.Success(answer)
        } catch (_: Exception) {
            LocalInferenceResult.Failure("Local inference failed. Try cloud mode or reload the model.")
        }
    }

    @Synchronized
    fun close() {
        val active = engine
        engine = null
        try { active?.close() } catch (_: Exception) { }
    }
}
