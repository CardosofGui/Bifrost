package dev.bifrost.app

import dev.bifrost.core.EngineConfig
import dev.bifrost.core.EngineException
import dev.bifrost.core.TextEngine
import dev.bifrost.core.TextRequest
import dev.bifrost.core.TextService
import dev.bifrost.core.createEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class EngineHolder(
    private val scope: CoroutineScope,
    private val apiKey: (String) -> String?,
    private val idleLimit: Duration = 10.minutes,
    private val create: (EngineConfig) -> TextEngine = { createEngine(it, apiKey) },
) : AutoCloseable {
    private var config: EngineConfig? = null
    private var engine: TextEngine? = null
    private var idleTimer: Job? = null

    fun warmUp(wanted: EngineConfig) {
        scope.launch(Dispatchers.IO) {
            try {
                engine(wanted).warmUp()
                restartIdleTimer()
            } catch (failure: EngineException) {
                System.err.println(failure.message)
            }
        }
    }

    suspend fun run(wanted: EngineConfig, request: TextRequest): String = try {
        cancelIdleTimer()
        TextService(engine(wanted)).run(request)
    } finally {
        restartIdleTimer()
    }

    @Synchronized
    override fun close() {
        idleTimer?.cancel()
        engine?.close()
        engine = null
        config = null
    }

    @Synchronized
    private fun engine(wanted: EngineConfig): TextEngine {
        val current = engine
        if (current != null && config == wanted) return current
        current?.close()
        return create(wanted).also {
            engine = it
            config = wanted
        }
    }

    @Synchronized
    private fun cancelIdleTimer() {
        idleTimer?.cancel()
    }

    @Synchronized
    private fun restartIdleTimer() {
        idleTimer?.cancel()
        idleTimer = scope.launch(Dispatchers.IO) {
            delay(idleLimit)
            coolDown()
        }
    }

    @Synchronized
    private fun coolDown() {
        engine?.coolDown()
    }
}
