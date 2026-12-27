package dev.bifrost.app.platform.windows

import com.sun.jna.Pointer
import com.sun.jna.WString

private const val MAX_SNAPSHOT_BYTES = 64L * 1024 * 1024

internal class ClipboardFormat(val id: Int, val data: ByteArray)

internal class ClipboardSnapshot(val formats: List<ClipboardFormat>, val isComplete: Boolean)

internal class WindowsClipboard(private val owner: () -> Pointer?) {
    private val hiddenFromHistory by lazy { user32.RegisterClipboardFormatW(WString("ExcludeClipboardContentFromMonitorProcessing")) }

    val changeCount: Int get() = user32.GetClipboardSequenceNumber()

    fun snapshot(): ClipboardSnapshot? = whileOpen {
        val formats = generateSequence(user32.EnumClipboardFormats(0)) { user32.EnumClipboardFormats(it) }.takeWhile { it != 0 }.toList()
        val saved = mutableListOf<ClipboardFormat>()
        var total = 0L
        var complete = true
        for (format in formats.filterNot { isDerived(it, formats) }) {
            val data = if (isMemory(format)) bytesOf(format, MAX_SNAPSHOT_BYTES - total) else null
            if (data == null) complete = false else saved += ClipboardFormat(format, data)
            total += data?.size ?: 0
        }
        ClipboardSnapshot(saved, complete)
    }

    fun restore(snapshot: ClipboardSnapshot): Boolean {
        if (snapshot.formats.isEmpty() && !snapshot.isComplete) return false
        return whileOpen(RESTORE_ATTEMPTS) {
            user32.EmptyClipboard()
            snapshot.formats.forEach { put(it.id, it.data) }
            if (snapshot.formats.isNotEmpty()) put(hiddenFromHistory, ByteArray(4))
            true
        } ?: false
    }

    fun text(): String? = whileOpen { bytesOf(UNICODE_TEXT, MAX_SNAPSHOT_BYTES)?.toString(Charsets.UTF_16LE)?.substringBefore('\u0000')?.normalized() }

    fun setText(text: String, temporary: Boolean): Boolean = whileOpen {
        user32.EmptyClipboard()
        val windowsText = text.normalized().replace("\n", "\r\n") + '\u0000'
        if (temporary) put(hiddenFromHistory, ByteArray(4))
        put(UNICODE_TEXT, windowsText.toByteArray(Charsets.UTF_16LE))
    } ?: false

    private fun <T> whileOpen(attempts: Int = 20, action: () -> T): T? {
        repeat(attempts) {
            if (user32.OpenClipboard(owner())) {
                try {
                    return action()
                } finally {
                    user32.CloseClipboard()
                }
            }
            Thread.sleep(10)
        }
        return null
    }

    private fun bytesOf(format: Int, limit: Long): ByteArray? {
        val handle = user32.GetClipboardData(format) ?: return null
        val size = kernel32.GlobalSize(handle)
        if (size !in 1..limit) return null
        val content = kernel32.GlobalLock(handle) ?: return null
        return try {
            content.getByteArray(0, size.toInt())
        } finally {
            kernel32.GlobalUnlock(handle)
        }
    }

    private fun put(format: Int, data: ByteArray): Boolean {
        val handle = kernel32.GlobalAlloc(MOVEABLE, data.size.toLong()) ?: return false
        val content = kernel32.GlobalLock(handle)
        content?.write(0, data, 0, data.size)
        kernel32.GlobalUnlock(handle)
        if (content != null && user32.SetClipboardData(format, handle) != null) return true
        kernel32.GlobalFree(handle)
        return false
    }

    private fun isDerived(format: Int, all: List<Int>) = when (format) {
        DEVICE_INDEPENDENT_BITMAP, BITMAP_V5 -> format != all.first { it == DEVICE_INDEPENDENT_BITMAP || it == BITMAP_V5 }
        BITMAP, PALETTE -> DEVICE_INDEPENDENT_BITMAP in all || BITMAP_V5 in all
        else -> format >= FIRST_REGISTERED && nameOf(format) in oleBookkeeping
    }

    private fun isMemory(format: Int) = format != BITMAP && format != PALETTE && format != METAFILE && format != ENHANCED_METAFILE &&
        format !in PRIVATE_FORMATS

    private fun nameOf(format: Int): String {
        val name = CharArray(128)
        return String(name, 0, user32.GetClipboardFormatNameW(format, name, name.size))
    }

    private companion object {
        const val RESTORE_ATTEMPTS = 100
        const val MOVEABLE = 2
        const val BITMAP = 2
        const val METAFILE = 3
        const val DEVICE_INDEPENDENT_BITMAP = 8
        const val PALETTE = 9
        const val UNICODE_TEXT = 13
        const val ENHANCED_METAFILE = 14
        const val BITMAP_V5 = 17
        const val FIRST_REGISTERED = 0xC000
        val PRIVATE_FORMATS = 0x80..0x3FF
        val oleBookkeeping = setOf("DataObject", "Ole Private Data")
    }
}
