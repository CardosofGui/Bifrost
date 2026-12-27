package dev.bifrost.app.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.bifrost.app.ui.BifrostIcon
import dev.bifrost.app.ui.CardRow
import dev.bifrost.app.ui.Divider
import dev.bifrost.app.ui.Icon
import dev.bifrost.app.ui.IconButton
import dev.bifrost.app.ui.Label
import dev.bifrost.app.ui.Palette
import dev.bifrost.app.ui.SectionLabel
import dev.bifrost.app.ui.TitleAndDetail
import dev.bifrost.app.ui.Toggle
import dev.bifrost.core.AppScope
import dev.bifrost.core.EngineConfig
import dev.bifrost.core.EngineKind
import dev.bifrost.core.ScopeMode
import dev.bifrost.core.Settings
import dev.bifrost.core.TranslationRule

const val PANEL_WIDTH = 422
const val PANEL_HEIGHT = 712

@Composable
fun PanelContent(state: PanelState, actions: PanelActions) {
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxSize().clip(shape).background(Palette.Background).border(1.dp, Palette.Border, shape)) {
        when (val screen = state.screen) {
            Screen.Home -> HomeScreen(state, actions)
            is Screen.Rule -> RuleScreen(screen.editing, actions)
            Screen.Actions -> ActionsScreen(state.settings, actions)
            is Screen.ActionEditor -> ActionEditorScreen(screen.editing, actions)
            Screen.Agent -> AgentScreen(state, actions)
            Screen.AgentApi -> AgentApiScreen(state, actions)
            is Screen.CliEditor -> CliEditorScreen(screen.editing, actions)
            is Screen.Model -> ModelScreen(screen.kind, state, actions)
            Screen.Apps -> AppsScreen(state, actions)
            Screen.Preferences -> PreferencesScreen(state, actions)
        }
    }
}

@Composable
fun SubScreen(title: String, back: Screen, actions: PanelActions, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 23.dp).padding(bottom = 28.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(BifrostIcon.ARROW_LEFT, "Voltar", Palette.Text) { actions.open(back) }
            Label(title, 19, FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp).weight(1f))
            IconButton(BifrostIcon.CLOSE, "Fechar", onClick = actions::close)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun HomeScreen(state: PanelState, actions: PanelActions) {
    val settings = state.settings
    Column(Modifier.fillMaxSize().padding(horizontal = 23.dp).padding(top = 16.dp, bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(BifrostIcon.RAINBOW, size = 32.dp)
            Label("Bifrost", 24, FontWeight.Bold, modifier = Modifier.padding(start = 12.dp).weight(1f))
            IconButton(BifrostIcon.SLIDERS, "Preferências") { actions.open(Screen.Preferences) }
        }
        Spacer(Modifier.height(20.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            StatusCard(settings, actions)
            RulesSection(settings.rules, actions)
            HomeSection("Onde funciona", BifrostIcon.APPS, scopeTitle(settings.scope), scopeDetail(settings.scope)) { actions.open(Screen.Apps) }
            HomeSection("Ações de texto", BifrostIcon.SPARKLES, "Melhorar escrita", actionsDetail(settings)) { actions.open(Screen.Actions) }
            HomeSection("Agente de IA", BifrostIcon.TERMINAL, settings.engineLabel, agentDetail(state)) {
                actions.open(if (settings.engine == EngineKind.API) Screen.AgentApi else Screen.Agent)
            }
        }
        Label("${state.labels.shortcut}   para abrir o Bifrost", 12, color = Palette.TextMuted, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp))
    }
}

@Composable
private fun StatusCard(settings: Settings, actions: PanelActions) {
    CardRow(minHeight = 75.dp) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(if (settings.enabled) Palette.Mint else Palette.ToggleOff, CircleShape))
                Label(if (settings.enabled) "Bifrost ativo" else "Bifrost pausado", 15, FontWeight.SemiBold)
            }
            Label("Oferecer ações ao selecionar texto", 13, color = Palette.TextMuted)
        }
        Toggle(settings.enabled) { on -> actions.change { it.copy(enabled = on) } }
    }
}

@Composable
private fun RulesSection(rules: List<TranslationRule>, actions: PanelActions) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionLabel("Tradução automática por idioma", Modifier.weight(1f))
        IconButton(BifrostIcon.PLUS, "Nova regra", Palette.Lilac) { actions.open(Screen.Rule(null)) }
    }
    Column(Modifier.clip(RoundedCornerShape(14.dp)).background(Palette.Card)) {
        rules.forEachIndexed { index, rule ->
            if (index > 0) Divider(Modifier.padding(horizontal = 16.dp))
            RuleRow(rule) { actions.open(Screen.Rule(rule)) }
        }
        if (rules.isEmpty()) Label("Crie uma regra para receber sugestões", 13, color = Palette.TextMuted, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun RuleRow(rule: TranslationRule, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(54.dp).clickable(onClick = onClick).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(rule.source.label, modifier = Modifier.width(118.dp))
        Icon(BifrostIcon.ARROW_RIGHT)
        Label(rule.target.label, modifier = Modifier.padding(start = 34.dp).weight(1f))
        Icon(BifrostIcon.CHEVRON_RIGHT, Palette.TextMuted, 16.dp)
    }
}

@Composable
private fun HomeSection(label: String, icon: BifrostIcon, title: String, detail: String, onClick: () -> Unit) {
    SectionLabel(label, Modifier.padding(top = 20.dp, bottom = 10.dp))
    CardRow(onClick) {
        Icon(icon)
        TitleAndDetail(title, detail)
        Icon(BifrostIcon.CHEVRON_RIGHT, Palette.TextMuted, 16.dp)
    }
}

fun scopeTitle(scope: AppScope) = when (scope.mode) {
    ScopeMode.ONLY_SELECTED -> "Só nos apps escolhidos"
    ScopeMode.ALL_EXCEPT_SELECTED -> "Em todos, com exceções"
}

fun scopeDetail(scope: AppScope): String {
    val names = scope.listed.map { it.name }.sortedBy(String::lowercase)
    return when {
        names.isEmpty() && scope.mode == ScopeMode.ONLY_SELECTED -> "Nenhum app escolhido"
        names.isEmpty() -> "Nenhuma exceção"
        names.size <= 3 -> names.joinToString(", ")
        else -> "${names.take(2).joinToString(", ")} e mais ${names.size - 2}"
    }
}

private fun actionsDetail(settings: Settings) =
    settings.visibleActions.joinToString(", ") { it.name }.ifEmpty { "Nenhuma ação no menu" }

private fun agentDetail(state: PanelState): String {
    val config = state.settings.engineConfig
    return when {
        config is EngineConfig.Api -> config.api.endpoint?.origin?.substringAfter("://") ?: "Configuração incompleta"
        config in state.installedCommands && config is EngineConfig.BuiltIn -> "${modelLabel(config, state.codexModels)}  ·  Instalada"
        config in state.installedCommands -> "CLI local  ·  Instalada"
        else -> "CLI local  ·  Não encontrada"
    }
}
