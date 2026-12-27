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

internal fun startCli(command: List<String>): Process = ProcessBuilder(command)
    .directory(File(System.getProperty("java.io.tmpdir")))
    .apply {
        val binaries = Path.of(command.first()).toAbsolutePath().parent
        environment()["PATH"] = listOf(binaries.toString(), "/opt/homebrew/bin", System.getenv("PATH").orEmpty()).joinToString(":")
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

internal fun cliFailure(detail: String): EngineException {
    val summary = detail.lineSequence().map(String::trim).lastOrNull(String::isNotEmpty).orEmpty().take(160)
    return if (loginPattern.containsMatchIn(detail)) EngineException(EngineFailure.NOT_LOGGED_IN)
    else EngineException(EngineFailure.FAILED, summary)
}
