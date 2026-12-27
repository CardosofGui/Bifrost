package dev.bifrost.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.decodeToSvgPainter

object Palette {
    val Background = Color(0xFF191825)
    val Border = Color(0xFF49445F)
    val Card = Color(0xFF252436)
    val CardSelected = Color(0xFF332E4D)
    val CardHover = Color(0xFF41365F)
    val Segment = Color(0xFF484061)
    val Neutral = Color(0xFF39374D)
    val ToggleOff = Color(0xFF54516A)
    val Lilac = Color(0xFFBEAEFF)
    val Mint = Color(0xFF79E9CD)
    val Danger = Color(0xFFFFA5AD)
    val Text = Color(0xFFF8F7FF)
    val TextMuted = Color(0xFFB6B3CB)
    val Ink = Color(0xFF17152A)
}

private object ResourceLoader {
    fun bytes(path: String): ByteArray =
        checkNotNull(javaClass.classLoader.getResourceAsStream(path)) { "Recurso ausente: $path" }.use { it.readBytes() }
}

private val interTight = FontFamily(
    listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(
            resource = "fonts/InterTight.ttf",
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

fun textStyle(size: Int, weight: FontWeight = FontWeight.Medium, color: Color = Palette.Text, lineHeight: TextUnit = TextUnit.Unspecified) =
    TextStyle(color = color, fontFamily = interTight, fontSize = size.sp, fontWeight = weight, lineHeight = lineHeight)

enum class BifrostIcon(private val file: String) {
    RAINBOW("rainbow"), SLIDERS("sliders-horizontal"), PLUS("plus"), ARROW_RIGHT("arrow-right"), ARROW_LEFT("arrow-left"),
    CHEVRON_RIGHT("chevron-right"), CHEVRON_DOWN("chevron-down"), SPARKLES("sparkles"), TERMINAL("terminal"), CLOSE("x"),
    COPY("copy"), REPLACE("arrow-right-left"), BRIEFCASE("briefcase-business"), LINES("align-left"), LIST("list"),
    SPELL_CHECK("spell-check"), LANGUAGES("languages"), CHECK("check"), PENCIL("pencil"), APPS("layout-grid"),
    TRASH("trash-2"), RETRY("rotate-ccw"), POWER("power");

    val svg: ByteArray by lazy {
        ResourceLoader.bytes("icons/$file.svg").decodeToString().replace("currentColor", "white").encodeToByteArray()
    }
}

@Composable
fun iconPainter(icon: BifrostIcon): Painter {
    val density = LocalDensity.current
    return remember(icon, density) { icon.svg.decodeToSvgPainter(density) }
}
