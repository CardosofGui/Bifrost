package dev.bifrost.app.panel

import dev.bifrost.app.platform.Platform
import androidx.compose.ui.awt.ComposeWindow
import dev.bifrost.app.PanelNavigator
import dev.bifrost.app.overlay.usableScreenAt
import dev.bifrost.core.ApiClient
import dev.bifrost.core.AppRef
import dev.bifrost.core.EngineConfig
import dev.bifrost.core.EngineException
import dev.bifrost.core.EngineKind
import dev.bifrost.core.ExecutableLocator
import dev.bifrost.core.Language
import dev.bifrost.core.Settings
import dev.bifrost.core.SettingsStore
import dev.bifrost.core.TextEngine
import dev.bifrost.core.TextRequest
import dev.bifrost.core.TextService
import dev.bifrost.core.codexModels
import dev.bifrost.core.createEngine
import dev.bifrost.core.parseCommandLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Rectangle
import java.awt.Window
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import javax.swing.SwingUtilities
import kotlin.time.measureTime

private const val REOPEN_GUARD_NANOS = 250_000_000L
private const val SCREEN_MARGIN = 8

internal fun panelTop(screen: Rectangle, height: Int, atBottom: Boolean): Int {
    val top = screen.y + SCREEN_MARGIN
    return if (atBottom) maxOf(top, screen.y + screen.height - height - SCREEN_MARGIN) else top
}

class PanelController(
    private val scope: CoroutineScope,
    private val store: SettingsStore,
    private val platform: Platform,
    private val onSettingsChanged: () -> Unit,
    private val onQuit: () -> Unit,
) : PanelActions, PanelNavigator {
    private val state = PanelState(platform.labels).apply { settings = store.settings.value }
    private var trayX: Int? = null
    private var closedAt = 0L
    private var connectionJob: Job? = null
    private var window: ComposeWindow? = null

    private fun createWindow() = ComposeWindow().apply {
        if (platform.opensPanelAtBottom) type = Window.Type.UTILITY
        isUndecorated = true
        isTransparent = true
        isAlwaysOnTop = true
        isResizable = false
        setSize(PANEL_WIDTH, PANEL_HEIGHT)
        setContent { PanelContent(this@PanelController.state, this@PanelController) }
        addWindowFocusListener(object : WindowFocusListener {
            override fun windowGainedFocus(event: WindowEvent) = Unit
            override fun windowLostFocus(event: WindowEvent) {
                if (!this@PanelController.state.screen.keepsOpenWithoutFocus) close()
            }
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
        val previous = store.settings.value
        store.update(transform)
        state.settings = store.settings.value
        if (state.settings.engineConfig != previous.engineConfig || state.settings.builtInClis != previous.builtInClis) resetConnection()
        refreshInstalled()
        onSettingsChanged()
    }

    override fun open(screen: Screen) {
        resetConnection()
        if (screen == Screen.AgentApi) prepareApiDraft()
        if (screen == Screen.Model(EngineKind.CODEX)) loadCodexModels()
        state.screen = screen
    }

    override fun testConnection(config: EngineConfig) = runTest { createEngine(config, platform::apiKey) }

    override fun editApi(draft: ApiDraft) {
        val sameServer = draft.config.endpoint?.origin == state.apiDraft.config.endpoint?.origin
        state.apiDraft = draft
        if (!sameServer) {
            state.models = emptyList()
            refreshStoredKey()
        }
        resetConnection()
    }

    override fun testApi() {
        val config = EngineConfig.Api(state.apiDraft.config)
        val key = draftKey()
        runTest { createEngine(config, key) }
    }

    override fun loadModels() {
        val endpoint = state.apiDraft.config.endpoint ?: return
        val key = draftKey()
        state.connection = ConnectionTest.Running
        launchConnection {
            val models = ApiClient(endpoint) { key(endpoint.origin) }.models()
            SwingUtilities.invokeLater { if (state.apiDraft.config.endpoint == endpoint) state.models = models }
            if (models.isEmpty()) ConnectionTest.Failed("O servidor não listou modelos") else ConnectionTest.Idle
        }
    }

    private fun loadCodexModels() {
        if (state.codexModels.isNotEmpty()) return
        scope.launch(Dispatchers.IO) {
            val models = try {
                codexModels()
            } catch (failure: EngineException) {
                System.err.println(failure.message)
                emptyList()
            }
            SwingUtilities.invokeLater { state.codexModels = models }
        }
    }

    override fun connectApi() {
        val draft = state.apiDraft
        val endpoint = draft.config.endpoint?.takeIf { draft.config.isComplete } ?: return
        if (draft.key.isNotBlank() && !platform.saveApiKey(endpoint.origin, draft.key.trim())) {
            state.connection = ConnectionTest.Failed("Não foi possível guardar a chave no ${platform.labels.secretStore}")
            return
        }
        state.apiDraft = draft.copy(key = "")
        change { it.copy(engine = EngineKind.API, api = draft.config) }
        open(Screen.Home)
    }

    override fun forgetApiKey() {
        state.apiDraft.config.endpoint?.let { platform.deleteApiKey(it.origin) }
        refreshStoredKey()
    }

    private fun draftKey(): (String) -> String? {
        val typed = state.apiDraft.key.trim()
        return if (typed.isEmpty()) platform::apiKey else { _ -> typed }
    }

    private fun refreshStoredKey() {
        val origin = state.apiDraft.config.endpoint?.origin
        state.hasStoredKey = origin != null && platform.apiKey(origin) != null
    }

    private fun runTest(create: () -> TextEngine) {
        state.connection = ConnectionTest.Running
        launchConnection {
            create().use { engine ->
                val request = TextRequest.Translate("Bom dia", Language.PORTUGUESE, Language.SPANISH)
                ConnectionTest.Succeeded(measureTime { TextService(engine).run(request) }.inWholeMilliseconds)
            }
        }
    }

    private fun launchConnection(attempt: suspend () -> ConnectionTest) {
        connectionJob?.cancel()
        connectionJob = scope.launch(Dispatchers.IO) {
            val outcome = try {
                attempt()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                ConnectionTest.Failed(failure.message ?: "Falha na conexão")
            }
            val job = coroutineContext[Job]
            SwingUtilities.invokeLater { if (connectionJob == job) state.connection = outcome }
        }
    }

    override fun setLoginItem(enabled: Boolean) {
        platform.setLoginItem(enabled)
        state.loginItem = platform.loginItemStatus()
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

    private fun prepareApiDraft() {
        val saved = store.settings.value.api
        if (state.apiDraft == ApiDraft()) state.apiDraft = ApiDraft(saved.baseUrl, saved.model)
        refreshStoredKey()
    }

    private fun resetConnection() {
        connectionJob?.cancel()
        connectionJob = null
        state.connection = ConnectionTest.Idle
    }

    private fun show(screen: Screen) {
        state.screen = screen
        state.settings = store.settings.value
        refreshEnvironment()
        val current = window ?: createWindow().also { window = it }
        current.location = panelLocation()
        current.isVisible = true
        platform.activate(current)
        current.toFront()
        current.requestFocus()
    }

    private fun refreshEnvironment() {
        state.loginItem = platform.loginItemStatus()
        state.runningApps = platform.runningApps().map { it.ref }.sortedBy { it.name.lowercase() }
        refreshInstalled()
    }

    private fun refreshInstalled() {
        val locator = ExecutableLocator()
        val custom = state.settings.customClis.map(EngineConfig::Cli)
        state.installedCommands = (state.settings.builtInClis + custom).filter { config ->
            val command = when (config) {
                is EngineConfig.BuiltIn -> config.command
                is EngineConfig.Cli -> parseCommandLine(config.cli.commandLine)?.first()
                is EngineConfig.Api -> null
            }
            command != null && locator.find(command) != null
        }.toSet()
    }

    private fun panelLocation(): Point {
        val screen = usableScreenAt(MouseInfo.getPointerInfo()?.location ?: Point(0, 0))
        val rightmost = screen.x + screen.width - PANEL_WIDTH - SCREEN_MARGIN
        val wanted = trayX?.let { it - PANEL_WIDTH / 2 } ?: rightmost
        return Point(wanted.coerceIn(screen.x + SCREEN_MARGIN, maxOf(screen.x + SCREEN_MARGIN, rightmost)), panelTop(screen, PANEL_HEIGHT, platform.opensPanelAtBottom))
    }
}
