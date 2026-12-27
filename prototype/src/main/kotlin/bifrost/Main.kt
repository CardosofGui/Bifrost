package bifrost

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.awt.BasicStroke
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.CountDownLatch
import javax.swing.SwingUtilities
import kotlin.system.exitProcess

fun claudeExecutable(): String = (System.getenv("PATH").orEmpty().split(':') + "${System.getProperty("user.home")}/.local/bin")
    .map { File(it, "claude") }
    .firstOrNull(File::canExecute)?.path
    ?: throw EngineException("Claude CLI não encontrada")

private fun trace(message: String) {
    if (System.getenv("BIFROST_TRACE") != null) println("${java.time.LocalTime.now()} $message")
}

private val READ_DELAYS = listOf(150L, 250L, 500L)

class Prototype(private val engine: ClaudeEngine) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val window = createOverlayWindow()
    private var pendingRead: Job? = null
    private var translation: Job? = null
    private var state by mutableStateOf<OverlayState>(OverlayState.Hidden)

    init {
        window.setContent { OverlayContent(state, ::translate, ::replace, ::copy, ::hide) }
    }

    fun prime() {
        window.setLocation(-10_000, -10_000)
        window.isVisible = true
        SwingUtilities.invokeLater(::hide)
    }

    fun start() {
        prime()
        scope.launch {
            engine.warmUp()
            while (!MacPlatform.isTrusted()) delay(1_000)
            watch()
        }
    }

    fun watch() = MacPlatform.watch { event ->
        SwingUtilities.invokeLater { handle(event) }
    }

    private fun handle(event: WatchEvent) {
        trace("event=$event state=${state::class.simpleName}")
        react(event)
    }

    private fun react(event: WatchEvent) = when (event) {
        WatchEvent.SELECTION_MAY_HAVE_CHANGED -> scheduleRead()
        WatchEvent.USER_INTERACTED -> {
            pendingRead?.cancel()
            hide()
        }
        WatchEvent.ACTIVE_APP_CHANGED -> hideIfAppLeft()
    }

    private fun scheduleRead() {
        pendingRead?.cancel()
        pendingRead = scope.launch {
            val selection = READ_DELAYS.firstNotNullOfOrNull { wait ->
                delay(wait)
                MacPlatform.readSelection(allowCopy = wait == READ_DELAYS.first())?.takeIf { it.text.isNotBlank() }.also { trace("read wait=$wait length=${it?.text?.length}") }
            }
            ensureActive()
            selection?.let(::offer)
        }
    }

    private fun hideIfAppLeft() {
        val owner = state.owner ?: return
        if (MacPlatform.frontmostPid() != owner) hide()
    }

    fun offer(selection: Selection) = SwingUtilities.invokeLater {
        if (MacPlatform.frontmostPid() != selection.pid) return@invokeLater trace("offer dropped")
        trace("offer app=${selection.app} length=${selection.text.length}")
        window.setLocation(selection.x.toInt(), (selection.y + selection.height + 8).toInt())
        state = OverlayState.Offer(selection)
        window.isVisible = true
    }

    private fun translate(selection: Selection) {
        state = OverlayState.Working(selection)
        translation = scope.launch {
            val next = runCatching { engine.translate(selection.text, "Spanish") }.fold(
                { OverlayState.Result(selection, it) },
                { OverlayState.Failure(selection, it.message ?: "Falha na tradução") },
            )
            SwingUtilities.invokeLater { if (state == OverlayState.Working(selection)) state = next }
        }
    }

    private fun replace(result: OverlayState.Result) {
        hide()
        scope.launch { println("replace=${MacPlatform.replace(result.selection, result.text)}") }
    }

    private fun copy(result: OverlayState.Result) {
        hide()
        MacPlatform.copy(result.text)
    }

    fun hide() {
        translation?.cancel()
        window.isVisible = false
        state = OverlayState.Hidden
    }

    fun currentState() = state

    fun isShowing() = window.isShowing

    fun locationOnScreen() = window.locationOnScreen
}

private fun installTray() {
    val icon = BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB)
    icon.createGraphics().apply {
        setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        color = java.awt.Color(0xB9A5FF)
        stroke = BasicStroke(2f)
        drawArc(2, 5, 14, 16, 0, 180)
        drawArc(6, 9, 6, 8, 0, 180)
        dispose()
    }
    val menu = PopupMenu().apply {
        add(MenuItem("Sair do Bifrost").apply { addActionListener { exitProcess(0) } })
    }
    SystemTray.getSystemTray().add(TrayIcon(icon, "Bifrost", menu))
}

fun main(args: Array<String>) {
    if (args.isNotEmpty()) return runProbe(args)
    MacPlatform.isTrusted(prompt = true)
    val engine = ClaudeEngine(claudeExecutable())
    Runtime.getRuntime().addShutdownHook(Thread(engine::close))
    SwingUtilities.invokeLater {
        installTray()
        Prototype(engine).start()
    }
    CountDownLatch(1).await()
}
