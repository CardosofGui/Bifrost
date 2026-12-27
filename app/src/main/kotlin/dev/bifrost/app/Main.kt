package dev.bifrost.app

import dev.bifrost.app.panel.PanelController
import dev.bifrost.core.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.concurrent.CountDownLatch
import javax.swing.SwingUtilities
import kotlin.io.path.Path
import kotlin.system.exitProcess

private fun settingsFile() = Path(System.getProperty("user.home"), "Library", "Application Support", "Bifrost", "settings.json")

private class BifrostApp {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val store = SettingsStore(settingsFile())
    private val engines = EngineHolder(scope)
    private val panel = PanelController(scope, store, ::applySettings) { exitProcess(0) }
    private val controller = SelectionController(scope, store, engines, panel) { app ->
        panel.showActiveApp(app?.takeIf { it.pid.toLong() != ProcessHandle.current().pid() }?.ref)
    }

    fun start() {
        Runtime.getRuntime().addShutdownHook(Thread(engines::close))
        installTray(panel::toggle)
        MacPlatform.onShortcut { SwingUtilities.invokeLater { panel.toggle() } }
        controller.start()
        engines.warmUp(store.settings.value.engineConfig)
    }

    private fun applySettings() {
        controller.refreshActiveApp()
        engines.warmUp(store.settings.value.engineConfig)
    }
}

fun main() {
    if (MacPlatform.isAlreadyRunning()) exitProcess(0)
    MacPlatform.isTrusted(prompt = true)
    SwingUtilities.invokeLater { BifrostApp().start() }
    CountDownLatch(1).await()
}
