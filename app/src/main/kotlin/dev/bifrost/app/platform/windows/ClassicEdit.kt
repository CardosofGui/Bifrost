package dev.bifrost.app.platform.windows

import com.sun.jna.Memory
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference

private const val GET_TEXT = 0x000D
private const val GET_TEXT_LENGTH = 0x000E
private const val GET_SELECTION = 0x00B0
private const val ABORT_IF_HUNG = 2
private const val TIMEOUT_MILLIS = 200
private const val MAX_FIELD_LENGTH = 2_000_000L

internal fun selectedTextOf(field: Pointer): String? {
    val start = IntByReference()
    val end = IntByReference()
    send(field, GET_SELECTION, start.pointer, end.pointer) ?: return null
    val length = send(field, GET_TEXT_LENGTH, null, null) ?: return null
    if (start.value >= end.value || end.value > length || length > MAX_FIELD_LENGTH) return null
    return Memory((length + 1) * 2).use { text ->
        text.clear()
        send(field, GET_TEXT, Pointer(length + 1), text) ?: return null
        text.getWideString(0).takeIf { it.length >= end.value }?.substring(start.value, end.value)?.takeIf(String::isNotBlank)
    }
}

private fun send(window: Pointer, message: Int, first: Pointer?, second: Pointer?): Long? {
    val result = PointerByReference()
    user32.SendMessageTimeoutW(window, message, first, second, ABORT_IF_HUNG, TIMEOUT_MILLIS, result) ?: return null
    return Pointer.nativeValue(result.value)
}
