package dev.bifrost.app.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import dev.bifrost.app.ui.BifrostIcon
import dev.bifrost.app.ui.CardRow
import dev.bifrost.app.ui.FormButtons
import dev.bifrost.app.ui.Icon
import dev.bifrost.app.ui.IconButton
import dev.bifrost.app.ui.Label
import dev.bifrost.app.ui.LinkButton
import dev.bifrost.app.ui.Palette
import dev.bifrost.app.ui.SectionLabel
import dev.bifrost.app.ui.TextInput
import dev.bifrost.app.ui.TitleAndDetail
import dev.bifrost.app.ui.Toggle
import dev.bifrost.app.ui.icon
import dev.bifrost.core.Settings
import dev.bifrost.core.TextAction
import java.util.UUID

private const val MAX_NAME = 40
private const val MAX_INSTRUCTIONS = 2_000

@Composable
fun ActionsScreen(settings: Settings, actions: PanelActions) {
    val (builtIns, custom) = settings.actions.partition { it.builtIn != null }
    SubScreen("Melhorar escrita", Screen.Home, actions) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionLabel("Ações do Bifrost")
            builtIns.forEach { ActionRow(it, actions) }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Minhas ações", Modifier.weight(1f))
                LinkButton("Nova ação", BifrostIcon.PLUS, size = 13) { actions.open(Screen.ActionEditor(null)) }
            }
            custom.forEach { ActionRow(it, actions) }
            if (custom.isEmpty()) Label("Crie ações com as suas próprias instruções.", 13, color = Palette.TextMuted)
        }
    }
}

@Composable
private fun ActionRow(action: TextAction, actions: PanelActions) {
    CardRow(minHeight = 72.dp) {
        Icon(action.icon)
        TitleAndDetail(action.name, action.summary)
        IconButton(BifrostIcon.PENCIL, "Editar ${action.name}", Palette.Lilac) { actions.open(Screen.ActionEditor(action)) }
        Toggle(action.visible) { on -> actions.change { it.withAction(action.copy(visible = on)) } }
    }
}

@Composable
fun ActionEditorScreen(editing: TextAction?, actions: PanelActions) {
    var draft by remember(editing) { mutableStateOf(editing ?: TextAction(UUID.randomUUID().toString(), "", "")) }
    val leave = { actions.open(Screen.Actions) }
    SubScreen(editorTitle(editing), Screen.Actions, actions) {
        SectionLabel("Nome no menu", Modifier.padding(bottom = 10.dp))
        TextInput(draft.name, "Resumir em tópicos", draft.icon) { draft = draft.copy(name = it.take(MAX_NAME)) }
        SectionLabel("Instruções da ação", Modifier.padding(top = 26.dp, bottom = 10.dp))
        TextInput(draft.instructions, "O que o agente deve fazer com o texto?", multiline = true) {
            draft = draft.copy(instructions = it.take(MAX_INSTRUCTIONS))
        }
        Label("O Bifrost inclui o texto selecionado automaticamente.", 12, color = Palette.TextMuted, modifier = Modifier.padding(top = 12.dp, bottom = 26.dp))
        CardRow(minHeight = 58.dp) {
            Label("Mostrar no menu de seleção", modifier = Modifier.weight(1f))
            Toggle(draft.visible) { draft = draft.copy(visible = it) }
        }
        EditorExtras(draft, editing, { draft = it }) {
            actions.change { it.withoutAction(draft.id) }
            leave()
        }
        FormButtons(if (editing == null) "Criar ação" else "Salvar alterações", draft.isValid(), leave) {
            actions.change { it.withAction(draft.copy(name = draft.name.trim(), instructions = draft.instructions.trim())) }
            leave()
        }
    }
}

private fun TextAction.isValid() = name.isNotBlank() && instructions.isNotBlank()

private fun editorTitle(editing: TextAction?) = when {
    editing == null -> "Nova ação"
    editing.builtIn != null -> "Editar ação padrão"
    else -> "Editar minha ação"
}

@Composable
private fun EditorExtras(draft: TextAction, editing: TextAction?, onChange: (TextAction) -> Unit, onDelete: () -> Unit) {
    val original = draft.builtIn?.original()
    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when {
            original != null && draft.isModified -> {
                LinkButton("Restaurar original") { onChange(original.copy(visible = draft.visible)) }
                EditorNote("Recupera o nome e as instruções do Bifrost.")
            }
            original != null && editing?.isModified == true -> {
                Label("Original restaurado", color = Palette.Mint)
                EditorNote("Salve para aplicar ou cancele para desfazer.")
            }
            original != null -> {
                Label("Versão original do Bifrost")
                EditorNote("Ao editar, você poderá restaurar o original.")
            }
            editing != null -> LinkButton("Excluir ação", BifrostIcon.TRASH, Palette.Danger, onClick = onDelete)
        }
    }
}

@Composable
private fun EditorNote(text: String) = Label(text, 12, color = Palette.TextMuted, modifier = Modifier.padding(horizontal = 4.dp))
