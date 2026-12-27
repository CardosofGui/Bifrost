package dev.bifrost.app.platform.windows

import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions

internal fun interface WinEventCallback : StdCallLibrary.StdCallCallback {
    fun invoke(hook: Pointer?, event: Int, window: Pointer?, objectId: Int, childId: Int, thread: Int, time: Int)
}

internal fun interface WindowCallback : StdCallLibrary.StdCallCallback {
    fun invoke(window: Pointer, parameter: Pointer?): Boolean
}

@Suppress("FunctionName")
internal interface User32 : StdCallLibrary {
    fun GetForegroundWindow(): Pointer?
    fun SetForegroundWindow(window: Pointer): Boolean
    fun GetWindowThreadProcessId(window: Pointer, pid: IntByReference): Int
    fun WindowFromPoint(point: Long): Pointer?
    fun GetCursorPos(point: IntArray): Boolean
    fun GetAsyncKeyState(key: Int): Short
    fun SendMessageTimeoutW(
        window: Pointer, message: Int, first: Pointer?, second: Pointer?, flags: Int, timeout: Int, result: PointerByReference,
    ): Pointer?
    fun GetSystemMetrics(index: Int): Int
    fun GetDoubleClickTime(): Int
    fun SendInput(count: Int, inputs: Pointer, size: Int): Int
    fun CreateWindowExW(
        extendedStyle: Int, className: WString, title: WString, style: Int, x: Int, y: Int, width: Int, height: Int,
        parent: Pointer?, menu: Pointer?, instance: Pointer?, parameter: Pointer?,
    ): Pointer?
    fun GetMessageW(message: Pointer, window: Pointer?, first: Int, last: Int): Int
    fun DispatchMessageW(message: Pointer): Pointer?
    fun RegisterHotKey(window: Pointer?, id: Int, modifiers: Int, key: Int): Boolean
    fun RegisterRawInputDevices(devices: Pointer, count: Int, size: Int): Boolean
    fun GetRawInputData(input: Pointer, command: Int, data: Pointer?, size: IntByReference, headerSize: Int): Int
    fun SetWinEventHook(first: Int, last: Int, module: Pointer?, callback: WinEventCallback, pid: Int, thread: Int, flags: Int): Pointer?
    fun EnumWindows(callback: WindowCallback, parameter: Pointer?): Boolean
    fun EnumChildWindows(parent: Pointer, callback: WindowCallback, parameter: Pointer?): Boolean
    fun IsWindowVisible(window: Pointer): Boolean
    fun GetWindow(window: Pointer, relation: Int): Pointer?
    fun GetWindowTextLengthW(window: Pointer): Int
    fun GetWindowTextW(window: Pointer, text: CharArray, size: Int): Int
    fun GetWindowLongPtrW(window: Pointer, index: Int): Pointer?
    fun SetWindowLongPtrW(window: Pointer, index: Int, value: Pointer?): Pointer?
    fun OpenClipboard(owner: Pointer?): Boolean
    fun CloseClipboard(): Boolean
    fun EmptyClipboard(): Boolean
    fun EnumClipboardFormats(previous: Int): Int
    fun GetClipboardFormatNameW(format: Int, name: CharArray, size: Int): Int
    fun RegisterClipboardFormatW(name: WString): Int
    fun GetClipboardData(format: Int): Pointer?
    fun SetClipboardData(format: Int, data: Pointer): Pointer?
    fun GetClipboardSequenceNumber(): Int
}

@Suppress("FunctionName")
internal interface Kernel32 : StdCallLibrary {
    fun OpenProcess(access: Int, inherit: Boolean, pid: Int): Pointer?
    fun CloseHandle(handle: Pointer): Boolean
    fun QueryFullProcessImageNameW(process: Pointer, flags: Int, path: CharArray, size: IntByReference): Boolean
    fun CreateMutexW(attributes: Pointer?, owned: Boolean, name: WString): Pointer?
    fun GlobalAlloc(flags: Int, size: Long): Pointer?
    fun GlobalFree(memory: Pointer): Pointer?
    fun GlobalLock(memory: Pointer): Pointer?
    fun GlobalUnlock(memory: Pointer): Boolean
    fun GlobalSize(memory: Pointer): Long
}

@Suppress("FunctionName")
internal interface DesktopWindowManager : StdCallLibrary {
    fun DwmGetWindowAttribute(window: Pointer, attribute: Int, value: IntByReference, size: Int): Int
}

@Suppress("FunctionName")
internal interface CredentialApi : StdCallLibrary {
    fun CredReadW(target: WString, type: Int, flags: Int, credential: PointerByReference): Boolean
    fun CredWriteW(credential: Pointer, flags: Int): Boolean
    fun CredDeleteW(target: WString, type: Int, flags: Int): Boolean
    fun CredFree(buffer: Pointer)
}

internal val user32: User32 = Native.load("user32", User32::class.java, W32APIOptions.UNICODE_OPTIONS)
internal val kernel32: Kernel32 = Native.load("kernel32", Kernel32::class.java, W32APIOptions.UNICODE_OPTIONS)
internal val dwm: DesktopWindowManager = Native.load("dwmapi", DesktopWindowManager::class.java, W32APIOptions.UNICODE_OPTIONS)
internal val credentials: CredentialApi = Native.load("advapi32", CredentialApi::class.java, W32APIOptions.UNICODE_OPTIONS)

internal val ownPid = ProcessHandle.current().pid().toInt()

internal data class ScreenPoint(val x: Int, val y: Int) {
    val packed: Long get() = (y.toLong() shl 32) or (x.toLong() and 0xFFFFFFFFL)
}

internal fun pointerLocation(): ScreenPoint {
    val point = IntArray(2)
    user32.GetCursorPos(point)
    return ScreenPoint(point[0], point[1])
}

internal fun pidOf(window: Pointer): Int = IntByReference().also { user32.GetWindowThreadProcessId(window, it) }.value

internal fun foregroundPid(): Int? = user32.GetForegroundWindow()?.let(::pidOf)

internal fun isKeyDown(key: Int): Boolean = user32.GetAsyncKeyState(key).toInt() and 0x8000 != 0

internal fun wideString(text: String): Memory = Memory((text.length + 1) * 2L).apply { setWideString(0, text) }
