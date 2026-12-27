package dev.bifrost.core

import kotlinx.coroutines.async
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal fun InputStream.discardInBackground() {
    thread(isDaemon = true, name = "bifrost-cli-stderr") {
        try {
            transferTo(OutputStream.nullOutputStream())
        } catch (_: IOException) {
            return@thread
        }
    }
}

private val ansiCodes = Regex("\u001B\\[[0-9;?]*[ -/]*[@-~]")
private val reasoningBlock = Regex("^\\s*<think>.*?</think>", RegexOption.DOT_MATCHES_ALL)

internal fun String.withoutReasoning() = replace(reasoningBlock, "")

class OneShotCliEngine(
    private val command: List<String>,
    private val timeout: Duration = 60.seconds,
) : TextEngine {
    override fun warmUp() = Unit

    override fun close() = Unit

    override suspend fun complete(prompt: EnginePrompt): String {
        val message = "${prompt.system}\n\n${prompt.user}"
        val readsInput = command.none { PROMPT_PLACEHOLDER in it }
        return startCli(command.map { it.replace(PROMPT_PLACEHOLDER, message) }).exchange(timeout) { process ->
            val errors = async { process.errorReader(Charsets.UTF_8).readText() }
            try {
                process.outputWriter(Charsets.UTF_8).use { if (readsInput) it.write(message) }
            } catch (_: IOException) {
                throw cliFailure(errors.await())
            }
            val answer = process.inputReader(Charsets.UTF_8).readText()
            if (process.waitFor() != 0) throw cliFailure(errors.await())
            answer.replace(ansiCodes, "").withoutReasoning()
        }
    }
}
