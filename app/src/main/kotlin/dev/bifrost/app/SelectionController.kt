package dev.bifrost.app

import dev.bifrost.app.platform.ActiveApp
import dev.bifrost.app.platform.ReplaceMethod
import dev.bifrost.app.platform.Selection
import dev.bifrost.app.platform.WatchEvent
import dev.bifrost.app.platform.Platform
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.bifrost.app.overlay.OfferContext
import dev.bifrost.app.overlay.Operation
import dev.bifrost.app.overlay.OverlayActions
import dev.bifrost.app.overlay.OverlayContent
import dev.bifrost.app.overlay.OverlayState
import dev.bifrost.app.overlay.OverlayWindow
import dev.bifrost.app.overlay.toTranslationContext
import dev.bifrost.core.SettingsStore
import dev.bifrost.core.TextRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import javax.swing.SwingUtilities

private val READ_DELAYS = listOf(150L, 250L, 500L)

interface PanelNavigator {
    fun openNewAction()
    fun openActions()
}

class SelectionController(
    private val scope: CoroutineScope,
    private val store: SettingsStore,
    private val platform: Platform,
    private val engines: EngineHolder,
    private val navigator: PanelNavigator,
    private val onActiveAppChanged: (ActiveApp?) -> Unit,
) : OverlayActions {
    private val overlay = OverlayWindow()
    private var pendingRead: Job? = null
    private var pendingWork: Job? = null
    private var state by mutableStateOf<OverlayState>(OverlayState.Hidden)

    init {
        platform.keepUnfocused(overlay.window)
        overlay.window.setContent { OverlayContent(state, this@SelectionController, overlay::fit) }
    }

    fun start() {
        overlay.preload()
        SwingUtilities.invokeLater(::close)
        scope.launch {
            while (!platform.isTrusted()) delay(1_000)
            platform.watch { event -> SwingUtilities.invokeLater { handle(event) } }
            SwingUtilities.invokeLater(::refreshActiveApp)
        }
    }

    fun refreshActiveApp() {
        val app = platform.activeApp()
        val owner = (state as? OverlayState.Visible)?.context?.selection?.pid
        if (owner != null && owner != app?.pid) close()
        if (app != null && isAllowed(app)) platform.prepare(app) else dismiss()
        onActiveAppChanged(app)
    }

    private fun handle(event: WatchEvent) = when (event) {
        WatchEvent.SELECTION_MAY_HAVE_CHANGED -> scheduleRead()
        WatchEvent.USER_INTERACTED -> dismiss()
        WatchEvent.ACTIVE_APP_CHANGED -> refreshActiveApp()
        WatchEvent.SHORTCUT_PRESSED -> Unit
    }

    private fun isAllowed(app: ActiveApp) = store.settings.value.isActiveIn(app.bundleId)

    private fun scheduleRead() {
        pendingRead?.cancel()
        val app = platform.activeApp()?.takeIf(::isAllowed) ?: return
        pendingRead = scope.launch {
            val selection = READ_DELAYS.firstNotNullOfOrNull { wait ->
                delay(wait)
                val allowCopy = store.settings.value.readByCopying && wait == READ_DELAYS.first()
                platform.readSelection(app, allowCopy)?.takeIf { it.text.isNotBlank() }
            } ?: return@launch
            val offer = offerFor(selection) ?: return@launch
            ensureActive()
            SwingUtilities.invokeLater { show(offer) }
        }
    }

    private fun offerFor(selection: Selection): OfferContext? {
        val settings = store.settings.value
        val language = platform.detectLanguage(selection.text, settings.rules.map { it.source }) ?: return null
        return settings.targetFor(language)?.let { OfferContext(selection, language, it) }
    }

    private fun show(context: OfferContext) {
        val app = platform.activeApp() ?: return
        if (app.pid != context.selection.pid || !isAllowed(app)) return
        state = OverlayState.Offer(context)
        overlay.showAt(context.selection)
        engines.warmUp(store.settings.value.engineConfig)
    }

    override fun goBack(context: OfferContext) = moveTo(context.previous ?: OverlayState.Offer(context))

    override fun translate(result: OverlayState.Result) {
        val preferred = listOf(result.context.source, result.context.target)
        val context = result.toTranslationContext(platform.detectLanguage(result.text, preferred))
        run(context, Operation.Translate(context.target))
    }

    override fun chooseLanguage(context: OfferContext) = moveTo(OverlayState.ChooseLanguage(context))

    override fun chooseAction(context: OfferContext) =
        moveTo(OverlayState.ChooseAction(context, store.settings.value.visibleActions))

    override fun run(context: OfferContext, operation: Operation) {
        val working = OverlayState.Working(context, operation)
        moveTo(working)
        pendingWork = scope.launch {
            val next = resultOf(context, operation)
            SwingUtilities.invokeLater { if (state === working) state = next }
        }
    }

    private suspend fun resultOf(context: OfferContext, operation: Operation): OverlayState = try {
        val text = context.text
        val request = when (operation) {
            is Operation.Translate -> TextRequest.Translate(text, context.source, operation.target)
            is Operation.Improve -> TextRequest.Improve(text, operation.action)
        }
        OverlayState.Result(context, operation, engines.run(store.settings.value.engineConfig, request))
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        OverlayState.Failure(context, operation, failure.message ?: "Não foi possível concluir")
    }

    override fun replace(result: OverlayState.Result) {
        close()
        scope.launch {
            val outcome = platform.replace(result.context.selection, result.text)
            if (outcome == ReplaceMethod.FAILED) SwingUtilities.invokeLater { showAgain(result) }
        }
    }

    private fun showAgain(result: OverlayState.Result) {
        val selection = result.context.selection
        if (state != OverlayState.Hidden || platform.activeApp()?.pid != selection.pid) return
        state = result
        overlay.showAt(selection)
    }

    override fun copy(result: OverlayState.Result) {
        close()
        platform.copy(result.text)
    }

    override fun createAction() {
        close()
        navigator.openNewAction()
    }

    override fun manageActions() {
        close()
        navigator.openActions()
    }

    override fun close() {
        overlay.hide()
        moveTo(OverlayState.Hidden)
    }

    private fun moveTo(next: OverlayState) {
        pendingWork?.cancel()
        state = next
    }

    private fun dismiss() {
        pendingRead?.cancel()
        close()
    }
}
