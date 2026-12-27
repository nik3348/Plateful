package com.eightbitstack.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class BrandPalette(
    val primary: Color,
    val deep: Color,
    val hover: Color,
    val tint: Color,
    val border: Color,
    val label: String
)

val IndigoPalette = BrandPalette(
    primary = Color(0xFF4F46E5),
    deep = Color(0xFF312E81),
    hover = Color(0xFF4338CA),
    tint = Color(0xFFEEF2FF),
    border = Color(0xFFC7D2FE),
    label = "Indigo"
)

val ForestPalette = BrandPalette(
    primary = Color(0xFF15803D),
    deep = Color(0xFF14532D),
    hover = Color(0xFF166534),
    tint = Color(0xFFDCFCE7),
    border = Color(0xFF86EFAC),
    label = "Forest"
)

val CyberPalette = BrandPalette(
    primary = Color(0xFF0E7490),
    deep = Color(0xFF164E63),
    hover = Color(0xFF155E75),
    tint = Color(0xFFCFFAFE),
    border = Color(0xFF67E8F9),
    label = "Cyber"
)

val SunsetPalette = BrandPalette(
    primary = Color(0xFFEA580C),
    deep = Color(0xFF7C2D12),
    hover = Color(0xFFC2410C),
    tint = Color(0xFFFFEDD5),
    border = Color(0xFFFDBA74),
    label = "Sunset"
)

val BrandPalettes = mapOf(
    "indigo" to IndigoPalette,
    "forest" to ForestPalette,
    "cyber" to CyberPalette,
    "sunset" to SunsetPalette
)

class SkinColors(
    val ink: Color,
    val inkSoft: Color,
    val inkMute: Color,
    val bg: Color,
    val bgSubtle: Color,
    val surface: Color,
    val line: Color,
    val outline: Color, // edges of things you tap or type in
    val control: Color,
    val dragHandle: Color,
    val scrim: Color,
    val shadowBase: Color,
    val mealAccent: Color,
    val mealTint: Color,
    val shoppingAccent: Color,
    val shoppingTint: Color,
    val onPrimary: Color,
    val palette: BrandPalette? // null: the accent picked in settings
)

/** A whole look. To add one, describe it here and list it in [Skins]. */
class Skin(
    val label: String,
    private val light: SkinColors,
    private val dark: SkinColors,
    val titleFont: FontFamily,
    val labelFont: FontFamily,
    private val maxRadius: Dp = Dp.Infinity,
    private val maxStroke: Dp = Dp.Infinity,
    val capitals: Boolean, // spaced-out capital labels
    val shadows: Boolean, // raised buttons
    val cards: Boolean, // false: plain rows with a line under each
    val customizable: Boolean = false // the accent and pattern settings apply
) {
    fun colors(isDark: Boolean) = if (isDark) dark else light
    fun radius(r: Dp) = minOf(r, maxRadius)
    fun stroke(w: Dp) = minOf(w, maxStroke)
    fun label(text: String) = if (capitals) text.uppercase() else text.replaceFirstChar { it.uppercase() }
}

private val PaperWhite = Color(0xFFFDFDFB)
private val PaperInk = Color(0xFF222222)
private val PaperNight = Color(0xFF1B1B19)
private val PaperChalk = Color(0xFFECEAE4)

val PaperSkin = Skin(
    label = "Paper",
    light = SkinColors(
        ink = PaperInk,
        inkSoft = Color(0xFF3F3F3B),
        inkMute = Color(0xFF66665F),
        bg = PaperWhite,
        bgSubtle = PaperWhite,
        surface = PaperWhite,
        line = Color(0xFFD9D9D2),
        outline = Color(0xFF8A8A82),
        control = Color(0xFFB9B9B1),
        dragHandle = Color(0xFFB9B9B1),
        scrim = Color(0xFF000000),
        shadowBase = Color.Transparent,
        mealAccent = PaperInk,
        mealTint = Color(0xFFF0F0EB),
        shoppingAccent = PaperInk,
        shoppingTint = Color(0xFFF0F0EB),
        onPrimary = PaperWhite,
        palette = BrandPalette(PaperInk, PaperInk, PaperInk, Color(0xFFF0F0EB), Color(0xFF8A8A82), "Paper")
    ),
    dark = SkinColors(
        ink = PaperChalk,
        inkSoft = Color(0xFFD0CEC7),
        inkMute = Color(0xFFA3A199),
        bg = PaperNight,
        bgSubtle = PaperNight,
        surface = PaperNight,
        line = Color(0xFF3A3A36),
        outline = Color(0xFF7D7B74),
        control = Color(0xFF55534D),
        dragHandle = Color(0xFF55534D),
        scrim = Color(0xFF000000),
        shadowBase = Color.Transparent,
        mealAccent = PaperChalk,
        mealTint = Color(0xFF2A2A27),
        shoppingAccent = PaperChalk,
        shoppingTint = Color(0xFF2A2A27),
        onPrimary = PaperNight,
        palette = BrandPalette(PaperChalk, PaperChalk, PaperChalk, Color(0xFF2A2A27), Color(0xFF7D7B74), "Paper")
    ),
    titleFont = FontFamily.Default,
    labelFont = FontFamily.Default,
    maxRadius = 4.dp,
    maxStroke = 1.dp,
    capitals = false,
    shadows = false,
    cards = false
)

val ClassicSkin = Skin(
    label = "Classic",
    light = SkinColors(
        ink = Color(0xFF0F172A),
        inkSoft = Color(0xFF334155),
        inkMute = Color(0xFF64748B),
        bg = Color(0xFFF8FAFC),
        bgSubtle = Color(0xFFF1F5F9),
        surface = Color(0xFFFFFFFF),
        line = Color(0x140F172A),
        outline = Color(0x140F172A),
        control = Color(0xFFE2E8F0),
        dragHandle = Color(0xFFCBD5E1),
        scrim = Color(0xFF0F172A),
        shadowBase = Color(0xFF090D16),
        mealAccent = Color(0xFF0891B2),
        mealTint = Color(0xFFECFEFF),
        shoppingAccent = Color(0xFF16A34A),
        shoppingTint = Color(0xFFDCFCE7),
        onPrimary = Color.White,
        palette = null
    ),
    dark = SkinColors(
        ink = Color(0xFFF8FAFC),
        inkSoft = Color(0xFFE2E8F0),
        inkMute = Color(0xFF94A3B8),
        bg = Color(0xFF020617),
        bgSubtle = Color(0xFF0F172A),
        surface = Color(0xFF1E293B),
        line = Color(0x3D94A3B8),
        outline = Color(0x3D94A3B8),
        control = Color(0xFF334155),
        dragHandle = Color(0xFF475569),
        scrim = Color(0xFF000000),
        shadowBase = Color(0xFF000000),
        mealAccent = Color(0xFF22D3EE),
        mealTint = Color(0xFF0891B2).copy(alpha = 0.15f),
        shoppingAccent = Color(0xFF4ADE80),
        shoppingTint = Color(0xFF16A34A).copy(alpha = 0.15f),
        onPrimary = Color.White,
        palette = null
    ),
    titleFont = FontFamily.Serif,
    labelFont = FontFamily.Monospace,
    capitals = true,
    shadows = true,
    cards = true,
    customizable = true
)

val Skins = mapOf("paper" to PaperSkin, "classic" to ClassicSkin)

fun skinFor(id: String) = Skins[id] ?: PaperSkin

/** Red that stays readable as text on every skin. */
fun dangerText(isDark: Boolean) = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)

object ToolboxTheme {
    private val colors: SkinColors
        @Composable
        get() = LocalSkin.current.colors(LocalDarkMode.current)

    val ink: Color @Composable get() = colors.ink
    val inkSoft: Color @Composable get() = colors.inkSoft
    val inkMute: Color @Composable get() = colors.inkMute
    val bg: Color @Composable get() = colors.bg
    val bgSubtle: Color @Composable get() = colors.bgSubtle
    val surface: Color @Composable get() = colors.surface
    val line: Color @Composable get() = colors.line
    val outline: Color @Composable get() = colors.outline

    val danger = Color(0xFFEF4444)
    val dangerText: Color @Composable get() = dangerText(LocalDarkMode.current)
    val warn = Color(0xFFF59E0B)
    val ok = Color(0xFF22C55E)
    val pink = Color(0xFFFF00FF)
    val cyan = Color(0xFF00BFFF)

    // Per-tool accents
    val mealAccent: Color @Composable get() = colors.mealAccent
    val mealTint: Color @Composable get() = colors.mealTint
    val shoppingAccent: Color @Composable get() = colors.shoppingAccent
    val shoppingTint: Color @Composable get() = colors.shoppingTint

    // Inactive switch tracks and similar solid control surfaces
    val control: Color @Composable get() = colors.control
    val dragHandle: Color @Composable get() = colors.dragHandle
    val scrim: Color @Composable get() = colors.scrim
    val shadowBase: Color @Composable get() = colors.shadowBase

    /** Text and ticks on top of the primary colour. */
    val onPrimary: Color @Composable get() = colors.onPrimary

    val activePalette: BrandPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalBrandPalette.current

    val activePaletteTint: Color
        @Composable
        get() = if (LocalDarkMode.current) activePalette.primary.copy(alpha = 0.15f) else activePalette.tint

    val activePaletteBorder: Color
        @Composable
        get() = if (LocalDarkMode.current) activePalette.primary.copy(alpha = 0.5f) else activePalette.border

    // Typography Fonts
    val sans = FontFamily.Default
    val serif: FontFamily @Composable get() = LocalSkin.current.titleFont
    val mono: FontFamily @Composable get() = LocalSkin.current.labelFont

    // Shapes and labels: pass the Classic value, the skin adjusts it
    @Composable
    fun radius(r: Dp): Dp = LocalSkin.current.radius(r)

    @Composable
    fun corner(r: Dp) = RoundedCornerShape(radius(r))

    @Composable
    fun stroke(w: Dp): Dp = LocalSkin.current.stroke(w)

    @Composable
    fun label(text: String): String = LocalSkin.current.label(text)

    @Composable
    fun tracking(spacing: TextUnit): TextUnit = if (LocalSkin.current.capitals) spacing else 0.sp
}

/** The frame around a list or a block: a card, or just a line underneath. */
@Composable
fun Modifier.cardFrame(borderColor: Color = ToolboxTheme.line): Modifier {
    if (LocalSkin.current.cards) {
        val shape = ToolboxTheme.corner(16.dp)
        return clip(shape).background(ToolboxTheme.surface).border(1.dp, borderColor, shape)
    }
    return background(ToolboxTheme.surface).drawWithContent {
        drawContent()
        val y = size.height - 0.5.dp.toPx()
        drawLine(borderColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
    }
}

val LocalSkin = staticCompositionLocalOf { PaperSkin }
val LocalBrandPalette = staticCompositionLocalOf { IndigoPalette }
val LocalDarkMode = staticCompositionLocalOf { false }
