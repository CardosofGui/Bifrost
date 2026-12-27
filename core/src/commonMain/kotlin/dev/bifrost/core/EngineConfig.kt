package dev.bifrost.core

import kotlinx.serialization.Serializable

enum class EngineKind(val label: String) {
    CLAUDE("Claude Code"),
    CODEX("Codex CLI"),
    CUSTOM_CLI("Outra CLI"),
    API("Agente por API"),
}

data class CliModel(val id: String, val label: String)

enum class ClaudeModel(val id: String, val label: String) {
    HAIKU("haiku", "Haiku"),
    SONNET("sonnet", "Sonnet"),
    OPUS("opus", "Opus"),
    FABLE("fable", "Fable"),
}

private val modelPattern = Regex("""[A-Za-z0-9][A-Za-z0-9._:/\[\]-]{0,99}""")

fun isValidModel(id: String): Boolean = modelPattern.matches(id)

@Serializable
data class CustomCli(val id: String, val name: String, val commandLine: String)

@Serializable
data class ApiConfig(val baseUrl: String = "", val model: String = "") {
    val endpoint: ApiEndpoint?
        get() = ApiEndpoint.parse(baseUrl)

    val isComplete: Boolean
        get() = endpoint != null && model.isNotBlank()
}

data class ApiEndpoint(val origin: String, val url: String, val isLocal: Boolean) {
    companion object {
        private val pattern = Regex("""^(https?)://(\[[0-9a-fA-F:]+]|[A-Za-z0-9.-]+)(:\d{1,5})?(/[^\s?#]*)?$""")
        private val localHosts = setOf("localhost", "127.0.0.1", "[::1]")

        fun parse(text: String): ApiEndpoint? {
            val match = pattern.matchEntire(text.trim()) ?: return null
            val (scheme, host, port, path) = match.destructured
            val isLocal = host.lowercase() in localHosts
            if (scheme == "http" && !isLocal) return null
            val origin = "$scheme://${host.lowercase()}$port"
            return ApiEndpoint(origin, origin + path.trimEnd('/'), isLocal)
        }
    }
}

sealed interface EngineConfig {
    data class BuiltIn(val command: String, val kind: EngineKind, val model: String = "") : EngineConfig
    data class Cli(val cli: CustomCli) : EngineConfig
    data class Api(val api: ApiConfig) : EngineConfig

    companion object {
        val Claude = BuiltIn("claude", EngineKind.CLAUDE, ClaudeModel.HAIKU.id)
        val Codex = BuiltIn("codex", EngineKind.CODEX)
    }
}

const val PROMPT_PLACEHOLDER = "{prompt}"

fun parseCommandLine(text: String): List<String>? {
    val words = mutableListOf<String>()
    var current: StringBuilder? = null
    var quote: Char? = null
    for (char in text.trim()) {
        val open = quote
        when {
            open != null && char == open -> quote = null
            open == null && (char == '"' || char == '\'') -> { quote = char; current = current ?: StringBuilder() }
            open == null && char.isWhitespace() -> { current?.let { words += it.toString() }; current = null }
            else -> current = (current ?: StringBuilder()).append(char)
        }
    }
    current?.let { words += it.toString() }
    return words.takeIf { quote == null && it.isNotEmpty() && it.first().isNotEmpty() }
}
