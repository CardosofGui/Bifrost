package dev.bifrost.core

enum class EngineFailure(val message: String) {
    NOT_INSTALLED("CLI não encontrada neste computador"),
    NOT_LOGGED_IN("Faça login na CLI pelo Terminal"),
    TIMED_OUT("A CLI demorou demais para responder"),
    EMPTY_RESPONSE("A CLI não devolveu texto"),
    NOT_TRANSLATED("O agente devolveu o texto sem traduzir. Tente de novo"),
    TEXT_TOO_LONG("O texto selecionado é longo demais"),
    FAILED("A CLI encontrou um erro"),
}

class EngineException(val failure: EngineFailure, detail: String? = null) :
    Exception(listOfNotNull(failure.message, detail?.takeIf(String::isNotBlank)).joinToString(": "))

data class EnginePrompt(val system: String, val user: String)

interface TextEngine : AutoCloseable {
    fun warmUp()
    fun coolDown() = Unit
    suspend fun complete(prompt: EnginePrompt): String
}
