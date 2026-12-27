package dev.bifrost.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

@Serializable
private data class CodexCatalog(val models: List<CodexModel> = emptyList())

@Serializable
private data class CodexModel(
    val slug: String,
    @SerialName("display_name") val name: String? = null,
    val visibility: String? = null,
)

private val catalogJson = Json { ignoreUnknownKeys = true }

suspend fun codexModels(locator: ExecutableLocator = ExecutableLocator()): List<CliModel> {
    val executable = locator.find(EngineConfig.Codex.command) ?: throw EngineException(EngineFailure.NOT_INSTALLED, EngineKind.CODEX.label)
    return try {
        startCli(listOf(executable.toString(), "debug", "models")).exchange(15.seconds) { process ->
            process.errorStream.discardInBackground()
            process.outputStream.close()
            parseCodexModels(process.inputReader(Charsets.UTF_8).readText())
        }
    } catch (failure: IOException) {
        throw EngineException(EngineFailure.FAILED, failure.message)
    }
}

internal fun parseCodexModels(output: String): List<CliModel> = try {
    catalogJson.decodeFromString<CodexCatalog>(output).models
        .filter { it.visibility == "list" && isValidModel(it.slug) }
        .map { CliModel(it.slug, it.name ?: it.slug) }
} catch (_: SerializationException) {
    emptyList()
}
