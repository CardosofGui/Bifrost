package dev.bifrost.app.platform.windows

import com.sun.jna.Memory

internal const val SYNTHETIC_MARK = 0x42464F53
internal const val VK_SHIFT = 0x10
internal const val VK_CONTROL = 0x11
internal const val VK_ALT = 0x12
internal const val VK_V = 0x56
internal const val VK_INSERT = 0x2D
private const val VK_LEFT_WINDOWS = 0x5B
private const val VK_RIGHT_WINDOWS = 0x5C
private const val INPUT_SIZE = 40
private const val INPUT_KEYBOARD = 1
private const val KEY_EXTENDED = 1
private const val KEY_UP = 2
private const val MODIFIER_WAIT_ATTEMPTS = 40

internal fun pressWithControl(key: Int, target: Int): Boolean {
    if (!waitForModifiersReleased() || WindowsApps.active()?.pid != target) return false
    val extended = if (key == VK_INSERT) KEY_EXTENDED else 0
    val strokes = listOf(VK_CONTROL to 0, key to extended, key to (extended or KEY_UP), VK_CONTROL to KEY_UP)
    Memory(strokes.size.toLong() * INPUT_SIZE).use { inputs ->
        inputs.clear()
        strokes.forEachIndexed { index, (code, flags) ->
            val offset = index.toLong() * INPUT_SIZE
            inputs.setInt(offset, INPUT_KEYBOARD)
            inputs.setShort(offset + 8, code.toShort())
            inputs.setInt(offset + 12, flags)
            inputs.setLong(offset + 24, SYNTHETIC_MARK.toLong())
        }
        return user32.SendInput(strokes.size, inputs, INPUT_SIZE) == strokes.size
    }
}

private fun waitForModifiersReleased(): Boolean {
    repeat(MODIFIER_WAIT_ATTEMPTS) {
        if (listOf(VK_SHIFT, VK_CONTROL, VK_ALT, VK_LEFT_WINDOWS, VK_RIGHT_WINDOWS).none(::isKeyDown)) return true
        Thread.sleep(10)
    }
    return false
}
