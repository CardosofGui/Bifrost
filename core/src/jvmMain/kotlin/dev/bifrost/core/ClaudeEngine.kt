package dev.bifrost.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.nio.file.Path
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class ClaudeEngine(
    private val executable: Path,
    private val model: String = ClaudeModel.HAIKU.id,
    private val timeout: Duration = 30.seconds,
) : TextEngine {
    private var spare: Process? = null
    private var closed = false

    @Synchronized
    override fun warmUp() {
        if (closed || spare?.isAlive == true) return
        spare = start()
    }

    override suspend fun complete(prompt: EnginePrompt): String {
        try {
            val warm = takeSpare()
            val answer = warm?.let { ask(it, prompt) } ?: ask(start(), prompt)
            return answer ?: throw EngineException(EngineFailure.EMPTY_RESPONSE)
        } finally {
            warmUp()
        }
    }

    @Synchronized
    override fun coolDown() {
        spare?.kill()
        spare = null
    }

    @Synchronized
    override fun close() {
        closed = true
        coolDown()
    }

    @Synchronized
    private fun takeSpare(): Process? = spare?.takeIf(Process::isAlive).also { spare = null }

    private suspend fun ask(process: Process, prompt: EnginePrompt): String? = process.exchange(timeout) {
        try {
            it.outputWriter(Charsets.UTF_8).apply {
                write(userMessage(prompt.user))
                newLine()
                flush()
            }
            it.inputReader(Charsets.UTF_8).lineSequence().mapNotNull(::parseResult).firstOrNull()
        } catch (_: IOException) {
            null
        }
    }

    private fun parseResult(line: String): String? {
        val event = runCatching { Json.parseToJsonElement(line) }.getOrNull() as? JsonObject ?: return null
        if (event.text("type") != "result") return null
        val result = event.text("result").orEmpty()
        if (event.text("is_error") == "true") throw cliFailure(result)
        return result
    }

    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.content

    private fun userMessage(content: String) = buildJsonObject {
        put("type", "user")
        putJsonObject("message") {
            put("role", "user")
            put("content", content)
        }
    }.toString()

    private fun start(): Process = startCli(
        listOf(
            executable.toString(), "-p", "--model", model,
            "--system-prompt", PromptBuilder.SYSTEM,
            "--tools", "", "--strict-mcp-config", "--setting-sources", "",
            "--no-session-persistence", "--disable-slash-commands",
            "--input-format", "stream-json", "--output-format", "stream-json", "--verbose",
        ),
    ).also { it.errorStream.discardInBackground() }
}
