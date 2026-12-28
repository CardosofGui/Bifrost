package dev.bifrost.app.platform.windows

import com.sun.jna.Memory
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import dev.bifrost.app.platform.WatchEvent
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlin.math.hypot

private const val WM_INPUT = 0x00FF
private const val WM_HOTKEY = 0x0312
private const val HEADER_SIZE = 24
private const val HOTKEY_MODIFIERS = 0x4003
private const val VK_SPACE = 0x20
private const val VK_A = 0x41
private const val MAX_CLICK_DISTANCE = 4.0
private val messageOnly = Pointer.createConstant(-3L)
private val navigationKeys = 0x21..0x28
private val modifierKeys = setOf(VK_SHIFT, VK_CONTROL, VK_ALT, 0x14, 0x5B, 0x5C, 0xFF) + (0xA0..0xA5)

internal class WindowsInput {
    @Volatile var onEvent: (WatchEvent) -> Unit = {}
    @Volatile var onShortcut: () -> Unit = {}
    @Volatile var window: Pointer? = null
        private set
    private val gestures = ClickTracker(user32.GetDoubleClickTime().toLong())
    private val appChanged = WinEventCallback { _, event, _, _, _, _, _ ->
        if (event in relevantAppEvents) onEvent(WatchEvent.ACTIVE_APP_CHANGED)
    }
    private val ready = CountDownLatch(1)
    private val loop by lazy { thread(isDaemon = true, name = "bifrost-input") { run() } }

    fun start() {
        loop
        ready.await()
    }

    private fun run() {
        window = user32.CreateWindowExW(0, WString("STATIC"), WString("Bifrost"), 0, 0, 0, 0, 0, messageOnly, null, null, null)
        window?.let(::registerDevices) ?: System.err.println("Janela de entrada indisponível")
        if (!user32.RegisterHotKey(null, 1, HOTKEY_MODIFIERS, VK_SPACE)) System.err.println("Atalho indisponível")
        user32.SetWinEventHook(FOREGROUND_CHANGED, MINIMIZE_START, null, appChanged, 0, 0, 0)
        ready.countDown()
        val message = Memory(48)
        while (user32.GetMessageW(message, null, 0, 0) > 0) {
            when (message.getInt(8)) {
                WM_INPUT -> message.getPointer(24)?.let(::handleInput)
                WM_HOTKEY -> onShortcut()
            }
            user32.DispatchMessageW(message)
        }
    }

    private fun registerDevices(target: Pointer) {
        val devices = Memory(32)
        listOf(MOUSE_USAGE, KEYBOARD_USAGE).forEachIndexed { index, usage ->
            val offset = index * 16L
            devices.setShort(offset, GENERIC_DESKTOP)
            devices.setShort(offset + 2, usage)
            devices.setInt(offset + 4, INPUT_SINK)
            devices.setPointer(offset + 8, target)
        }
        if (!user32.RegisterRawInputDevices(devices, 2, 16)) System.err.println("Entrada indisponível")
    }

    private fun handleInput(input: Pointer) {
        val size = IntByReference()
        user32.GetRawInputData(input, READ_INPUT, null, size, HEADER_SIZE)
        if (size.value < MINIMUM_INPUT_SIZE) return
        Memory(size.value.toLong()).use { data ->
            if (user32.GetRawInputData(input, READ_INPUT, data, size, HEADER_SIZE) <= 0) return
            if (data.getInt(0) == MOUSE) handleMouse(data) else if (data.getInt(0) == KEYBOARD) handleKeyboard(data)
        }
    }

    private fun handleMouse(data: Memory) {
        val buttons = logicalButtons(data.getShort(28).toInt(), user32.GetSystemMetrics(SWAPPED_BUTTONS) != 0)
        if (buttons == 0 || data.getInt(44) == SYNTHETIC_MARK) return
        val location = pointerLocation()
        if (user32.WindowFromPoint(location.packed)?.let(::pidOf) == ownPid) return
        if (buttons and LEFT_DOWN != 0) gestures.press(location, System.nanoTime() / 1_000_000)
        if (buttons and (LEFT_DOWN or RIGHT_DOWN or WHEEL) != 0) onEvent(WatchEvent.USER_INTERACTED)
        if (buttons and LEFT_UP != 0 && (gestures.selectedUntil(location) || isKeyDown(VK_SHIFT))) {
            onEvent(WatchEvent.SELECTION_MAY_HAVE_CHANGED)
        }
    }

    private fun handleKeyboard(data: Memory) {
        val key = data.getShort(30).toInt() and 0xFFFF
        if (data.getInt(36) == SYNTHETIC_MARK || key in modifierKeys || foregroundPid() == ownPid) return
        if (data.getShort(26).toInt() and 1 != 0) return
        onEvent(WatchEvent.USER_INTERACTED)
        keyboardSelection(key)?.let(onEvent)
    }

    private fun keyboardSelection(key: Int): WatchEvent? = when {
        isKeyDown(VK_CONTROL) && !isKeyDown(VK_SHIFT) && key == VK_A -> WatchEvent.SELECTED_ALL
        isKeyDown(VK_SHIFT) && key in navigationKeys -> WatchEvent.SELECTION_MAY_HAVE_CHANGED
        else -> null
    }

    private companion object {
        const val GENERIC_DESKTOP: Short = 1
        const val MOUSE_USAGE: Short = 2
        const val KEYBOARD_USAGE: Short = 6
        const val INPUT_SINK = 0x100
        const val READ_INPUT = 0x10000003
        const val MINIMUM_INPUT_SIZE = 40
        const val MOUSE = 0
        const val KEYBOARD = 1
        const val LEFT_DOWN = 0x1
        const val LEFT_UP = 0x2
        const val RIGHT_DOWN = 0x4
        const val WHEEL = 0x400
        const val FOREGROUND_CHANGED = 0x3
        const val MINIMIZE_START = 0x16
        val relevantAppEvents = setOf(FOREGROUND_CHANGED, MINIMIZE_START)
    }
}

private const val SWAPPED_BUTTONS = 23

internal fun logicalButtons(physical: Int, swapped: Boolean): Int =
    if (swapped) (physical and 0xF.inv()) or ((physical and 0x3) shl 2) or ((physical and 0xC) shr 2) else physical

internal class ClickTracker(private val doubleClickMillis: Long) {
    private var start = ScreenPoint(0, 0)
    private var pressedAt = Long.MIN_VALUE / 2
    private var repeated = false

    fun press(location: ScreenPoint, millis: Long) {
        repeated = millis - pressedAt <= doubleClickMillis && distance(start, location) <= MAX_CLICK_DISTANCE
        start = location
        pressedAt = millis
    }

    fun selectedUntil(location: ScreenPoint) = repeated || distance(start, location) > MAX_CLICK_DISTANCE

    private fun distance(a: ScreenPoint, b: ScreenPoint) = hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())
}
