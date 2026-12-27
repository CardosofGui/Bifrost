package dev.bifrost.app.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import dev.bifrost.app.ui.FormButtons
import dev.bifrost.app.ui.Icon
import dev.bifrost.app.ui.Label
import dev.bifrost.app.ui.LinkButton
import dev.bifrost.app.ui.Palette
import dev.bifrost.app.ui.SectionLabel
import dev.bifrost.app.ui.TitleAndDetail
import dev.bifrost.app.ui.Toggle
import dev.bifrost.core.Language
import dev.bifrost.core.Settings
import dev.bifrost.core.TranslationRule

private enum class OpenPicker { NONE, SOURCE, TARGET }

@Composable
fun RuleScreen(editing: TranslationRule?, actions: PanelActions) {
    var source by remember(editing) { mutableStateOf(editing?.source ?: Language.ENGLISH) }
    var target by remember(editing) { mutableStateOf(editing?.target ?: Language.PORTUGUESE) }
    var reverse by remember(editing) { mutableStateOf(editing == null) }
    var picker by remember(editing) { mutableStateOf(OpenPicker.NONE) }
    fun toggle(which: OpenPicker) { picker = if (picker == which) OpenPicker.NONE else which }

    SubScreen("Regra de idioma", Screen.Home, actions) {
        SectionLabel("Quando eu selecionar texto em", Modifier.padding(bottom = 10.dp))
        LanguagePicker(source, picker == OpenPicker.SOURCE, { toggle(OpenPicker.SOURCE) }) { source = it; picker = OpenPicker.NONE }
        SectionLabel("Oferecer tradução para", Modifier.padding(top = 26.dp, bottom = 10.dp))
        LanguagePicker(target, picker == OpenPicker.TARGET, { toggle(OpenPicker.TARGET) }) { target = it; picker = OpenPicker.NONE }
        if (picker == OpenPicker.NONE) {
            Spacer(Modifier.height(24.dp))
            CardRow(minHeight = 72.dp) {
                TitleAndDetail("Criar também a regra inversa", "${target.label} → ${source.label}")
                Toggle(reverse) { reverse = it }
            }
            RuleNotes(source == target)
            if (editing != null) LinkButton("Excluir regra", BifrostIcon.TRASH, Palette.Danger) {
                actions.change { it.withoutRule(editing.source) }
                actions.open(Screen.Home)
            }
        }
        FormButtons("Salvar regras", source != target, { actions.open(Screen.Home) }) {
            actions.change { it.saving(editing, TranslationRule(source, target), reverse) }
            actions.open(Screen.Home)
        }
    }
}

private fun Settings.saving(previous: TranslationRule?, rule: TranslationRule, reverse: Boolean): Settings {
    val base = if (previous != null && previous.source != rule.source) withoutRule(previous.source) else this
    return base.withRule(rule, reverse)
}

@Composable
private fun RuleNotes(sameLanguage: Boolean) {
    val message = if (sameLanguage) "Escolha dois idiomas diferentes." else "Você escolhe quando traduzir."
    Label(message, 14, color = if (sameLanguage) Palette.Danger else Palette.Text, modifier = Modifier.padding(top = 24.dp))
    Label("Dá para trocar o idioma na sugestão.", 13, color = Palette.TextMuted, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
}

@Composable
private fun LanguagePicker(selected: Language, expanded: Boolean, onToggle: () -> Unit, onSelect: (Language) -> Unit) {
    CardRow(onToggle, minHeight = 55.dp) {
        Icon(BifrostIcon.LANGUAGES)
        Label(selected.label, 16, modifier = Modifier.weight(1f))
        Icon(BifrostIcon.CHEVRON_DOWN, Palette.TextMuted, 16.dp)
    }
    if (!expanded) return
    Column(
        Modifier.padding(top = 6.dp).heightIn(max = 250.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Language.entries.forEach { language ->
            CardRow({ onSelect(language) }, minHeight = 40.dp) {
                Label(language.label, modifier = Modifier.weight(1f))
                if (language == selected) Icon(BifrostIcon.CHECK, Palette.Mint)
            }
        }
    }
}
