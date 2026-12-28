package dev.bifrost.app

import dev.bifrost.app.platform.Selection
import dev.bifrost.app.overlay.OfferContext
import dev.bifrost.app.overlay.Operation
import dev.bifrost.app.overlay.OverlayState
import dev.bifrost.app.overlay.toImprovementContext
import dev.bifrost.app.overlay.toTranslationContext
import dev.bifrost.core.BuiltInAction
import dev.bifrost.core.Language
import kotlin.test.Test
import kotlin.test.assertEquals

class TranslateResultTest {
    private val selection = Selection("oi vc pode ve isso", 1, 0.0, 0.0, 1.0, 1.0, editable = true)
    private val context = OfferContext(selection, Language.PORTUGUESE, Language.SPANISH)
    private val improved = OverlayState.Result(context, Operation.Improve(BuiltInAction.PROFESSIONAL.original()), "Olá, poderia verificar?")

    @Test
    fun translatesImprovedTextAndKeepsOriginalSelection() {
        val next = improved.toTranslationContext(Language.PORTUGUESE)
        assertEquals("Olá, poderia verificar?", next.text)
        assertEquals(selection, next.selection)
        assertEquals(Language.SPANISH, next.target)
        assertEquals(improved, next.previous)
    }

    @Test
    fun improvesTheTranslatedTextInItsOwnLanguage() {
        val translated = OverlayState.Result(context, Operation.Translate(Language.ENGLISH), "can u check this")
        val next = translated.toImprovementContext()
        assertEquals("can u check this", next.text)
        assertEquals(Language.ENGLISH, next.source)
        assertEquals(Language.PORTUGUESE, next.target)
        assertEquals(translated, next.previous)
        assertEquals(selection, next.selection)
    }

    @Test
    fun neverTranslatesIntoTheLanguageTheTextIsAlreadyIn() {
        val next = improved.toTranslationContext(Language.SPANISH)
        assertEquals(Language.SPANISH, next.source)
        assertEquals(Language.PORTUGUESE, next.target)
    }
}
