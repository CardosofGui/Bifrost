package dev.bifrost.core

import kotlinx.serialization.Serializable

enum class BuiltInAction(val label: String, val summary: String, val instructions: String) {
    PROFESSIONAL("Mais profissional", "Ajusta o tom para o trabalho.", "Reescreva em tom profissional e cordial. Preserve o sentido e os fatos do texto."),
    CLEARER("Mais claro", "Organiza a explicação.", "Organize as ideias em ordem lógica. Use frases diretas e explique termos difíceis sem acrescentar informações."),
    SHORTER("Mais curto", "Remove repetições e excessos.", "Encurte o texto sem perder a ideia central. Remova repetições e palavras desnecessárias. Preserve o tom do texto original."),
    GRAMMAR("Corrigir gramática", "Revisa ortografia e pontuação.", "Corrija ortografia, gramática e pontuação. Preserve o estilo e o sentido original.");

    fun original() = TextAction(name, label, instructions, visible = this != GRAMMAR, builtIn = this)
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
        get() = builtIn != null && (name != builtIn.label || instructions != builtIn.instructions)

    val summary: String
        get() = if (builtIn != null && !isModified) builtIn.summary else instructions.lineSequence().first()
}
