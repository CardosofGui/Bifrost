package dev.bifrost.app

import dev.bifrost.app.panel.panelTop
import dev.bifrost.app.platform.PlatformLabels
import dev.bifrost.app.platform.windows.Bounds
import dev.bifrost.app.platform.windows.ClickTracker
import dev.bifrost.app.platform.windows.ScreenPoint
import dev.bifrost.app.platform.windows.choose
import dev.bifrost.app.platform.windows.logicalButtons
import dev.bifrost.app.platform.windows.toLogical
import dev.bifrost.app.platform.windows.unionOf
import dev.bifrost.core.Language
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlatformRulesTest {
    private val rules = listOf(Language.PORTUGUESE, Language.SPANISH)

    @Test
    fun labelsMatchEachSystem() {
        assertEquals("⌥ Espaço", PlatformLabels.MAC.shortcut)
        assertEquals("Ctrl + Alt + Espaço", PlatformLabels.WINDOWS.shortcut)
        assertEquals("Gerenciador de Credenciais", PlatformLabels.WINDOWS.secretStore)
    }

    @Test
    fun convertsPhysicalToLogical() {
        assertEquals(Bounds(2120.0, 100.0, 200.0, 20.0), toLogical(Bounds(2220.0, 150.0, 300.0, 30.0), 1920, 0, 1.5))
    }

    @Test
    fun panelOpensAboveTaskbar() {
        assertEquals(332, panelTop(Rectangle(0, 0, 1920, 1040), 700, atBottom = true))
        assertEquals(8, panelTop(Rectangle(0, 0, 1366, 600), 700, atBottom = true))
        assertEquals(38, panelTop(Rectangle(0, 30, 1440, 870), 700, atBottom = false))
    }

    @Test
    fun joinsSelectedLines() {
        assertEquals(Bounds(10.0, 20.0, 100.0, 45.0), unionOf(doubleArrayOf(50.0, 20.0, 60.0, 20.0, 10.0, 45.0, 40.0, 20.0)))
        assertNull(unionOf(doubleArrayOf()))
    }

    @Test
    fun distinguishesClickFromSelection() {
        val clicks = ClickTracker(500)
        clicks.press(ScreenPoint(10, 10), 1_000)
        assertFalse(clicks.selectedUntil(ScreenPoint(11, 11)))
        assertTrue(clicks.selectedUntil(ScreenPoint(60, 10)))
        clicks.press(ScreenPoint(10, 10), 1_300)
        assertTrue(clicks.selectedUntil(ScreenPoint(10, 10)))
        clicks.press(ScreenPoint(10, 10), 5_000)
        assertFalse(clicks.selectedUntil(ScreenPoint(10, 10)))
    }

    @Test
    fun followsSwappedMouseButtons() {
        assertEquals(0x1, logicalButtons(0x1, swapped = false))
        assertEquals(0x1, logicalButtons(0x4, swapped = true))
        assertEquals(0x8, logicalButtons(0x2, swapped = true))
        assertEquals(0x400, logicalButtons(0x400, swapped = true))
    }

    @Test
    fun ambiguousShortTextPrefersRuleLanguages() {
        assertEquals(Language.PORTUGUESE, choose(listOf(Language.ENGLISH), "Show, blz", rules))
        assertEquals(Language.PORTUGUESE, choose(listOf(Language.SPANISH), "Que horas é a reunião?", rules))
        assertEquals(Language.SPANISH, choose(listOf(Language.PORTUGUESE), "Hasta mañana", rules))
        assertEquals(Language.ENGLISH, choose(listOf(Language.ENGLISH), "Thanks", rules))
        assertEquals(Language.ENGLISH, choose(listOf(Language.ENGLISH, Language.SPANISH), "a".repeat(80), rules))
        assertNull(choose(emptyList(), "?", rules))
    }
}
