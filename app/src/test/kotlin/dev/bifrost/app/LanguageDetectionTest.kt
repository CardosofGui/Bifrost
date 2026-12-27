package dev.bifrost.app

import dev.bifrost.app.platform.currentPlatform
import dev.bifrost.core.Language
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class LanguageDetectionTest {
    private val rules = listOf(Language.PORTUGUESE, Language.SPANISH)

    @Test
    fun detectsShortAndLongTexts() {
        val samples = mapOf(
            "Bom dia" to Language.PORTUGUESE,
            "Você já mexeu bastante lá nas funcionalidades" to Language.PORTUGUESE,
            "A gente alinha isso melhor" to Language.PORTUGUESE,
            "Buenos días" to Language.SPANISH,
            "¿Puedes enviarme el archivo antes de las 5?" to Language.SPANISH,
            "Can you review the presentation by tomorrow?" to Language.ENGLISH,
            "Thanks for the update" to Language.ENGLISH,
            "会議は明日です" to Language.JAPANESE,
        )
        assertEquals(samples, samples.mapValues { currentPlatform().detectLanguage(it.key, rules) })
    }

    @Test
    fun ambiguousSlangStaysWithinConfiguredRules() {
        assertContains(rules, currentPlatform().detectLanguage("Show, blz", rules))
    }
}
