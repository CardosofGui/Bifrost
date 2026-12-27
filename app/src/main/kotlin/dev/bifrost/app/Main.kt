package dev.bifrost.app

import dev.bifrost.app.platform.Platform
import dev.bifrost.app.platform.currentPlatform
import dev.bifrost.app.panel.PanelController
import dev.bifrost.core.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.concurrent.CountDownLatch
import javax.swing.SwingUtilities
import kotlin.system.exitProcess

private class BifrostApp(private val platform: Platform) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val store = SettingsStore(platform.settingsFile)
    private val engines = EngineHolder(scope, platform::apiKey)
    private val panel = PanelController(scope, store, platform, ::applySettings) { exitProcess(0) }
    private val controller = SelectionController(scope, store, platform, engines, panel) { app ->
        panel.showActiveApp(app?.takeIf { it.pid.toLong() != ProcessHandle.current().pid() }?.ref)
    }

    fun start() {
        Runtime.getRuntime().addShutdownHook(Thread(engines::close))
        installTray(panel::toggle)
        platform.onShortcut { SwingUtilities.invokeLater { panel.toggle() } }
        controller.start()
        engines.warmUp(store.settings.value.engineConfig)
    }

    private fun applySettings() {
        controller.refreshActiveApp()
        engines.warmUp(store.settings.value.engineConfig)
    }
}

fun main() {
    val platform = currentPlatform()
    if (platform.isAlreadyRunning()) exitProcess(0)
    platform.isTrusted(prompt = true)
    SwingUtilities.invokeLater { BifrostApp(platform).start() }
    CountDownLatch(1).await()
}
