package dev.bifrost.app.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.bifrost.app.ui.ActionButton
import dev.bifrost.app.ui.BifrostIcon
import dev.bifrost.app.ui.ButtonTone
import dev.bifrost.app.ui.CardRow
import dev.bifrost.app.ui.Divider
import dev.bifrost.app.ui.FormButtons
import dev.bifrost.app.ui.Icon
import dev.bifrost.app.ui.IconButton
import dev.bifrost.app.ui.Label
import dev.bifrost.app.ui.LinkButton
import dev.bifrost.app.ui.Palette
import dev.bifrost.app.ui.SectionLabel
import dev.bifrost.app.ui.SegmentedControl
import dev.bifrost.app.ui.TextInput
import dev.bifrost.app.ui.TitleAndDetail
import dev.bifrost.core.CustomCli
import dev.bifrost.core.EngineConfig
import dev.bifrost.core.PROMPT_PLACEHOLDER
import dev.bifrost.core.parseCommandLine
import java.util.UUID

private val tabs = listOf(Screen.Agent to "CLI local", Screen.AgentApi to "Agente de IA")

@Composable
fun AgentScreen(state: PanelState, actions: PanelActions) {
    val settings = state.settings
    SubScreen("Agente de IA", Screen.Home, actions) {
        SectionLabel("Como conectar", Modifier.padding(bottom = 10.dp))
        SegmentedControl(tabs, Screen.Agent) { actions.open(it) }
        SectionLabel("Ferramentas", Modifier.padding(top = 24.dp, bottom = 10.dp))
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            settings.builtInClis.forEach { config ->
                CliRow(config.kind.label, "Modelo: ${modelLabel(config, state.codexModels)}", config, state, { actions.open(Screen.Model(config.kind)) }) { actions.change { it.copy(engine = config.kind) } }
            }
            settings.customClis.forEach { cli ->
                CliRow(cli.name, cli.commandLine, EngineConfig.Cli(cli), state, { actions.open(Screen.CliEditor(cli)) }) {
                    actions.change { it.usingCli(cli.id) }
                }
            }
        }
        LinkButton("Adicionar outra CLI", BifrostIcon.PLUS) { actions.open(Screen.CliEditor(null)) }
        Divider(Modifier.padding(vertical = 18.dp))
        Label("O Bifrost define as instruções do agente.", 13, FontWeight.SemiBold)
        Label("A CLI pode enviar o texto ao provedor de IA.", 13, color = Palette.TextMuted, modifier = Modifier.padding(top = 7.dp, bottom = 14.dp))
        if (settings.engineConfig !is EngineConfig.Api) ConnectionRow(state.connection) { actions.testConnection(settings.engineConfig) }
    }
}

@Composable
private fun CliRow(name: String, command: String, config: EngineConfig, state: PanelState, onEdit: (() -> Unit)? = null, onSelect: () -> Unit) {
    val installed = config in state.installedCommands
    val selected = config == state.settings.engineConfig
    CardRow(if (installed) onSelect else null, background = if (selected) Palette.CardSelected else Palette.Card) {
        Icon(BifrostIcon.TERMINAL, if (installed) Palette.Lilac else Palette.TextMuted)
        TitleAndDetail(name, if (installed) command else "Não encontrada neste computador")
        if (onEdit != null && (installed || config is EngineConfig.Cli)) IconButton(BifrostIcon.PENCIL, "Editar $name", Palette.Lilac, onEdit)
        if (selected) Icon(BifrostIcon.CHECK, Palette.Mint)
    }
}

@Composable
fun ConnectionRow(connection: ConnectionTest, enabled: Boolean = true, onTest: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically) {
        val (text, color) = when (connection) {
            ConnectionTest.Idle -> "" to Palette.TextMuted
            ConnectionTest.Running -> "Conectando…" to Palette.TextMuted
            is ConnectionTest.Succeeded -> "Conectado em ${connection.milliseconds} ms" to Palette.Mint
            is ConnectionTest.Failed -> connection.message to Palette.Danger
        }
        Label(text, 13, FontWeight.SemiBold, color, Modifier.weight(1f), maxLines = 3)
        if (enabled && connection != ConnectionTest.Running) LinkButton("Testar conexão", onClick = onTest)
    }
}

@Composable
fun AgentApiScreen(state: PanelState, actions: PanelActions) {
    val draft = state.apiDraft
    val endpoint = draft.config.endpoint
    var showModels by remember { mutableStateOf(false) }
    SubScreen("Agente de IA", Screen.Home, actions) {
        SectionLabel("Como conectar", Modifier.padding(bottom = 10.dp))
        SegmentedControl(tabs, Screen.AgentApi) { actions.open(it) }
        SectionLabel("Endereço da API", Modifier.padding(top = 22.dp, bottom = 10.dp))
        TextInput(draft.baseUrl, "https://api.exemplo.com/v1") { actions.editApi(draft.copy(baseUrl = it)) }
        if (draft.baseUrl.isNotBlank() && endpoint == null) {
            Label("Use https://. O http:// só vale para localhost.", 12, color = Palette.Danger, modifier = Modifier.padding(top = 8.dp))
        }
        SectionLabel("Chave de API", Modifier.padding(top = 20.dp, bottom = 10.dp))
        TextInput(draft.key, keyPlaceholder(state, endpoint?.isLocal == true), secret = true) { actions.editApi(draft.copy(key = it)) }
        if (state.hasStoredKey) LinkButton("Esquecer chave salva", color = Palette.Danger, size = 12, onClick = actions::forgetApiKey)
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Modelo", Modifier.weight(1f))
            if (endpoint != null) LinkButton("Buscar modelos", size = 12) { showModels = true; actions.loadModels() }
        }
        TextInput(draft.model, "Nome do modelo") { actions.editApi(draft.copy(model = it)) }
        if (showModels && state.models.isNotEmpty()) {
            ModelList(state.models, Modifier.weight(1f, fill = false)) { showModels = false; actions.editApi(draft.copy(model = it)) }
        } else {
            Label(
                "O agente recebe o trecho selecionado e as instruções do Bifrost. A chave fica no ${state.labels.secretStore}.",
                12, color = Palette.TextMuted, modifier = Modifier.padding(top = 14.dp), maxLines = 3,
            )
        }
        Spacer(Modifier.weight(1f))
        ConnectionRow(state.connection, draft.config.isComplete, actions::testApi)
        ActionButton("Conectar", BifrostIcon.CHECK, ButtonTone.PRIMARY, Modifier.align(Alignment.End).padding(top = 10.dp), draft.config.isComplete, actions::connectApi)
    }
}

private fun keyPlaceholder(state: PanelState, local: Boolean) = when {
    state.hasStoredKey -> "Chave salva no ${state.labels.secretStore}"
    local -> "Opcional neste computador"
    else -> "Cole a sua chave"
}

@Composable
private fun ModelList(models: List<String>, modifier: Modifier, onSelect: (String) -> Unit) {
    Column(modifier.padding(top = 6.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        models.forEach { model -> CardRow({ onSelect(model) }, minHeight = 38.dp) { Label(model, 13) } }
    }
}

@Composable
fun CliEditorScreen(editing: CustomCli?, actions: PanelActions) {
    var draft by remember(editing) { mutableStateOf(editing ?: CustomCli(UUID.randomUUID().toString(), "", "")) }
    val leave = { actions.open(Screen.Agent) }
    val valid = draft.name.isNotBlank() && parseCommandLine(draft.commandLine) != null
    SubScreen(if (editing == null) "Adicionar CLI" else "Editar CLI", Screen.Agent, actions) {
        SectionLabel("Nome", Modifier.padding(bottom = 10.dp))
        TextInput(draft.name, "Ollama", BifrostIcon.TERMINAL) { draft = draft.copy(name = it.take(40)) }
        SectionLabel("Comando", Modifier.padding(top = 26.dp, bottom = 10.dp))
        TextInput(draft.commandLine, "ollama run llama3.2", multiline = true) { draft = draft.copy(commandLine = it.replace("\n", " ")) }
        Label(
            "O texto vai pela entrada da CLI. Se ela pedir o texto no comando, escreva $PROMPT_PLACEHOLDER onde ele deve entrar.",
            12, color = Palette.TextMuted, modifier = Modifier.padding(top = 12.dp), maxLines = 3,
        )
        Label(
            "Use só CLIs em que você confia. O Bifrost não controla as ferramentas e permissões delas.",
            12, color = Palette.TextMuted, modifier = Modifier.padding(top = 12.dp, bottom = 16.dp), maxLines = 3,
        )
        if (editing != null) LinkButton("Excluir CLI", BifrostIcon.TRASH, Palette.Danger) {
            actions.change { it.withoutCli(editing.id) }
            leave()
        }
        FormButtons(if (editing == null) "Adicionar" else "Salvar alterações", valid, leave) {
            actions.change { it.withCli(draft.copy(name = draft.name.trim(), commandLine = draft.commandLine.trim())) }
            leave()
        }
    }
}
