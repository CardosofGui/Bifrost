package dev.bifrost.app.platform

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import dev.bifrost.core.Language
import kotlinx.serialization.json.Json
import java.awt.Window
import java.io.File
import kotlin.io.path.Path

internal fun interface WatchCallback : Callback {
    fun invoke(event: Int)
}

internal interface BifrostLibrary : Library {
    fun bf_is_trusted(prompt: Byte): Byte
    fun bf_active_app(): Pointer?
    fun bf_running_apps(): Pointer?
    fun bf_activate()
    fun bf_activate_app(pid: Int)
    fun bf_is_already_running(): Byte
    fun bf_login_item_status(): Int
    fun bf_set_login_item(enabled: Byte): Byte
    fun bf_register_shortcut(callback: WatchCallback)
    fun bf_read_secret(account: String): Pointer?
    fun bf_save_secret(account: String, secret: String): Byte
    fun bf_delete_secret(account: String)
    fun bf_prepare_app(pid: Int)
    fun bf_detect_language(text: String, supported: String, preferred: String): Pointer?
    fun bf_read_selection(pid: Int, allowCopy: Byte, preferCopy: Byte): Pointer?
    fun bf_free(pointer: Pointer)
    fun bf_replace_selection(text: String, pid: Int, forcePaste: Byte): Int
    fun bf_copy(text: String)
    fun bf_watch(callback: WatchCallback)
}

object MacPlatform : Platform {
    override val settingsFile = Path(System.getProperty("user.home"), "Library", "Application Support", "Bifrost", "settings.json")
    override val labels = PlatformLabels.MAC
    override val opensPanelAtBottom = false

    private val library = Native.load(
        File(System.getProperty("compose.application.resources.dir"), "libbifrost.dylib").path,
        BifrostLibrary::class.java,
        mapOf(Library.OPTION_STRING_ENCODING to "UTF-8"),
    )
    private var activeCallback: WatchCallback? = null
    private var shortcutCallback: WatchCallback? = null

    override fun isTrusted(prompt: Boolean) = library.bf_is_trusted(prompt.toNative()) != 0.toByte()

    override fun activeApp(): ActiveApp? = library.bf_active_app().consume()?.let { Json.decodeFromString<ActiveApp>(it) }

    override fun runningApps(): List<ActiveApp> =
        library.bf_running_apps().consume()?.let { Json.decodeFromString<List<ActiveApp>>(it) }.orEmpty()

    override fun activate(window: Window) = library.bf_activate()

    override fun keepUnfocused(window: Window) = Unit

    override fun takeKeyboard(window: Window): (Boolean) -> Unit {
        val previous = activeApp()
        window.focusableWindowState = true
        library.bf_activate()
        window.toFront()
        window.requestFocus()
        return { returnFocus ->
            if (returnFocus && previous != null) library.bf_activate_app(previous.pid)
            window.focusableWindowState = false
        }
    }

    override fun isAlreadyRunning() = library.bf_is_already_running() != 0.toByte()

    override fun loginItemStatus(): LoginItemStatus = LoginItemStatus.entries[library.bf_login_item_status()]

    override fun setLoginItem(enabled: Boolean): Boolean = library.bf_set_login_item(enabled.toNative()) != 0.toByte()

    override fun onShortcut(action: () -> Unit) {
        val callback = WatchCallback { action() }
        shortcutCallback = callback
        library.bf_register_shortcut(callback)
    }

    override fun apiKey(origin: String): String? = library.bf_read_secret(origin).consume()

    override fun saveApiKey(origin: String, key: String): Boolean = library.bf_save_secret(origin, key) != 0.toByte()

    override fun deleteApiKey(origin: String) = library.bf_delete_secret(origin)

    override fun prepare(app: ActiveApp) = library.bf_prepare_app(app.pid)

    override fun readSelection(app: ActiveApp, allowCopy: Boolean, preferCopy: Boolean): Selection? =
        library.bf_read_selection(app.pid, allowCopy.toNative(), preferCopy.toNative()).consume()?.let { Json.decodeFromString<Selection>(it) }

    override fun detectLanguage(text: String, preferred: Collection<Language>): Language? =
        library.bf_detect_language(text, Language.entries.codes(), preferred.codes()).consume()?.let(Language::fromCode)

    override fun replace(selection: Selection, text: String): ReplaceMethod =
        ReplaceMethod.entries[library.bf_replace_selection(text, selection.pid, false.toNative())]

    override fun copy(text: String) = library.bf_copy(text)

    override fun watch(onEvent: (WatchEvent) -> Unit) {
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
