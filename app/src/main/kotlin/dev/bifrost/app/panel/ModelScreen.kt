package dev.bifrost.app.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.bifrost.app.ui.BifrostIcon
import dev.bifrost.app.ui.CardRow
import dev.bifrost.app.ui.Icon
import dev.bifrost.app.ui.Label
import dev.bifrost.app.ui.LinkButton
import dev.bifrost.app.ui.Palette
import dev.bifrost.app.ui.SectionLabel
import dev.bifrost.app.ui.TextInput
import dev.bifrost.core.ClaudeModel
import dev.bifrost.core.CliModel
import dev.bifrost.core.EngineConfig
import dev.bifrost.core.EngineKind
import dev.bifrost.core.isValidModel

private val claudeModels = ClaudeModel.entries.map { CliModel(it.id, it.label) }
private val codexDefault = CliModel(EngineConfig.Codex.model, "Padrão do Codex")

private fun modelsOf(kind: EngineKind, codexModels: List<CliModel>) =
    if (kind == EngineKind.CLAUDE) claudeModels else listOf(codexDefault) + codexModels

fun modelLabel(config: EngineConfig.BuiltIn, codexModels: List<CliModel>): String =
    modelsOf(config.kind, codexModels).firstOrNull { it.id == config.model }?.label ?: config.model

@Composable
fun ModelScreen(kind: EngineKind, state: PanelState, actions: PanelActions) {
    val config = state.settings.builtInClis.first { it.kind == kind }
    val models = modelsOf(kind, state.codexModels)
    val isListed = models.any { it.id == config.model }
    var typed by remember(kind) { mutableStateOf("") }
    fun choose(model: String) = actions.change { it.withModel(kind, model) }
    SubScreen("Modelo", Screen.Agent, actions) {
        SectionLabel(kind.label, Modifier.padding(bottom = 10.dp))
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (if (isListed) models else models + CliModel(config.model, config.model)).forEach { model ->
                ModelRow(model.label, model.id == config.model) { choose(model.id) }
            }
        }
        SectionLabel("Outro modelo", Modifier.padding(top = 20.dp, bottom = 10.dp))
        TextInput(typed, "Nome aceito pela CLI", BifrostIcon.TERMINAL) { typed = it.trim() }
        if (isValidModel(typed)) LinkButton("Usar este modelo", BifrostIcon.CHECK) {
            choose(typed)
            typed = ""
        }
        Label(
            "Os modelos disponíveis dependem da sua conta. Use Testar conexão para ver se responde e em quanto tempo.",
            12, color = Palette.TextMuted, modifier = Modifier.padding(top = 12.dp), maxLines = 3,
        )
        Spacer(Modifier.weight(0.01f))
        ConnectionRow(state.connection) { actions.testConnection(config) }
    }
}

@Composable
private fun ModelRow(label: String, selected: Boolean, onClick: () -> Unit) {
    CardRow(onClick, minHeight = 44.dp, background = if (selected) Palette.CardSelected else Palette.Card) {
        Label(label, modifier = Modifier.weight(1f))
        if (selected) Icon(BifrostIcon.CHECK, Palette.Mint)
    }
}
