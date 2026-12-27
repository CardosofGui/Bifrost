package dev.bifrost.app

import dev.bifrost.app.platform.currentPlatform
import dev.bifrost.core.Language
import kotlin.test.Test
import kotlin.test.assertTrue

internal val informalSamples = mapOf(
    Language.PORTUGUESE to listOf(
        "Valeu demais!", "Fechou, te aviso", "Beleza, pode ser", "Blz, até mais", "Tá bom então", "Vc viu isso?",
        "Que horas é a reunião?", "Já subi o PR", "Vou ver aqui", "Pode mandar", "Obrigado", "Deu certo aqui",
        "na verdade não, os pixels não se adaptam", "Me liga quando puder", "Tudo certo por aí?", "Manda o link", "Boa tarde pessoal", "Não consigo agora",
    ),
    Language.SPANISH to listOf(
        "Dale, lo vemos mañana", "Vale, gracias", "Listo, te aviso", "¿Qué tal?", "Ya lo subí", "Muchas gracias", "No puedo ahora",
        "Mándame el enlace", "¿A qué hora es la reunión?", "Todo bien por aquí", "Claro que sí", "Hola, buenas tardes", "Te llamo luego", "Perfecto, entonces quedamos así",
    ),
    Language.ENGLISH to listOf("Sounds good", "Let me check", "See you tomorrow", "Can you send the link?", "I will do it later", "Looks great to me"),
)

class InformalLanguageTest {
    @Test
    fun recognizesInformalMessages() {
        val rules = listOf(Language.PORTUGUESE, Language.SPANISH)
        val platform = currentPlatform()
        val wrong = informalSamples.flatMap { (language, texts) ->
            texts.mapNotNull { text -> platform.detectLanguage(text, rules).takeIf { it != language }?.let { "$text=$it" } }
        }
        println("LANG erros=${wrong.size} de ${informalSamples.values.sumOf { it.size }}: $wrong")
        assertTrue(wrong.size <= 3, "$wrong")
    }
}
