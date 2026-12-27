package dev.bifrost.app.panel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.bifrost.app.platform.LoginItemStatus
import dev.bifrost.app.platform.PlatformLabels
import dev.bifrost.core.ApiConfig
import dev.bifrost.core.AppRef
import dev.bifrost.core.CliModel
import dev.bifrost.core.CustomCli
import dev.bifrost.core.EngineConfig
import dev.bifrost.core.EngineKind
import dev.bifrost.core.Settings
import dev.bifrost.core.TextAction
import dev.bifrost.core.TranslationRule

sealed interface Screen {
    data object Home : Screen
    data class Rule(val editing: TranslationRule?) : Screen
    data object Actions : Screen
    data class ActionEditor(val editing: TextAction?) : Screen
    data object Agent : Screen
    data object AgentApi : Screen
    data class CliEditor(val editing: CustomCli?) : Screen
    data class Model(val kind: EngineKind) : Screen
    data object Apps : Screen
    data object Preferences : Screen
}

val Screen.keepsOpenWithoutFocus: Boolean
    get() = this is Screen.ActionEditor || this is Screen.CliEditor || this is Screen.Model || this is Screen.Rule || this == Screen.AgentApi

data class ApiDraft(val baseUrl: String = "", val model: String = "", val key: String = "") {
    val config get() = ApiConfig(baseUrl.trim(), model.trim())
}

sealed interface ConnectionTest {
    data object Idle : ConnectionTest
    data object Running : ConnectionTest
    data class Succeeded(val milliseconds: Long) : ConnectionTest
    data class Failed(val message: String) : ConnectionTest
}

class PanelState(val labels: PlatformLabels) {
    var screen by mutableStateOf<Screen>(Screen.Home)
    var settings by mutableStateOf(Settings())
    var activeApp by mutableStateOf<AppRef?>(null)
    var runningApps by mutableStateOf<List<AppRef>>(emptyList())
    var installedCommands by mutableStateOf<Set<EngineConfig>>(emptySet())
    var apiDraft by mutableStateOf(ApiDraft())
    var hasStoredKey by mutableStateOf(false)
    var models by mutableStateOf<List<String>>(emptyList())
    var codexModels by mutableStateOf<List<CliModel>>(emptyList())
    var loginItem by mutableStateOf(LoginItemStatus.DISABLED)
    var connection by mutableStateOf<ConnectionTest>(ConnectionTest.Idle)
}

interface PanelActions {
    fun change(transform: (Settings) -> Settings)
    fun open(screen: Screen)
    fun testConnection(config: EngineConfig)
    fun editApi(draft: ApiDraft)
    fun testApi()
    fun loadModels()
    fun connectApi()
    fun forgetApiKey()
    fun setLoginItem(enabled: Boolean)
    fun close()
    fun quit()
}
