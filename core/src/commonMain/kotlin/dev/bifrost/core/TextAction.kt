package dev.bifrost.core

import kotlinx.serialization.Serializable

enum class BuiltInAction(val label: String, val instructions: String) {
    PROFESSIONAL("Mais profissional", "Reescreva em tom profissional e cordial. Preserve o sentido e os fatos do texto."),
    CLEARER("Mais claro", "Organize as ideias em ordem lógica. Use frases diretas e explique termos difíceis sem acrescentar informações."),
    SHORTER("Mais curto", "Encurte o texto sem perder a ideia central. Remova repetições e palavras desnecessárias. Preserve o tom do texto original."),
    GRAMMAR("Corrigir gramática", "Corrija ortografia, gramática e pontuação. Preserve o estilo e o sentido original.");

    fun original() = TextAction(name, label, instructions, builtIn = this)
}

@Serializable
data class TextAction(
    val id: String,
    val name: String,
    val instructions: String,
    val visible: Boolean = true,
    val builtIn: BuiltInAction? = null,
) {
    val isModified: Boolean
        get() = builtIn != null && copy(visible = true) != builtIn.original()
}
