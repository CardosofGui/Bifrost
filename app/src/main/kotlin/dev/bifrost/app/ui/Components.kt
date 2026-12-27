package dev.bifrost.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Label(
    text: String,
    size: Int = 14,
    weight: FontWeight = FontWeight.Medium,
    color: Color = Palette.Text,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    BasicText(text, modifier, textStyle(size, weight, color), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Icon(icon: BifrostIcon, color: Color = Palette.Lilac, size: Dp = 18.dp, description: String? = null, modifier: Modifier = Modifier) {
    Image(iconPainter(icon), description, modifier.size(size), colorFilter = ColorFilter.tint(color))
}

@Composable
fun IconButton(icon: BifrostIcon, description: String, color: Color = Palette.TextMuted, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, color, description = description) }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Label(text.uppercase(), 11, FontWeight.Bold, Palette.TextMuted, modifier)
}

@Composable
fun CardRow(
    onClick: (() -> Unit)? = null,
    minHeight: Dp = 64.dp,
    background: Color = Palette.Card,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val fill = if (hovered && onClick != null) Palette.CardHover else background
    Row(
        Modifier.fillMaxWidth().heightIn(min = minHeight).clip(RoundedCornerShape(10.dp)).background(fill)
            .hoverable(interaction)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun RowScope.TitleAndDetail(title: String, detail: String?) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Label(title, 14, FontWeight.SemiBold)
        if (detail != null) Label(detail, 12, color = Palette.TextMuted)
    }
}

@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    val offset by animateDpAsState(if (checked) 16.dp else 2.dp)
    Box(
        Modifier.size(34.dp, 20.dp).clip(CircleShape).background(if (checked) Palette.Mint else Palette.ToggleOff)
            .clickable(role = Role.Switch) { onChange(!checked) },
    ) {
        Box(Modifier.offset(offset, 2.dp).size(16.dp).background(if (checked) Palette.Ink else Palette.Text, CircleShape))
    }
}

enum class ButtonTone(val background: Color, val content: Color) {
    PRIMARY(Palette.Lilac, Palette.Ink),
    NEUTRAL(Palette.Neutral, Palette.Text),
}

@Composable
fun ActionButton(text: String, icon: BifrostIcon, tone: ButtonTone, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier.height(38.dp).alpha(if (enabled) 1f else .45f).clip(RoundedCornerShape(10.dp)).background(tone.background)
            .clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, tone.content)
        Label(text, 13, FontWeight.SemiBold, tone.content)
    }
}

@Composable
fun LinkButton(text: String, icon: BifrostIcon? = null, color: Color = Palette.Lilac, size: Int = 14, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, color)
        Label(text, size, FontWeight.SemiBold, color)
    }
}

@Composable
fun ColumnScope.FormButtons(saveLabel: String, canSave: Boolean, onCancel: () -> Unit, onSave: () -> Unit) {
    Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        ActionButton("Cancelar", BifrostIcon.CLOSE, ButtonTone.NEUTRAL, onClick = onCancel)
        ActionButton(saveLabel, BifrostIcon.CHECK, ButtonTone.PRIMARY, enabled = canSave, onClick = onSave)
    }
}

@Composable
fun TextInput(
    value: String,
    placeholder: String,
    icon: BifrostIcon? = null,
    multiline: Boolean = false,
    secret: Boolean = false,
    onChange: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().then(if (multiline) Modifier.height(117.dp) else Modifier.height(49.dp))
            .background(Palette.Card, RoundedCornerShape(10.dp)).padding(horizontal = 16.dp, vertical = if (multiline) 14.dp else 0.dp),
        verticalAlignment = if (multiline) Alignment.Top else Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon)
            Spacer(Modifier.width(18.dp))
        }
        BasicTextField(
            value,
            onChange,
            Modifier.weight(1f),
            singleLine = !multiline,
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            textStyle = textStyle(if (multiline) 14 else 15, lineHeight = if (multiline) 23.sp else 20.sp),
            cursorBrush = SolidColor(Palette.Lilac),
            decorationBox = { field ->
                Box {
                    if (value.isEmpty()) Label(placeholder, if (multiline) 14 else 15, color = Palette.TextMuted)
                    field()
                }
            },
        )
    }
}

@Composable
fun <T> SegmentedControl(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(Palette.Card).padding(4.dp)) {
        options.forEach { (value, label) ->
            Box(
                Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (value == selected) Palette.Segment else Palette.Card).clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Label(label, 14, FontWeight.SemiBold, if (value == selected) Palette.Text else Palette.TextMuted)
            }
        }
    }
}

@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Palette.Neutral))
}
