package dev.bifrost.app

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import dev.bifrost.core.AppRef
import dev.bifrost.core.Language
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

enum class WatchEvent { SELECTION_MAY_HAVE_CHANGED, USER_INTERACTED, ACTIVE_APP_CHANGED }

enum class ReplaceMethod { FAILED, DIRECT, PASTE }

@Serializable
data class ActiveApp(val pid: Int, val bundleId: String, val name: String) {
    val ref get() = AppRef(bundleId, name)
}

@Serializable
data class Selection(
    val text: String,
    val pid: Int,
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val editable: Boolean,
)

internal fun interface WatchCallback : Callback {
    fun invoke(event: Int)
}

internal interface BifrostLibrary : Library {
    fun bf_is_trusted(prompt: Byte): Byte
    fun bf_active_app(): Pointer?
    fun bf_prepare_app(pid: Int)
    fun bf_detect_language(text: String, supported: String, preferred: String): Pointer?
    fun bf_read_selection(pid: Int, allowCopy: Byte): Pointer?
    fun bf_free(pointer: Pointer)
    fun bf_replace_selection(text: String, pid: Int, forcePaste: Byte): Int
    fun bf_copy(text: String)
    fun bf_watch(callback: WatchCallback)
}

object MacPlatform {
    private val library = Native.load(
        File(System.getProperty("compose.application.resources.dir"), "libbifrost.dylib").path,
        BifrostLibrary::class.java,
        mapOf(Library.OPTION_STRING_ENCODING to "UTF-8"),
    )
    private var activeCallback: WatchCallback? = null

    fun isTrusted(prompt: Boolean = false) = library.bf_is_trusted(prompt.toNative()) != 0.toByte()

    fun activeApp(): ActiveApp? = library.bf_active_app().consume()?.let { Json.decodeFromString<ActiveApp>(it) }

    fun prepare(app: ActiveApp) = library.bf_prepare_app(app.pid)

    fun readSelection(app: ActiveApp, allowCopy: Boolean): Selection? =
        library.bf_read_selection(app.pid, allowCopy.toNative()).consume()?.let { Json.decodeFromString<Selection>(it) }

    fun detectLanguage(text: String, preferred: Collection<Language>): Language? =
        library.bf_detect_language(text, Language.entries.codes(), preferred.codes()).consume()?.let(Language::fromCode)

    fun replace(selection: Selection, text: String): ReplaceMethod =
        ReplaceMethod.entries[library.bf_replace_selection(text, selection.pid, false.toNative())]

    fun copy(text: String) = library.bf_copy(text)

    fun watch(onEvent: (WatchEvent) -> Unit) {
        val callback = WatchCallback { onEvent(WatchEvent.entries[it]) }
        activeCallback = callback
        library.bf_watch(callback)
    }

    private fun Pointer?.consume(): String? {
        val pointer = this ?: return null
        return try {
            pointer.getString(0, "UTF-8")
        } finally {
            library.bf_free(pointer)
        }
    }

    private fun Collection<Language>.codes() = joinToString(",") { it.code }

    private fun Boolean.toNative(): Byte = if (this) 1 else 0
}
