package dev.bifrost.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

class SelectionController(
    private val scope: CoroutineScope,
    private val store: SettingsStore,
    private val engines: EngineHolder,
    private val onActiveAppChanged: (ActiveApp?) -> Unit,
) {
    private val window = createOverlayWindow()
    private var pendingRead: Job? = null
    private var pendingWork: Job? = null
    private var state by mutableStateOf<OverlayState>(OverlayState.Hidden)

    init {
        window.setContent { OverlayContent(state, ::translate, ::replace, ::copy, ::hide) }
    }

    fun start() {
        window.setLocation(-10_000, -10_000)
        window.isVisible = true
        SwingUtilities.invokeLater(::hide)
        scope.launch {
            while (!MacPlatform.isTrusted()) delay(1_000)
            MacPlatform.watch { event -> SwingUtilities.invokeLater { handle(event) } }
            SwingUtilities.invokeLater(::refreshActiveApp)
        }
    }

    fun refreshActiveApp() {
        val app = MacPlatform.activeApp()
        val owner = state.owner
        if (owner != null && owner != app?.pid) hide()
        if (app != null && isAllowed(app)) MacPlatform.prepare(app) else dismiss()
        onActiveAppChanged(app)
    }

    private fun handle(event: WatchEvent) = when (event) {
        WatchEvent.SELECTION_MAY_HAVE_CHANGED -> scheduleRead()
        WatchEvent.USER_INTERACTED -> dismiss()
        WatchEvent.ACTIVE_APP_CHANGED -> refreshActiveApp()
    }

    private fun isAllowed(app: ActiveApp) = store.settings.value.isActiveIn(app.bundleId)

    private fun scheduleRead() {
        pendingRead?.cancel()
        val app = MacPlatform.activeApp()?.takeIf(::isAllowed) ?: return
        pendingRead = scope.launch {
            val selection = READ_DELAYS.firstNotNullOfOrNull { wait ->
                delay(wait)
                val allowCopy = store.settings.value.readByCopying && wait == READ_DELAYS.first()
                MacPlatform.readSelection(app, allowCopy)?.takeIf { it.text.isNotBlank() }
            } ?: return@launch
            val offer = offerFor(selection) ?: return@launch
            ensureActive()
            SwingUtilities.invokeLater { show(offer) }
        }
    }

    private fun offerFor(selection: Selection): OverlayState.Offer? {
        val settings = store.settings.value
        val language = MacPlatform.detectLanguage(selection.text, settings.rules.map { it.source }) ?: return null
        return settings.targetFor(language)?.let { OverlayState.Offer(selection, it) }
    }

    private fun show(offer: OverlayState.Offer) {
        val app = MacPlatform.activeApp() ?: return
        if (app.pid != offer.selection.pid || !isAllowed(app)) return
        val selection = offer.selection
        window.setLocation(selection.x.toInt(), (selection.y + selection.height + 8).toInt())
        state = offer
        window.isVisible = true
    }

    private fun translate(offer: OverlayState.Offer) {
        val working = OverlayState.Working(offer.selection)
        state = working
        pendingWork = scope.launch {
            val next = resultOf(offer)
            SwingUtilities.invokeLater { if (state === working) state = next }
        }
    }

    private suspend fun resultOf(offer: OverlayState.Offer): OverlayState = try {
        val request = TextRequest.Translate(offer.selection.text, offer.target)
        OverlayState.Result(offer.selection, engines.run(store.settings.value.engine, request))
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        OverlayState.Failure(offer.selection, failure.message ?: "Não foi possível traduzir")
    }

    private fun replace(result: OverlayState.Result) {
        hide()
        scope.launch { MacPlatform.replace(result.selection, result.text) }
    }

    private fun copy(result: OverlayState.Result) {
        hide()
        MacPlatform.copy(result.text)
    }

    private fun dismiss() {
        pendingRead?.cancel()
        hide()
    }

    private fun hide() {
        pendingWork?.cancel()
        window.isVisible = false
        state = OverlayState.Hidden
    }
}
