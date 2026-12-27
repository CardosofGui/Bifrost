package dev.bifrost.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.file.Path
import kotlin.time.Duration

private val backslashesBeforeQuote = Regex("""(\\*)"""")
private val trailingBackslashes = Regex("""(\\+)$""")

internal fun quoteForWindows(argument: String): String {
    if (argument.isNotEmpty() && argument.none { it.isWhitespace() || it == '"' }) return argument
    val escaped = argument.replace(backslashesBeforeQuote, """$1$1\\"""").replace(trailingBackslashes, "$1$1")
    return "\"$escaped\""
}

internal fun startCli(command: List<String>): Process = ProcessBuilder(if (isWindows) command.map(::quoteForWindows) else command)
    .directory(File(System.getProperty("java.io.tmpdir")))
    .apply {
        val binaries = Path.of(command.first()).toAbsolutePath().parent
        val extra = if (isWindows) emptyList() else listOf("/opt/homebrew/bin")
        val name = environment().keys.firstOrNull { it.equals("PATH", ignoreCase = true) } ?: "PATH"
        environment()[name] = (listOf(binaries.toString()) + extra + System.getenv("PATH").orEmpty()).joinToString(File.pathSeparator)
    }
    .start()

internal fun Process.kill() {
    descendants().forEach(ProcessHandle::destroyForcibly)
    destroyForcibly()
}

internal suspend fun <T> Process.exchange(timeout: Duration, block: suspend CoroutineScope.(Process) -> T): T = try {
    withTimeout(timeout) {
        coroutineScope {
            val work = async(Dispatchers.IO) { block(this@exchange) }
            try {
                work.await()
            } finally {
                kill()
            }
        }
    }
} catch (_: TimeoutCancellationException) {
    throw EngineException(EngineFailure.TIMED_OUT)
}

private val loginPattern = Regex("""log ?in|not authenticated|unauthorized|\b401\b|invalid api key|oauth""", RegexOption.IGNORE_CASE)

private val modelPattern = Regex("""\bmodel\b.*(not supported|not exist|not have access|not found|not available)""", RegexOption.IGNORE_CASE)

internal fun cliFailure(detail: String): EngineException {
    val summary = detail.lineSequence().map(String::trim).lastOrNull(String::isNotEmpty).orEmpty().take(160)
    return when {
        modelPattern.containsMatchIn(summary) -> EngineException(EngineFailure.MODEL_UNAVAILABLE)
        loginPattern.containsMatchIn(detail) -> EngineException(EngineFailure.NOT_LOGGED_IN)
        else -> EngineException(EngineFailure.FAILED, summary)
    }
}
