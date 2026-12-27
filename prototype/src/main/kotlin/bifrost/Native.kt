package bifrost

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

enum class WatchEvent { SELECTION_MAY_HAVE_CHANGED, USER_INTERACTED, ACTIVE_APP_CHANGED }

fun interface WatchCallback : Callback {
    fun invoke(event: Int)
}

interface BifrostLibrary : Library {
    fun bf_is_trusted(prompt: Byte): Byte
    fun bf_frontmost_pid(): Int
    fun bf_read_selection(allowCopy: Byte): Pointer?
    fun bf_free(pointer: Pointer)
    fun bf_replace_selection(text: String, pid: Int, forcePaste: Byte): Int
    fun bf_watch(callback: WatchCallback)
    fun bf_copy(text: String)
    fun bf_diagnose()
    fun bf_click(x: Double, y: Double)
}

@Serializable
data class Selection(
    val text: String,
    val app: String,
    val pid: Int,
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val editable: Boolean,
)

enum class ReplaceMethod { FAILED, DIRECT, PASTE }

object MacPlatform {
    private val library = Native.load(
        File(System.getProperty("compose.application.resources.dir"), "libbifrost.dylib").path,
        BifrostLibrary::class.java,
        mapOf(Library.OPTION_STRING_ENCODING to "UTF-8"),
    )
    private var activeCallback: WatchCallback? = null

    fun isTrusted(prompt: Boolean = false) = library.bf_is_trusted(prompt.toNative()) != 0.toByte()

    fun frontmostPid() = library.bf_frontmost_pid()

    fun readSelection(allowCopy: Boolean = false): Selection? {
        val pointer = library.bf_read_selection(allowCopy.toNative()) ?: return null
        return try {
            Json.decodeFromString<Selection>(pointer.getString(0, "UTF-8"))
        } finally {
            library.bf_free(pointer)
        }
    }

    fun replace(selection: Selection, text: String, forcePaste: Boolean = false): ReplaceMethod =
        ReplaceMethod.entries[library.bf_replace_selection(text, selection.pid, forcePaste.toNative())]

    fun watch(onEvent: (WatchEvent) -> Unit) {
        val callback = WatchCallback { onEvent(WatchEvent.entries[it]) }
        activeCallback = callback
        library.bf_watch(callback)
    }

    fun diagnose() = library.bf_diagnose()

    fun copy(text: String) = library.bf_copy(text)

    fun click(x: Double, y: Double) = library.bf_click(x, y)

    private fun Boolean.toNative(): Byte = if (this) 1 else 0
}
