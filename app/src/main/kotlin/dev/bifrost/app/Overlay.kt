package dev.bifrost.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bifrost.core.Language
import java.awt.Window

private val Surface = Color(0xFF191825)
private val Lilac = Color(0xFFBEAEFF)
private val Mint = Color(0xFF79E9CD)

sealed interface OverlayState {
    val owner: Int?
        get() = when (this) {
            Hidden -> null
            is Offer -> selection.pid
            is Working -> selection.pid
            is Result -> selection.pid
            is Failure -> selection.pid
        }

    data object Hidden : OverlayState
    data class Offer(val selection: Selection, val target: Language) : OverlayState
    data class Working(val selection: Selection) : OverlayState
    data class Result(val selection: Selection, val text: String) : OverlayState
    data class Failure(val selection: Selection, val message: String) : OverlayState
}

fun createOverlayWindow() = ComposeWindow().apply {
    type = Window.Type.POPUP
    isUndecorated = true
    isTransparent = true
    isAlwaysOnTop = true
    isResizable = false
    focusableWindowState = false
    isAutoRequestFocus = false
    setSize(380, 120)
}

@Composable
fun OverlayContent(
    state: OverlayState,
    onTranslate: (OverlayState.Offer) -> Unit,
    onReplace: (OverlayState.Result) -> Unit,
    onCopy: (OverlayState.Result) -> Unit,
    onClose: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxSize().padding(4.dp).background(Surface, shape).border(1.dp, Lilac.copy(alpha = .3f), shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (state) {
            OverlayState.Hidden -> Unit
            is OverlayState.Offer -> Actions("Traduzir para ${state.target.label.lowercase()}", { onTranslate(state) }, onClose)
            is OverlayState.Working -> Label("Traduzindo…", Color.White)
            is OverlayState.Failure -> { Label(state.message, Color.White); Action("Fechar", Lilac, onClose) }
            is OverlayState.Result -> ResultContent(state, onReplace, onCopy, onClose)
        }
    }
}

@Composable
private fun ResultContent(
    result: OverlayState.Result,
    onReplace: (OverlayState.Result) -> Unit,
    onCopy: (OverlayState.Result) -> Unit,
    onClose: () -> Unit,
) {
    Label(result.text, Color.White)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (result.selection.editable) Action("Substituir", Mint) { onReplace(result) }
        Action("Copiar", Mint) { onCopy(result) }
        Action("Fechar", Lilac, onClose)
    }
}

@Composable
private fun Actions(primary: String, onPrimary: () -> Unit, onClose: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Action(primary, Mint, onPrimary)
        Action("Fechar", Lilac, onClose)
    }
}

@Composable
private fun Action(text: String, color: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Label(text, color, Modifier.background(color.copy(alpha = .14f), shape).clickable(onClick = onClick).padding(10.dp, 7.dp))
}

@Composable
private fun Label(text: String, color: Color, modifier: Modifier = Modifier) {
    BasicText(text, modifier, TextStyle(color = color, fontSize = 13.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
}
