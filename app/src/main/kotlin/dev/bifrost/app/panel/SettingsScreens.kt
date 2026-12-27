package dev.bifrost.app.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.bifrost.app.platform.LoginItemStatus
import dev.bifrost.app.platform.PlatformLabels
import dev.bifrost.app.ui.BifrostIcon
import dev.bifrost.app.ui.CardRow
import dev.bifrost.app.ui.IconButton
import dev.bifrost.app.ui.Label
import dev.bifrost.app.ui.LinkButton
import dev.bifrost.app.ui.Palette
import dev.bifrost.app.ui.SectionLabel
import dev.bifrost.app.ui.SegmentedControl
import dev.bifrost.app.ui.TitleAndDetail
import dev.bifrost.app.ui.Toggle
import dev.bifrost.core.AppRef
import dev.bifrost.core.ScopeMode

@Composable
fun AppsScreen(state: PanelState, actions: PanelActions) {
    val scope = state.settings.scope
    val listedIds = scope.listed.map { it.bundleId }.toSet()
    val candidates = (listOfNotNull(state.activeApp) + state.runningApps).distinctBy { it.bundleId }.filterNot { it.bundleId in listedIds }
    val onlySelected = scope.mode == ScopeMode.ONLY_SELECTED
    SubScreen("Onde funciona", Screen.Home, actions) {
        SegmentedControl(scopeModes, scope.mode) { mode -> actions.change { it.copy(scope = it.scope.copy(mode = mode)) } }
        Label(
            if (onlySelected) "Fora destes apps, o Bifrost não lê a sua seleção." else "Nestes apps, o Bifrost não lê a sua seleção.",
            12, color = Palette.TextMuted, modifier = Modifier.padding(top = 12.dp, bottom = 20.dp),
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            SectionLabel(if (onlySelected) "Apps escolhidos" else "Exceções")
            if (scope.listed.isEmpty()) Label("Adicione um app da lista abaixo.", 13, color = Palette.TextMuted)
            scope.listed.sortedBy { it.name.lowercase() }.forEach { app ->
                AppRow(app, BifrostIcon.CLOSE, "Remover ${app.name}", Palette.TextMuted) {
                    actions.change { it.copy(scope = it.scope.withoutApp(app)) }
                }
            }
            SectionLabel("Abertos agora", Modifier.padding(top = 14.dp))
            if (candidates.isEmpty()) Label("Abra um app para ele aparecer aqui.", 13, color = Palette.TextMuted)
            candidates.forEach { app ->
                AppRow(app, BifrostIcon.PLUS, "Adicionar ${app.name}", Palette.Lilac) {
                    actions.change { it.copy(scope = it.scope.withAllowed(app, onlySelected)) }
                }
            }
        }
    }
}

@Composable
private fun AppRow(app: AppRef, icon: BifrostIcon, description: String, color: Color, onClick: () -> Unit) {
    CardRow(minHeight = 46.dp) {
        Label(app.name, modifier = Modifier.weight(1f))
        IconButton(icon, description, color, onClick)
    }
}

private val scopeModes = listOf(ScopeMode.ONLY_SELECTED to "Só nos escolhidos", ScopeMode.ALL_EXCEPT_SELECTED to "Em todos, exceto")

@Composable
fun PreferencesScreen(state: PanelState, actions: PanelActions) {
    SubScreen("Preferências", Screen.Home, actions) {
        CardRow(minHeight = 72.dp) {
            TitleAndDetail(state.labels.openAtLogin, loginItemDetail(state.loginItem, state.labels))
            Toggle(state.loginItem != LoginItemStatus.DISABLED, actions::setLoginItem)
        }
        Spacer(Modifier.height(9.dp))
        CardRow(minHeight = 72.dp) {
            TitleAndDetail("Ler mensagens copiando", "Necessário em apps como o Slack")
            Toggle(state.settings.readByCopying) { on -> actions.change { it.copy(readByCopying = on) } }
        }
        Label(
            "Sua área de transferência é restaurada em seguida. Gerenciadores de área de transferência podem guardar esses trechos.",
            12, color = Palette.TextMuted, modifier = Modifier.padding(top = 12.dp), maxLines = 3,
        )
        Spacer(Modifier.weight(1f))
        LinkButton("Sair do Bifrost", BifrostIcon.POWER, Palette.Danger, onClick = actions::quit)
    }
}

private fun loginItemDetail(status: LoginItemStatus, labels: PlatformLabels) = when (status) {
    LoginItemStatus.NEEDS_APPROVAL -> labels.openAtLoginNeedsApproval
    LoginItemStatus.ENABLED -> labels.openAtLoginEnabled
    LoginItemStatus.DISABLED -> "Desligado"
}
