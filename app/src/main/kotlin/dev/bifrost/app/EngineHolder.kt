package dev.bifrost.app

import dev.bifrost.core.EngineException
import dev.bifrost.core.EngineKind
import dev.bifrost.core.TextEngine
import dev.bifrost.core.TextRequest
import dev.bifrost.core.TextService
import dev.bifrost.core.createEngine

class EngineHolder : AutoCloseable {
    private var kind: EngineKind? = null
    private var engine: TextEngine? = null

    @Synchronized
    fun engine(wanted: EngineKind): TextEngine {
        val current = engine
        if (current != null && kind == wanted) return current
        current?.close()
        return createEngine(wanted).also {
            engine = it
            kind = wanted
        }
    }

    fun warmUp(wanted: EngineKind) {
        try {
            engine(wanted).warmUp()
        } catch (failure: EngineException) {
            System.err.println(failure.message)
        }
    }

    suspend fun run(wanted: EngineKind, request: TextRequest): String = TextService(engine(wanted)).run(request)

    @Synchronized
    override fun close() {
        engine?.close()
        engine = null
        kind = null
    }
}
