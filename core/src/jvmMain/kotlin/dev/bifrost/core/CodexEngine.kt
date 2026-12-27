package dev.bifrost.core

import kotlinx.coroutines.async
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Path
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

class CodexEngine(
    private val executable: Path,
    private val timeout: Duration = 60.seconds,
) : TextEngine {
    override fun warmUp() = Unit

    override fun close() = Unit

    override suspend fun complete(prompt: EnginePrompt): String = start().exchange(timeout) { process ->
        val errors = async { process.errorReader().readText() }
        try {
            process.outputWriter().use { it.write("${prompt.system}\n\n${prompt.user}") }
        } catch (_: IOException) {
            throw cliFailure(errors.await())
        }
        val answer = process.inputReader().readText()
        if (process.waitFor() != 0) throw cliFailure(errors.await())
        answer
    }

    private fun start(): Process = startCli(
        listOf(
            executable.toString(), "exec", "--ephemeral", "--skip-git-repo-check", "--ignore-user-config", "--ignore-rules",
            "--sandbox", "read-only", "-c", "model_reasoning_effort=low", "-",
        ),
    )
}

fun createEngine(kind: EngineKind, locator: ExecutableLocator = ExecutableLocator()): TextEngine {
    val executable = locator.find(kind.command) ?: throw EngineException(EngineFailure.NOT_INSTALLED, kind.label)
    return when (kind) {
        EngineKind.CLAUDE -> ClaudeEngine(executable)
        EngineKind.CODEX -> CodexEngine(executable)
    }
}
