package dev.bifrost.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsTest {
    private val slack = AppRef("com.tinyspeck.slackmacgap", "Slack")
    private val paseo = AppRef("sh.paseo.desktop", "Paseo")

    @Test
    fun defaultScopeWorksOnlyInChosenApps() {
        val settings = Settings().let { it.copy(scope = it.scope.withAllowed(slack, true)) }
        assertTrue(settings.isActiveIn(slack.bundleId))
        assertFalse(settings.isActiveIn(paseo.bundleId))
        assertFalse(settings.isActiveIn(""))
    }

    @Test
    fun exceptionModeBlocksOnlyListedApps() {
        val scope = AppScope(ScopeMode.ALL_EXCEPT_SELECTED).withAllowed(paseo, false)
        assertFalse(scope.allows(paseo.bundleId))
        assertTrue(scope.allows(slack.bundleId))
        assertTrue(scope.withAllowed(paseo, true).allows(paseo.bundleId))
    }

    @Test
    fun allowingTwiceKeepsOneEntryAndRemovingClearsIt() {
        val scope = AppScope().withAllowed(slack, true).withAllowed(slack, true)
        assertEquals(listOf(slack), scope.allowed)
        assertTrue(scope.withAllowed(slack, false).allowed.isEmpty())
    }

    @Test
    fun switchingModeKeepsBothLists() {
        val chosen = AppScope().withAllowed(slack, true)
        val exceptions = chosen.copy(mode = ScopeMode.ALL_EXCEPT_SELECTED).withAllowed(paseo, false)
        assertTrue(exceptions.allows(slack.bundleId))
        assertEquals(listOf(slack), exceptions.copy(mode = ScopeMode.ONLY_SELECTED).listed)
    }

    @Test
    fun disabledBifrostIsInactiveEverywhere() {
        assertFalse(Settings(enabled = false, scope = AppScope(ScopeMode.ALL_EXCEPT_SELECTED)).isActiveIn(slack.bundleId))
    }

    @Test
    fun newRuleReplacesSameSourceAndCanAddReverse() {
        val settings = Settings().withRule(TranslationRule(Language.PORTUGUESE, Language.ENGLISH), includeReverse = true)
        assertEquals(Language.ENGLISH, settings.targetFor(Language.PORTUGUESE))
        assertEquals(Language.PORTUGUESE, settings.targetFor(Language.ENGLISH))
        assertEquals(3, settings.rules.size)
        assertNull(settings.withoutRule(Language.ENGLISH).targetFor(Language.ENGLISH))
    }

    @Test
    fun ruleNeedsDifferentLanguages() {
        assertFailsWith<IllegalArgumentException> { TranslationRule(Language.SPANISH, Language.SPANISH) }
    }

    @Test
    fun editedBuiltInCanBeRestoredKeepingVisibility() {
        val original = BuiltInAction.SHORTER.original()
        val edited = Settings().withAction(original.copy(name = "Curtinho", visible = false))
        assertTrue(edited.actions.single { it.id == original.id }.isModified)
        val restored = edited.withRestoredAction(original.id).actions.single { it.id == original.id }
        assertEquals(original.copy(visible = false), restored)
        assertFalse(restored.isModified)
    }

    @Test
    fun onlyCustomActionsCanBeDeleted() {
        val custom = TextAction("topics", "Resumir em tópicos", "Resuma em até três tópicos.")
        val settings = Settings().withAction(custom)
        assertEquals(4, settings.withoutAction(custom.id).actions.size)
        assertEquals(5, settings.withoutAction(BuiltInAction.GRAMMAR.name).actions.size)
    }
}
