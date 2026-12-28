package dev.bifrost.app

import dev.bifrost.app.platform.Selection
import dev.bifrost.app.platform.currentPlatform
import dev.bifrost.app.overlay.OverlayWindow
import dev.bifrost.app.panel.PANEL_HEIGHT
import dev.bifrost.app.panel.PANEL_WIDTH
import dev.bifrost.app.panel.PanelController
import dev.bifrost.core.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.awt.Dimension
import java.awt.Window
import java.nio.file.Files
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RealWindowTest {
    private val enabled = System.getenv("BIFROST_WINDOWS") == "1"

    private val platform = currentPlatform()

    private fun onUi(action: () -> Unit) = SwingUtilities.invokeAndWait(action)

    @Test
    fun panelOpensAndCloses() {
        if (!enabled) return
        val directory = Files.createTempDirectory("bifrost-window")
        val store = SettingsStore(directory.resolve("settings.json"))
        lateinit var panel: PanelController
        onUi { panel = PanelController(CoroutineScope(Dispatchers.Default), store, platform, {}, {}) }
        val before = Window.getWindows().filter { it.isVisible }.toSet()
        onUi { panel.toggle(400) }
        Thread.sleep(1_500)
        val opened = Window.getWindows().filter { it.isVisible } - before
        assertEquals(listOf(Dimension(PANEL_WIDTH, PANEL_HEIGHT)), opened.map { it.size })
        println("panel at ${opened.first().location} focused=${opened.first().isFocused}")
        onUi { panel.close() }
        assertFalse(opened.first().isVisible)
        directory.toFile().deleteRecursively()
    }

    @Test
    fun overlayFollowsSelectionWithoutFocus() {
        if (!enabled) return
        lateinit var overlay: OverlayWindow
        onUi {
            overlay = OverlayWindow()
            overlay.preload()
            overlay.showAt(Selection("Oi", 1, 300.0, 300.0, 50.0, 20.0, editable = true))
        }
        Thread.sleep(500)
        assertTrue(overlay.window.isVisible)
        assertFalse(overlay.window.isFocused)
        assertEquals(300, overlay.window.x)
        onUi(overlay::hide)
    }

    @Test
    fun overlayTakesAndReturnsTheKeyboard() {
        if (!enabled) return
        lateinit var overlay: OverlayWindow
        lateinit var release: (Boolean) -> Unit
        onUi {
            overlay = OverlayWindow()
            platform.keepUnfocused(overlay.window)
            overlay.preload()
            overlay.showAt(Selection("Oi", 1, 300.0, 300.0, 50.0, 20.0, editable = true))
            release = platform.takeKeyboard(overlay.window)
        }
        Thread.sleep(1_000)
        println("EDITOR focused=${overlay.window.isFocused}")
        assertTrue(overlay.window.focusableWindowState)
        onUi { release(true) }
        assertFalse(overlay.window.focusableWindowState)
        onUi(overlay::hide)
    }

    @Test
    fun secretStoreSavesUpdatesAndDeletes() {
        if (!enabled) return
        val account = "https://bifrost-test.invalid"
        try {
            assertTrue(platform.saveApiKey(account, "primeira"))
            assertTrue(platform.saveApiKey(account, "segunda-ç"))
            assertEquals("segunda-ç", platform.apiKey(account))
        } finally {
            platform.deleteApiKey(account)
        }
        assertEquals(null, platform.apiKey(account))
    }
}
