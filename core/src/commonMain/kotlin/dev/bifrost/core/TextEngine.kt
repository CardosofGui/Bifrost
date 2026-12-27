package dev.bifrost.core

enum class EngineFailure(val message: String) {
    NOT_INSTALLED("CLI não encontrada neste computador"),
    NOT_LOGGED_IN("Faça login na CLI pelo Terminal"),
    UNSAFE_SCRIPT("Esta CLI passa por um script e não pode receber o texto com segurança"),
    INVALID_CONFIGURATION("Revise a configuração do agente"),
    KEY_REJECTED("A chave de API foi recusada"),
    MODEL_NOT_FOUND("Endereço ou modelo não encontrado"),
    MODEL_UNAVAILABLE("Este modelo não está disponível na sua CLI"),
    RATE_LIMITED("O limite de uso da API foi atingido"),
    UNREACHABLE("Não foi possível conectar ao endereço da API"),
    TIMED_OUT("O agente demorou demais para responder"),
    EMPTY_RESPONSE("O agente não devolveu texto"),
    NOT_TRANSLATED("O agente devolveu o texto sem traduzir. Tente de novo"),
    TEXT_TOO_LONG("O texto selecionado é longo demais"),
    FAILED("O agente encontrou um erro"),
}

class EngineException(val failure: EngineFailure, detail: String? = null) :
    Exception(listOfNotNull(failure.message, detail?.takeIf(String::isNotBlank)).joinToString(": "))

data class EnginePrompt(val system: String, val user: String)

interface TextEngine : AutoCloseable {
    fun warmUp()
    fun coolDown() = Unit
    suspend fun complete(prompt: EnginePrompt): String
}
