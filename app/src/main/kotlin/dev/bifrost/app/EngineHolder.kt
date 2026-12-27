package dev.bifrost.app

import dev.bifrost.core.EngineException
import dev.bifrost.core.EngineKind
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
    private val idleLimit: Duration = 10.minutes,
    private val create: (EngineKind) -> TextEngine = { createEngine(it) },
) : AutoCloseable {
    private var kind: EngineKind? = null
    private var engine: TextEngine? = null
    private var idleTimer: Job? = null

    fun warmUp(wanted: EngineKind) {
        scope.launch(Dispatchers.IO) {
            try {
                engine(wanted).warmUp()
                restartIdleTimer()
            } catch (failure: EngineException) {
                System.err.println(failure.message)
            }
        }
    }

    suspend fun run(wanted: EngineKind, request: TextRequest): String = try {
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
        kind = null
    }

    @Synchronized
    private fun engine(wanted: EngineKind): TextEngine {
        val current = engine
        if (current != null && kind == wanted) return current
        current?.close()
        return create(wanted).also {
            engine = it
            kind = wanted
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
