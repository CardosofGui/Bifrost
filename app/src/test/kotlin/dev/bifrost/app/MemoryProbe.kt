package dev.bifrost.app

import dev.bifrost.app.platform.Selection
import dev.bifrost.app.platform.currentPlatform
import dev.bifrost.app.overlay.OfferContext
import dev.bifrost.app.overlay.OverlayContent
import dev.bifrost.app.overlay.OverlayState
import dev.bifrost.app.overlay.OverlayWindow
import dev.bifrost.app.panel.PanelController
import dev.bifrost.app.panel.Screen
import dev.bifrost.core.Language
import dev.bifrost.core.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.nio.file.Files
import javax.swing.SwingUtilities
import kotlin.system.exitProcess

fun main() {
    val selection = Selection("Oi", 1, 300.0, 300.0, 50.0, 20.0, editable = true)
    val context = OfferContext(selection, Language.PORTUGUESE, Language.SPANISH)
    val store = SettingsStore(Files.createTempDirectory("bifrost-memory").resolve("settings.json"))
    lateinit var overlay: OverlayWindow
    lateinit var panel: PanelController
    SwingUtilities.invokeAndWait {
        overlay = OverlayWindow()
        overlay.window.setContent { OverlayContent(OverlayState.Offer(context), NoOverlayActions, overlay::fit) }
        overlay.preload()
        panel = PanelController(CoroutineScope(Dispatchers.Default), store, currentPlatform(), {}, {})
    }
    repeat(3) {
        SwingUtilities.invokeAndWait { overlay.showAt(selection) }
        Thread.sleep(300)
        SwingUtilities.invokeAndWait(overlay::hide)
    }
    SwingUtilities.invokeAndWait(panel::openActions)
    Thread.sleep(500)
    SwingUtilities.invokeAndWait { panel.open(Screen.Apps) }
    Thread.sleep(500)
    SwingUtilities.invokeAndWait(panel::close)
    Thread.sleep(3_000)
    println("READY")
    Thread.sleep(6_000)
    exitProcess(0)
}
