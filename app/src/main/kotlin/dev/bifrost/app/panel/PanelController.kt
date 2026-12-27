package dev.bifrost.app.panel

import androidx.compose.ui.awt.ComposeWindow
import dev.bifrost.app.EngineHolder
import dev.bifrost.app.MacPlatform
import dev.bifrost.app.PanelNavigator
import dev.bifrost.app.overlay.usableScreenAt
import dev.bifrost.core.AppRef
import dev.bifrost.core.EngineKind
import dev.bifrost.core.ExecutableLocator
import dev.bifrost.core.Language
import dev.bifrost.core.Settings
import dev.bifrost.core.SettingsStore
import dev.bifrost.core.TextRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.awt.MouseInfo
import java.awt.Point
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import javax.swing.SwingUtilities
import kotlin.time.measureTime

private const val REOPEN_GUARD_NANOS = 250_000_000L
private const val SCREEN_MARGIN = 8

class PanelController(
    private val scope: CoroutineScope,
    private val store: SettingsStore,
    private val engines: EngineHolder,
    private val onSettingsChanged: () -> Unit,
    private val onQuit: () -> Unit,
) : PanelActions, PanelNavigator {
    private val state = PanelState().apply { settings = store.settings.value }
    private var trayX: Int? = null
    private var closedAt = 0L
    private var connectionJob: Job? = null
    private var window: ComposeWindow? = null

    private fun createWindow() = ComposeWindow().apply {
        isUndecorated = true
        isTransparent = true
        isAlwaysOnTop = true
        isResizable = false
        setSize(PANEL_WIDTH, PANEL_HEIGHT)
        setContent { PanelContent(this@PanelController.state, this@PanelController) }
        addWindowFocusListener(object : WindowFocusListener {
            override fun windowGainedFocus(event: WindowEvent) = Unit
            override fun windowLostFocus(event: WindowEvent) = close()
        })
    }

    fun toggle(clickX: Int? = null) {
        if (clickX != null) trayX = clickX
        when {
            window != null -> close()
            System.nanoTime() - closedAt > REOPEN_GUARD_NANOS -> show(Screen.Home)
        }
    }

    fun showActiveApp(app: AppRef?) {
        if (app != null) state.activeApp = app
    }

    override fun openNewAction() = show(Screen.ActionEditor(null))

    override fun openActions() = show(Screen.Actions)

    override fun change(transform: (Settings) -> Settings) {
        val previousEngine = store.settings.value.engine
        store.update(transform)
        state.settings = store.settings.value
        if (state.settings.engine != previousEngine) resetConnection()
        onSettingsChanged()
    }

    override fun open(screen: Screen) {
        state.screen = screen
    }

    override fun testConnection() {
        state.connection = ConnectionTest.Running
        val engine = store.settings.value.engine
        connectionJob = scope.launch {
            val outcome = try {
                val elapsed = measureTime { engines.run(engine, TextRequest.Translate("Bom dia", Language.PORTUGUESE, Language.SPANISH)) }
                ConnectionTest.Succeeded(elapsed.inWholeMilliseconds)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                ConnectionTest.Failed(failure.message ?: "Falha na conexão")
            }
            SwingUtilities.invokeLater { if (store.settings.value.engine == engine) state.connection = outcome }
        }
    }

    override fun setLoginItem(enabled: Boolean) {
        MacPlatform.setLoginItem(enabled)
        state.loginItem = MacPlatform.loginItemStatus()
    }

    override fun close() {
        val current = window ?: return
        window = null
        current.isVisible = false
        closedAt = System.nanoTime()
        SwingUtilities.invokeLater {
            current.dispose()
            System.gc()
        }
    }

    override fun quit() = onQuit()

    private fun resetConnection() {
        connectionJob?.cancel()
        state.connection = ConnectionTest.Idle
    }

    private fun show(screen: Screen) {
        state.screen = screen
        state.settings = store.settings.value
        refreshEnvironment()
        val current = window ?: createWindow().also { window = it }
        current.location = panelLocation()
        current.isVisible = true
        MacPlatform.activate()
        current.toFront()
        current.requestFocus()
    }

    private fun refreshEnvironment() {
        state.loginItem = MacPlatform.loginItemStatus()
        state.runningApps = MacPlatform.runningApps().map { it.ref }.sortedBy { it.name.lowercase() }
        val locator = ExecutableLocator()
        state.installedEngines = EngineKind.entries.filter { locator.find(it.command) != null }.toSet()
    }

    private fun panelLocation(): Point {
        val screen = usableScreenAt(MouseInfo.getPointerInfo()?.location ?: Point(0, 0))
        val rightmost = screen.x + screen.width - PANEL_WIDTH - SCREEN_MARGIN
        val wanted = trayX?.let { it - PANEL_WIDTH / 2 } ?: rightmost
        return Point(wanted.coerceIn(screen.x + SCREEN_MARGIN, maxOf(screen.x + SCREEN_MARGIN, rightmost)), screen.y + SCREEN_MARGIN)
    }
}
