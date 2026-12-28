package dev.bifrost.app.platform.windows

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import dev.bifrost.app.platform.ActiveApp
import dev.bifrost.app.platform.Platform
import dev.bifrost.app.platform.PlatformLabels
import dev.bifrost.app.platform.ReplaceMethod
import dev.bifrost.app.platform.Selection
import dev.bifrost.app.platform.WatchEvent
import dev.bifrost.core.Language
import java.awt.GraphicsConfiguration
import java.awt.GraphicsEnvironment
import java.awt.Window
import kotlin.concurrent.thread
import kotlin.io.path.Path

private const val ALREADY_EXISTS = 183
private const val COPY_WAIT_MILLIS = 300
private const val LATE_COPY_MILLIS = 1_500
private const val EXTENDED_STYLE = -20
private const val NO_ACTIVATE = 0x08000000L
private const val TOOL_WINDOW = 0x00000080L

object WindowsPlatform : Platform {
    override val settingsFile = Path(System.getenv("APPDATA") ?: System.getProperty("user.home"), "Bifrost", "settings.json")
    override val labels = PlatformLabels.WINDOWS
    override val opensPanelAtBottom = true

    private val input by lazy(::WindowsInput)
    private val automation by lazy(::UiAutomation)
    private val clipboard by lazy { WindowsClipboard { input.window } }

    override fun isTrusted(prompt: Boolean) = true

    override fun activeApp(): ActiveApp? = WindowsApps.active()

    override fun runningApps(): List<ActiveApp> = WindowsApps.running()

    override fun activate(window: Window) {
        user32.SetForegroundWindow(Native.getComponentPointer(window))
    }

    override fun keepUnfocused(window: Window) {
        window.addNotify()
        setActivatable(window, false)
    }

    override fun takeKeyboard(window: Window): (Boolean) -> Unit {
        val previous = user32.GetForegroundWindow()
        window.focusableWindowState = true
        setActivatable(window, true)
        user32.SetForegroundWindow(Native.getComponentPointer(window))
        window.requestFocus()
        return { returnFocus ->
            if (returnFocus && previous != null) user32.SetForegroundWindow(previous)
            window.focusableWindowState = false
            setActivatable(window, false)
        }
    }

    private fun setActivatable(window: Window, activatable: Boolean) {
        val handle = Native.getComponentPointer(window)
        val style = Pointer.nativeValue(user32.GetWindowLongPtrW(handle, EXTENDED_STYLE))
        val updated = if (activatable) (style and NO_ACTIVATE.inv()) or TOOL_WINDOW else style or NO_ACTIVATE or TOOL_WINDOW
        user32.SetWindowLongPtrW(handle, EXTENDED_STYLE, Pointer(updated))
    }

    override fun isAlreadyRunning(): Boolean {
        kernel32.CreateMutexW(null, false, WString("Local\\dev.bifrost.app"))
        return Native.getLastError() == ALREADY_EXISTS
    }

    override fun loginItemStatus() = WindowsLoginItem.status()

    override fun setLoginItem(enabled: Boolean) = WindowsLoginItem.set(enabled)

    override fun onShortcut(action: () -> Unit) {
        input.onShortcut = action
        input.start()
    }

    override fun watch(onEvent: (WatchEvent) -> Unit) {
        automation.warmUp()
        input.onEvent = onEvent
        input.start()
    }

    override fun apiKey(origin: String) = WindowsCredentials.read(origin)

    override fun saveApiKey(origin: String, key: String) = WindowsCredentials.save(origin, key)

    override fun deleteApiKey(origin: String) = WindowsCredentials.delete(origin)

    override fun prepare(app: ActiveApp) = automation.awaken(app.pid)

    override fun readSelection(app: ActiveApp, allowCopy: Boolean, preferCopy: Boolean): Selection? {
        if (app.pid == ownPid || activeApp()?.pid != app.pid) return null
        val isElectron = WindowsApps.isElectron(app.pid)
        val report = (if (isElectron) automation.inspectWhenReady(app.pid) else automation.inspect(app.pid)) ?: return null
        if (report.secure) return null
        val found = if (isElectron) electronSelection(app.pid, report, allowCopy, preferCopy) else report.selection
        return found?.toSelection(app.pid)
    }

    override fun detectLanguage(text: String, preferred: Collection<Language>) = WindowsLanguageDetector.detect(text, preferred)

    override fun replace(selection: Selection, text: String): ReplaceMethod {
        if (activeApp()?.pid != selection.pid || !automation.isFocusSafe()) return ReplaceMethod.FAILED
        val saved = clipboard.snapshot()
        if (!clipboard.setText(text, temporary = saved != null)) return ReplaceMethod.FAILED
        val ownChange = clipboard.changeCount
        val pasted = pressWithControl(VK_V, selection.pid)
        if (pasted) Thread.sleep(400)
        if (saved != null && clipboard.changeCount == ownChange) clipboard.restore(saved)
        return if (pasted) ReplaceMethod.PASTE else ReplaceMethod.FAILED
    }

    override fun copy(text: String) {
        clipboard.setText(text, temporary = false)
    }

    private fun electronSelection(pid: Int, report: FocusReport, allowCopy: Boolean, preferCopy: Boolean): SelectedText? = when {
        report.editable && preferCopy && allowCopy -> copySelection(pid)?.copy(bounds = report.selection?.bounds, editable = true)
        report.editable -> report.selection?.takeIf(SelectedText::editable)
        allowCopy -> copySelection(pid)
        else -> null
    }

    private fun copySelection(pid: Int): SelectedText? {
        val saved = clipboard.snapshot()?.takeIf(ClipboardSnapshot::isComplete) ?: return null
        val original = clipboard.changeCount
        if (!pressWithControl(VK_INSERT, pid)) return null
        if (!clipboardChanged(original, COPY_WAIT_MILLIS)) {
            thread(isDaemon = true) { if (clipboardChanged(original, LATE_COPY_MILLIS)) clipboard.restore(saved) }
            return null
        }
        val text = clipboard.text()
        clipboard.restore(saved)
        return text?.takeIf { it.isNotBlank() && activeApp()?.pid == pid }?.let { SelectedText(it, null, editable = false) }
    }

    private fun clipboardChanged(original: Int, limitMillis: Int): Boolean {
        repeat(limitMillis / 10) {
            Thread.sleep(10)
            if (clipboard.changeCount != original) {
                Thread.sleep(20)
                return true
            }
        }
        return false
    }

    private fun SelectedText.toSelection(pid: Int): Selection {
        val pointer = pointerLocation()
        val physical = bounds ?: Bounds(pointer.x.toDouble(), pointer.y.toDouble(), 0.0, 0.0)
        val area = monitorAt(physical)?.let { toLogical(physical, it.bounds.x, it.bounds.y, it.defaultTransform.scaleX) } ?: physical
        return Selection(text, pid, area.left, area.top, area.width, area.height, editable)
    }

    private fun monitorAt(physical: Bounds): GraphicsConfiguration? =
        GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { it.defaultConfiguration }.firstOrNull {
            val scale = it.defaultTransform.scaleX
            val area = it.bounds
            physical.left >= area.x && physical.left < area.x + area.width * scale &&
                physical.top >= area.y && physical.top < area.y + area.height * scale
        }
}

internal fun toLogical(physical: Bounds, monitorX: Int, monitorY: Int, scale: Double) = Bounds(
    monitorX + (physical.left - monitorX) / scale,
    monitorY + (physical.top - monitorY) / scale,
    physical.width / scale,
    physical.height / scale,
)
