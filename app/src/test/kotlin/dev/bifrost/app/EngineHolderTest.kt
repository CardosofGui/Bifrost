package dev.bifrost.app

import dev.bifrost.core.EngineConfig
import dev.bifrost.core.EnginePrompt
import dev.bifrost.core.Language
import dev.bifrost.core.TextEngine
import dev.bifrost.core.TextRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

class EngineHolderTest {
    private class SlowEngine : TextEngine {
        val coolDowns = AtomicInteger()
        override fun warmUp() = Unit
        override fun coolDown() { coolDowns.incrementAndGet() }
        override fun close() = Unit
        override suspend fun complete(prompt: EnginePrompt): String {
            delay(400)
            return "Hola"
        }
    }

    @Test
    fun coolsDownOnlyWhenIdle() = runBlocking {
        val engine = SlowEngine()
        val holder = EngineHolder(CoroutineScope(Dispatchers.Default), { null }, 150.milliseconds) { engine }
        holder.run(EngineConfig.Claude, TextRequest.Translate("Oi", Language.PORTUGUESE, Language.SPANISH))
        assertEquals(0, engine.coolDowns.get())
        delay(400)
        assertEquals(1, engine.coolDowns.get())
        holder.close()
    }
}
