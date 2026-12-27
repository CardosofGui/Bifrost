package dev.bifrost.app

import dev.bifrost.app.panel.PanelController
import dev.bifrost.core.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.CountDownLatch
import javax.swing.SwingUtilities
import kotlin.io.path.Path
import kotlin.system.exitProcess

private fun settingsFile() = Path(System.getProperty("user.home"), "Library", "Application Support", "Bifrost", "settings.json")

private class BifrostApp {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val store = SettingsStore(settingsFile())
    private val engines = EngineHolder()
    private val panel = PanelController(scope, store, engines, ::applySettings) { exitProcess(0) }
    private val controller = SelectionController(scope, store, engines, panel) { app ->
        panel.showActiveApp(app?.takeIf { it.pid.toLong() != ProcessHandle.current().pid() }?.ref)
    }

    fun start() {
        Runtime.getRuntime().addShutdownHook(Thread(engines::close))
        installTray(panel::toggle)
        MacPlatform.onShortcut { SwingUtilities.invokeLater { panel.toggle() } }
        controller.start()
        warmUp()
    }

    private fun applySettings() {
        controller.refreshActiveApp()
        warmUp()
    }

    private fun warmUp() {
        scope.launch(Dispatchers.IO) { engines.warmUp(store.settings.value.engine) }
    }
}

fun main() {
    MacPlatform.isTrusted(prompt = true)
    SwingUtilities.invokeLater { BifrostApp().start() }
    CountDownLatch(1).await()
}
