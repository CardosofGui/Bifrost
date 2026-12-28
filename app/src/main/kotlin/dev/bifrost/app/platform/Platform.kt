package dev.bifrost.app.platform

import dev.bifrost.app.platform.windows.WindowsPlatform
import dev.bifrost.core.AppRef
import dev.bifrost.core.Language
import dev.bifrost.core.isWindows
import kotlinx.serialization.Serializable
import java.awt.Window
import java.nio.file.Path

enum class WatchEvent { SELECTION_MAY_HAVE_CHANGED, USER_INTERACTED, ACTIVE_APP_CHANGED, SHORTCUT_PRESSED, SELECTED_ALL }

enum class LoginItemStatus { DISABLED, ENABLED, NEEDS_APPROVAL }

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

enum class PlatformLabels(
    val shortcut: String,
    val openAtLogin: String,
    val openAtLoginEnabled: String,
    val openAtLoginNeedsApproval: String,
    val secretStore: String,
    val clipboardNote: String,
) {
    MAC(
        "⌥ Espaço", "Abrir junto com o Mac", "O Bifrost fica pronto ao ligar o Mac",
        "Aprove em Ajustes > Geral > Itens de Início", "Keychain do Mac",
        "Gerenciadores de área de transferência podem guardar esses trechos.",
    ),
    WINDOWS(
        "Ctrl + Alt + Espaço", "Abrir junto com o Windows", "O Bifrost fica pronto ao ligar o PC",
        "Ative em Configurações > Aplicativos > Inicialização", "Gerenciador de Credenciais",
        "O histórico do Windows (Win + V) pode guardar esses trechos.",
    ),
}

interface Platform {
    val settingsFile: Path
    val labels: PlatformLabels
    val opensPanelAtBottom: Boolean

    fun isTrusted(prompt: Boolean = false): Boolean
    fun activeApp(): ActiveApp?
    fun runningApps(): List<ActiveApp>
    fun activate(window: Window)
    fun keepUnfocused(window: Window)
    fun takeKeyboard(window: Window): (returnFocus: Boolean) -> Unit
    fun isAlreadyRunning(): Boolean
    fun loginItemStatus(): LoginItemStatus
    fun setLoginItem(enabled: Boolean): Boolean
    fun onShortcut(action: () -> Unit)
    fun apiKey(origin: String): String?
    fun saveApiKey(origin: String, key: String): Boolean
    fun deleteApiKey(origin: String)
    fun prepare(app: ActiveApp)
    fun readSelection(app: ActiveApp, allowCopy: Boolean, preferCopy: Boolean = false): Selection?
    fun detectLanguage(text: String, preferred: Collection<Language>): Language?
    fun replace(selection: Selection, text: String): ReplaceMethod
    fun copy(text: String)
    fun watch(onEvent: (WatchEvent) -> Unit)
}

fun currentPlatform(): Platform = if (isWindows) WindowsPlatform else MacPlatform
