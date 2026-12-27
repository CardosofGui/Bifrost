package dev.bifrost.app.panel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.bifrost.app.LoginItemStatus
import dev.bifrost.core.AppRef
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
    data object Apps : Screen
    data object Preferences : Screen
}

sealed interface ConnectionTest {
    data object Idle : ConnectionTest
    data object Running : ConnectionTest
    data class Succeeded(val milliseconds: Long) : ConnectionTest
    data class Failed(val message: String) : ConnectionTest
}

class PanelState {
    var screen by mutableStateOf<Screen>(Screen.Home)
    var settings by mutableStateOf(Settings())
    var activeApp by mutableStateOf<AppRef?>(null)
    var runningApps by mutableStateOf<List<AppRef>>(emptyList())
    var installedEngines by mutableStateOf<Set<EngineKind>>(emptySet())
    var loginItem by mutableStateOf(LoginItemStatus.DISABLED)
    var connection by mutableStateOf<ConnectionTest>(ConnectionTest.Idle)
}

interface PanelActions {
    fun change(transform: (Settings) -> Settings)
    fun open(screen: Screen)
    fun testConnection()
    fun setLoginItem(enabled: Boolean)
    fun close()
    fun quit()
}
