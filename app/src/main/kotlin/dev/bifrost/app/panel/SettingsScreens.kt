package dev.bifrost.app.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.bifrost.app.LoginItemStatus
import dev.bifrost.app.ui.BifrostIcon
import dev.bifrost.app.ui.CardRow
import dev.bifrost.app.ui.Divider
import dev.bifrost.app.ui.Icon
import dev.bifrost.app.ui.IconButton
import dev.bifrost.app.ui.Label
import dev.bifrost.app.ui.LinkButton
import dev.bifrost.app.ui.Palette
import dev.bifrost.app.ui.SectionLabel
import dev.bifrost.app.ui.TitleAndDetail
import dev.bifrost.app.ui.Toggle
import dev.bifrost.core.AppRef
import dev.bifrost.core.EngineKind
import dev.bifrost.core.ScopeMode

@Composable
fun AppsScreen(state: PanelState, actions: PanelActions) {
    val scope = state.settings.scope
    val listedIds = scope.listed.map { it.bundleId }.toSet()
    val candidates = (listOfNotNull(state.activeApp) + state.runningApps).distinctBy { it.bundleId }.filterNot { it.bundleId in listedIds }
    val onlySelected = scope.mode == ScopeMode.ONLY_SELECTED
    SubScreen("Onde funciona", Screen.Home, actions) {
        ModeSelector(scope.mode) { mode -> actions.change { it.copy(scope = it.scope.copy(mode = mode)) } }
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

@Composable
private fun ModeSelector(selected: ScopeMode, onSelect: (ScopeMode) -> Unit) {
    val labels = mapOf(ScopeMode.ONLY_SELECTED to "Só nos escolhidos", ScopeMode.ALL_EXCEPT_SELECTED to "Em todos, exceto")
    Row(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(Palette.Card).padding(4.dp)) {
        labels.forEach { (mode, label) ->
            Box(
                Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (mode == selected) Palette.Segment else Palette.Card).clickable { onSelect(mode) },
                contentAlignment = Alignment.Center,
            ) {
                Label(label, 14, FontWeight.SemiBold, if (mode == selected) Palette.Text else Palette.TextMuted)
            }
        }
    }
}

@Composable
fun AgentScreen(state: PanelState, actions: PanelActions) {
    val selected = state.settings.engine
    SubScreen("Agente de IA", Screen.Home, actions) {
        SectionLabel("CLIs locais", Modifier.padding(bottom = 10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            EngineKind.entries.forEach { kind ->
                val installed = kind in state.installedEngines
                CardRow(
                    onClick = if (installed) ({ actions.change { it.copy(engine = kind) } }) else null,
                    background = if (kind == selected) Palette.CardSelected else Palette.Card,
                ) {
                    Icon(BifrostIcon.TERMINAL, if (installed) Palette.Lilac else Palette.TextMuted)
                    TitleAndDetail(kind.label, if (installed) kind.command else "Não encontrada neste computador")
                    if (kind == selected) Icon(BifrostIcon.CHECK, Palette.Mint)
                }
            }
        }
        Divider(Modifier.padding(vertical = 22.dp))
        Label("O Bifrost define as instruções do agente.", 13, FontWeight.SemiBold)
        Label("A CLI pode enviar o texto ao provedor de IA.", 13, color = Palette.TextMuted, modifier = Modifier.padding(top = 7.dp, bottom = 18.dp))
        ConnectionRow(state.connection, actions)
    }
}

@Composable
private fun ConnectionRow(connection: ConnectionTest, actions: PanelActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val (text, color) = when (connection) {
            ConnectionTest.Idle -> "" to Palette.TextMuted
            ConnectionTest.Running -> "Testando…" to Palette.TextMuted
            is ConnectionTest.Succeeded -> "Conectado em ${connection.milliseconds} ms" to Palette.Mint
            is ConnectionTest.Failed -> connection.message to Palette.Danger
        }
        Label(text, 13, FontWeight.SemiBold, color, Modifier.weight(1f), maxLines = 3)
        if (connection != ConnectionTest.Running) LinkButton("Testar conexão", onClick = actions::testConnection)
    }
}

@Composable
fun PreferencesScreen(state: PanelState, actions: PanelActions) {
    SubScreen("Preferências", Screen.Home, actions) {
        CardRow(minHeight = 72.dp) {
            TitleAndDetail("Abrir junto com o Mac", loginItemDetail(state.loginItem))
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

private fun loginItemDetail(status: LoginItemStatus) = when (status) {
    LoginItemStatus.NEEDS_APPROVAL -> "Aprove em Ajustes > Geral > Itens de Início"
    LoginItemStatus.ENABLED -> "O Bifrost fica pronto ao ligar o Mac"
    LoginItemStatus.DISABLED -> "Desligado"
}
