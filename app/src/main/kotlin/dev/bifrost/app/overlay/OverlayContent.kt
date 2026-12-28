package dev.bifrost.app.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bifrost.app.ui.ActionButton
import dev.bifrost.app.ui.BifrostIcon
import dev.bifrost.app.ui.ButtonTone
import dev.bifrost.app.ui.CardRow
import dev.bifrost.app.ui.Divider
import dev.bifrost.app.ui.Icon
import dev.bifrost.app.ui.IconButton
import dev.bifrost.app.ui.Label
import dev.bifrost.app.ui.LinkButton
import dev.bifrost.app.ui.Palette
import dev.bifrost.app.ui.icon
import dev.bifrost.app.ui.textStyle
import dev.bifrost.core.Language

@Composable
fun OverlayContent(state: OverlayState, actions: OverlayActions, onSize: (IntSize) -> Unit) {
    val visible = state as? OverlayState.Visible ?: return
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).onSizeChanged(onSize)
            .clip(shape).background(Palette.Background).border(1.dp, Palette.Border, shape),
    ) {
        when (visible) {
            is OverlayState.Offer -> OfferBar(visible.context, actions)
            is OverlayState.ChooseLanguage -> LanguageMenu(visible.context, actions)
            is OverlayState.ChooseAction -> ActionMenu(visible, actions)
            is OverlayState.Working -> OutcomeCard(visible.context, visible.operation, actions) { WorkingBody() }
            is OverlayState.Failure -> OutcomeCard(visible.context, visible.operation, actions) { FailureBody(visible, actions) }
            is OverlayState.Result -> OutcomeCard(visible.context, visible.operation, actions) { ResultBody(visible, actions) }
            is OverlayState.Editing -> OutcomeCard(visible.context, visible.result.operation, actions) { EditingBody(visible.result, actions) }
        }
    }
}

@Composable
private fun OfferBar(context: OfferContext, actions: OverlayActions) {
    Row(Modifier.height(56.dp).padding(start = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(BifrostIcon.RAINBOW, size = 20.dp)
        Spacer(Modifier.width(14.dp))
        Row(
            Modifier.height(38.dp).clip(RoundedCornerShape(9.dp)).background(Palette.Lilac),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.height(38.dp).clickable { actions.run(context, Operation.Translate(context.target)) }.padding(start = 13.dp, end = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Label("Traduzir para ${context.target.label.lowercase()}", 14, FontWeight.SemiBold, Palette.Ink) }
            Box(
                Modifier.height(38.dp).clickable { actions.chooseLanguage(context) }.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Icon(BifrostIcon.CHEVRON_DOWN, Palette.Ink, description = "Escolher idioma") }
        }
        Row(
            Modifier.padding(start = 4.dp).height(38.dp).clip(RoundedCornerShape(9.dp)).clickable { actions.chooseAction(context) }.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(BifrostIcon.SPARKLES)
            Label("Melhorar")
        }
        Spacer(Modifier.width(16.dp))
        IconButton(BifrostIcon.CLOSE, "Fechar", onClick = actions::close)
    }
}

@Composable
private fun MenuHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(BifrostIcon.ARROW_LEFT, "Voltar", onClick = onBack)
        Label(title, 16, FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp).weight(1f))
        trailing()
    }
}

@Composable
private fun LanguageMenu(context: OfferContext, actions: OverlayActions) {
    Column(Modifier.width(300.dp).padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
        MenuHeader("Traduzir para", { actions.goBack(context) }) { IconButton(BifrostIcon.CLOSE, "Fechar", onClick = actions::close) }
        Column(Modifier.heightIn(max = 290.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (Language.entries - context.source).forEach { language ->
                CardRow({ actions.run(context, Operation.Translate(language)) }, minHeight = 42.dp) {
                    Label(language.label, 14, modifier = Modifier.weight(1f))
                    if (language == context.target) Icon(BifrostIcon.CHECK, Palette.Mint)
                }
            }
        }
    }
}

@Composable
private fun ActionMenu(state: OverlayState.ChooseAction, actions: OverlayActions) {
    Column(Modifier.width(382.dp).padding(horizontal = 12.dp).padding(top = 4.dp, bottom = 6.dp)) {
        MenuHeader("Melhorar escrita", { actions.goBack(state.context) }) {
            IconButton(BifrostIcon.SLIDERS, "Gerenciar ações", onClick = actions::manageActions)
        }
        Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            state.actions.forEach { action ->
                CardRow({ actions.run(state.context, Operation.Improve(action)) }, minHeight = 56.dp) {
                    Icon(action.icon)
                    Label(action.name, 15, modifier = Modifier.weight(1f))
                    Icon(BifrostIcon.CHEVRON_RIGHT, Palette.TextMuted, 16.dp)
                }
            }
        }
        Box(Modifier.padding(start = 8.dp, top = 6.dp)) { LinkButton("Nova ação", BifrostIcon.PLUS, onClick = actions::createAction) }
    }
}

@Composable
private fun OutcomeCard(context: OfferContext, operation: Operation, actions: OverlayActions, body: @Composable () -> Unit) {
    Column(Modifier.width(448.dp).padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
        Row(Modifier.fillMaxWidth().height(57.dp), verticalAlignment = Alignment.CenterVertically) {
            when (operation) {
                is Operation.Translate -> TranslationHeader(context, operation, actions)
                is Operation.Improve -> ImproveHeader(context, operation, actions)
            }
            Spacer(Modifier.weight(1f))
            IconButton(BifrostIcon.CLOSE, "Fechar", onClick = actions::close)
        }
        Divider()
        Spacer(Modifier.height(20.dp))
        body()
    }
}

@Composable
private fun TranslationHeader(context: OfferContext, operation: Operation.Translate, actions: OverlayActions) {
    if (context.previous == null) Icon(BifrostIcon.RAINBOW, size = 20.dp)
    else IconButton(BifrostIcon.ARROW_LEFT, "Voltar") { actions.goBack(context) }
    Label(context.source.label, color = Palette.TextMuted, modifier = Modifier.padding(horizontal = 14.dp))
    Icon(BifrostIcon.ARROW_RIGHT, Palette.TextMuted)
    Row(
        Modifier.padding(start = 6.dp).height(34.dp).clip(RoundedCornerShape(8.dp)).clickable { actions.chooseLanguage(context) }.padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(operation.target.label, 14, FontWeight.SemiBold)
        Icon(BifrostIcon.CHEVRON_DOWN, Palette.TextMuted, 16.dp, "Trocar idioma")
    }
}

@Composable
private fun ImproveHeader(context: OfferContext, operation: Operation.Improve, actions: OverlayActions) {
    IconButton(BifrostIcon.ARROW_LEFT, "Voltar") { actions.chooseAction(context) }
    Spacer(Modifier.width(8.dp))
    Icon(operation.action.icon)
    Label(operation.action.name, 15, FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp).width(260.dp))
}

@Composable
private fun WorkingBody() {
    Label("Escrevendo…", 16, color = Palette.TextMuted, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun FailureBody(state: OverlayState.Failure, actions: OverlayActions) {
    Label(state.message, 14, color = Palette.Danger, maxLines = 4)
    Spacer(Modifier.height(20.dp))
    ActionButton("Tentar de novo", BifrostIcon.RETRY, ButtonTone.NEUTRAL) { actions.run(state.context, state.operation) }
}

@Composable
private fun ResultBody(state: OverlayState.Result, actions: OverlayActions) {
    val size = if (state.text.length > 160) 15 else 19
    Box(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
        BasicText(state.text, style = textStyle(size, lineHeight = (size * 1.42f).sp))
    }
    state.notice?.let { Label(it, 13, color = Palette.Danger, modifier = Modifier.padding(top = 12.dp), maxLines = 3) }
    Spacer(Modifier.height(24.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ActionButton("Copiar", BifrostIcon.COPY, ButtonTone.NEUTRAL) { actions.copy(state) }
        Spacer(Modifier.width(8.dp))
        IconButton(BifrostIcon.RETRY, "Tentar de novo") { actions.run(state.context, state.operation) }
        IconButton(BifrostIcon.PENCIL, "Editar texto") { actions.edit(state) }
        Spacer(Modifier.weight(1f))
        NextStepButton(state, actions)
        Spacer(Modifier.width(8.dp))
        if (state.context.selection.editable) {
            ActionButton("Substituir", BifrostIcon.REPLACE, ButtonTone.PRIMARY) { actions.replace(state) }
        }
    }
}

@Composable
private fun NextStepButton(state: OverlayState.Result, actions: OverlayActions) {
    when (state.operation) {
        is Operation.Translate -> ActionButton("Melhorar", BifrostIcon.SPARKLES, ButtonTone.NEUTRAL) { actions.improve(state) }
        is Operation.Improve -> ActionButton("Traduzir", BifrostIcon.LANGUAGES, ButtonTone.NEUTRAL) { actions.translate(state) }
    }
}

@Composable
private fun EditingBody(result: OverlayState.Result, actions: OverlayActions) {
    var draft by remember(result) { mutableStateOf(TextFieldValue(result.text, TextRange(result.text.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(result) { focus.requestFocus() }
    BasicTextField(
        draft,
        { draft = it },
        Modifier.fillMaxWidth().heightIn(max = 260.dp).background(Palette.Card, RoundedCornerShape(10.dp)).padding(14.dp)
            .focusRequester(focus)
            .onPreviewKeyEvent { event -> (event.key == Key.Escape).also { if (it) actions.finishEditing(result) } },
        textStyle = textStyle(15, lineHeight = 22.sp),
        cursorBrush = SolidColor(Palette.Lilac),
    )
    Spacer(Modifier.height(20.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ActionButton("Cancelar", BifrostIcon.CLOSE, ButtonTone.NEUTRAL) { actions.finishEditing(result) }
        Spacer(Modifier.weight(1f))
        ActionButton("Concluir", BifrostIcon.CHECK, ButtonTone.PRIMARY, enabled = draft.text.isNotBlank()) {
            actions.finishEditing(result.copy(text = draft.text, notice = null))
        }
    }
}
