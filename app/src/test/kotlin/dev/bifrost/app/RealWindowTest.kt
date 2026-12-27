package dev.bifrost.app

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

    private fun onUi(action: () -> Unit) = SwingUtilities.invokeAndWait(action)

    @Test
    fun panelOpensAndCloses() {
        if (!enabled) return
        val directory = Files.createTempDirectory("bifrost-window")
        val store = SettingsStore(directory.resolve("settings.json"))
        lateinit var panel: PanelController
        onUi { panel = PanelController(CoroutineScope(Dispatchers.Default), store, {}, {}) }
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
    fun keychainStoresUpdatesAndDeletes() {
        if (!enabled) return
        val account = "https://bifrost-test.invalid"
        try {
            assertTrue(MacPlatform.saveApiKey(account, "primeira"))
            assertTrue(MacPlatform.saveApiKey(account, "segunda-ç"))
            assertEquals("segunda-ç", MacPlatform.apiKey(account))
        } finally {
            MacPlatform.deleteApiKey(account)
        }
        assertEquals(null, MacPlatform.apiKey(account))
    }
}
