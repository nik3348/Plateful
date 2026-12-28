package com.eightbitstack.plateful

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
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

enum class SkinStyle {
    PLAIN,
    BOOK, // dotted rules, italic headings, framed panel titles
    JARS // ingredients stand on a shelf
}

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
    val style: SkinStyle = SkinStyle.PLAIN,
    val bodyFont: FontFamily = FontFamily.Default,
    private val buttonRadius: Dp? = null, // null: like everything else
    val customizable: Boolean = false // the accent and pattern settings apply
) {
    fun colors(isDark: Boolean) = if (isDark) dark else light
    fun radius(r: Dp) = minOf(r, maxRadius)
    fun stroke(w: Dp) = minOf(w, maxStroke)
    fun buttonRadius(r: Dp) = buttonRadius ?: radius(r)
    fun label(text: String) = if (capitals) text.uppercase() else text.replaceFirstChar { it.uppercase() }
}

private val ModernWhite = Color(0xFFFDFDFB)
private val ModernInk = Color(0xFF222222)
private val ModernNight = Color(0xFF1B1B19)
private val ModernChalk = Color(0xFFECEAE4)

val ModernSkin = Skin(
    label = "Modern",
    light = SkinColors(
        ink = ModernInk,
        inkSoft = Color(0xFF3F3F3B),
        inkMute = Color(0xFF66665F),
        bg = ModernWhite,
        bgSubtle = ModernWhite,
        surface = ModernWhite,
        line = Color(0xFFD9D9D2),
        outline = Color(0xFF8A8A82),
        control = Color(0xFFB9B9B1),
        dragHandle = Color(0xFFB9B9B1),
        scrim = Color(0xFF000000),
        shadowBase = Color.Transparent,
        mealAccent = ModernInk,
        mealTint = Color(0xFFF0F0EB),
        shoppingAccent = ModernInk,
        shoppingTint = Color(0xFFF0F0EB),
        onPrimary = ModernWhite,
        palette = BrandPalette(ModernInk, ModernInk, ModernInk, Color(0xFFF0F0EB), Color(0xFF8A8A82), "Modern")
    ),
    dark = SkinColors(
        ink = ModernChalk,
        inkSoft = Color(0xFFD0CEC7),
        inkMute = Color(0xFFA3A199),
        bg = ModernNight,
        bgSubtle = ModernNight,
        surface = ModernNight,
        line = Color(0xFF3A3A36),
        outline = Color(0xFF7D7B74),
        control = Color(0xFF55534D),
        dragHandle = Color(0xFF55534D),
        scrim = Color(0xFF000000),
        shadowBase = Color.Transparent,
        mealAccent = ModernChalk,
        mealTint = Color(0xFF2A2A27),
        shoppingAccent = ModernChalk,
        shoppingTint = Color(0xFF2A2A27),
        onPrimary = ModernNight,
        palette = BrandPalette(ModernChalk, ModernChalk, ModernChalk, Color(0xFF2A2A27), Color(0xFF7D7B74), "Modern")
    ),
    titleFont = FontFamily.Default,
    labelFont = FontFamily.Default,
    maxRadius = 4.dp,
    maxStroke = 1.dp,
    capitals = false,
    shadows = false,
    cards = false
)

/** Cream slips of paper on brown wrapping paper, with handwritten titles. */
val PaperSkin = Skin(
    label = "Paper",
    light = SkinColors(
        ink = Color(0xFF2F2A24),
        inkSoft = Color(0xFF4A4238),
        inkMute = Color(0xFF5A4D3B),
        bg = Color(0xFFF6ECD8),
        bgSubtle = Color(0xFFDDC7A1),
        surface = Color(0xFFF6ECD8),
        line = Color(0xFFCDB48A),
        outline = Color(0xFF8A7350),
        control = Color(0xFFC4AA80),
        dragHandle = Color(0xFFC4AA80),
        scrim = Color(0xFF000000),
        shadowBase = Color.Transparent,
        mealAccent = Color(0xFF5B4327),
        mealTint = Color(0xFFEBDCBE),
        shoppingAccent = Color(0xFF5B4327),
        shoppingTint = Color(0xFFEBDCBE),
        onPrimary = Color(0xFFFFF7E6),
        palette = BrandPalette(Color(0xFF5B4327), Color(0xFF5B4327), Color(0xFF5B4327), Color(0xFFEBDCBE), Color(0xFFA98E62), "Paper")
    ),
    dark = SkinColors(
        ink = Color(0xFFF0E4CD),
        inkSoft = Color(0xFFDACBB0),
        inkMute = Color(0xFFBBA98A),
        bg = Color(0xFF332A1F),
        bgSubtle = Color(0xFF2B231A),
        surface = Color(0xFF3A3024),
        line = Color(0xFF55483A),
        outline = Color(0xFF8F7C5F),
        control = Color(0xFF5E503D),
        dragHandle = Color(0xFF5E503D),
        scrim = Color(0xFF000000),
        shadowBase = Color.Transparent,
        mealAccent = Color(0xFFD9B98A),
        mealTint = Color(0xFF453927),
        shoppingAccent = Color(0xFFD9B98A),
        shoppingTint = Color(0xFF453927),
        onPrimary = Color(0xFF2B231A),
        palette = BrandPalette(Color(0xFFD9B98A), Color(0xFFD9B98A), Color(0xFFD9B98A), Color(0xFF453927), Color(0xFF8F7C5F), "Paper")
    ),
    titleFont = FontFamily.Cursive,
    labelFont = FontFamily.Default,
    maxRadius = 2.dp,
    maxStroke = 1.dp,
    capitals = false,
    shadows = false,
    cards = true
)

val CookbookSkin = Skin(
    label = "Cookbook",
    light = SkinColors(
        ink = Color(0xFF3E2A1C),
        inkSoft = Color(0xFF553B28),
        inkMute = Color(0xFF6E4E36),
        bg = Color(0xFFF4E8D0),
        bgSubtle = Color(0xFFF4E8D0),
        surface = Color(0xFFF4E8D0),
        line = Color(0xFFB99B72),
        outline = Color(0xFF8F6F48),
        control = Color(0xFFC9AE86),
        dragHandle = Color(0xFFC9AE86),
        scrim = Color(0xFF000000),
        shadowBase = Color.Transparent,
        mealAccent = Color(0xFF8E3B1F),
        mealTint = Color(0xFFEAD7B5),
        shoppingAccent = Color(0xFF8E3B1F),
        shoppingTint = Color(0xFFEAD7B5),
        onPrimary = Color(0xFFFFF8EA),
        palette = BrandPalette(Color(0xFF8E3B1F), Color(0xFF8E3B1F), Color(0xFF8E3B1F), Color(0xFFEAD7B5), Color(0xFFB99B72), "Cookbook")
    ),
    dark = SkinColors(
        ink = Color(0xFFF2E6CF),
        inkSoft = Color(0xFFDDCDB0),
        inkMute = Color(0xFFBFA988),
        bg = Color(0xFF2A1E15),
        bgSubtle = Color(0xFF2A1E15),
        surface = Color(0xFF2A1E15),
        line = Color(0xFF6B5238),
        outline = Color(0xFF8A6E4E),
        control = Color(0xFF5A4430),
        dragHandle = Color(0xFF5A4430),
        scrim = Color(0xFF000000),
        shadowBase = Color.Transparent,
        mealAccent = Color(0xFFE39A7C),
        mealTint = Color(0xFF3A2A1D),
        shoppingAccent = Color(0xFFE39A7C),
        shoppingTint = Color(0xFF3A2A1D),
        onPrimary = Color(0xFF2A1E15),
        palette = BrandPalette(Color(0xFFE39A7C), Color(0xFFE39A7C), Color(0xFFE39A7C), Color(0xFF3A2A1D), Color(0xFF8A6E4E), "Cookbook")
    ),
    titleFont = FontFamily.Serif,
    labelFont = FontFamily.Serif,
    maxRadius = 6.dp,
    maxStroke = 1.dp,
    capitals = false,
    shadows = false,
    cards = false,
    style = SkinStyle.BOOK,
    bodyFont = FontFamily.Serif
)

val JarsSkin = Skin(
    label = "Jars",
    light = SkinColors(
        ink = Color(0xFF26392F),
        inkSoft = Color(0xFF395246),
        inkMute = Color(0xFF4A6355),
        bg = Color(0xFFF7FAF5),
        bgSubtle = Color(0xFFE9EFE6),
        surface = Color(0xFFF7FAF5),
        line = Color(0xFFC3D1C3),
        outline = Color(0xFF6F8C7B),
        control = Color(0xFFB3C4B5),
        dragHandle = Color(0xFFB3C4B5),
        scrim = Color(0xFF000000),
        shadowBase = Color.Transparent,
        mealAccent = Color(0xFF2F6B4F),
        mealTint = Color(0xFFDCE8DA),
        shoppingAccent = Color(0xFF2F6B4F),
        shoppingTint = Color(0xFFDCE8DA),
        onPrimary = Color(0xFFFFFFFF),
        palette = BrandPalette(Color(0xFF2F6B4F), Color(0xFF2F6B4F), Color(0xFF2F6B4F), Color(0xFFDCE8DA), Color(0xFFA9BBA9), "Jars")
    ),
    dark = SkinColors(
        ink = Color(0xFFE6EFE6),
        inkSoft = Color(0xFFC9D6CB),
        inkMute = Color(0xFFA0B3A5),
        bg = Color(0xFF1B2721),
        bgSubtle = Color(0xFF17211B),
        surface = Color(0xFF213029),
        line = Color(0xFF36483D),
        outline = Color(0xFF6F8C7B),
        control = Color(0xFF4A5F52),
        dragHandle = Color(0xFF4A5F52),
        scrim = Color(0xFF000000),
        shadowBase = Color.Transparent,
        mealAccent = Color(0xFF8CC7A6),
        mealTint = Color(0xFF2A3B31),
        shoppingAccent = Color(0xFF8CC7A6),
        shoppingTint = Color(0xFF2A3B31),
        onPrimary = Color(0xFF17211B),
        palette = BrandPalette(Color(0xFF8CC7A6), Color(0xFF8CC7A6), Color(0xFF8CC7A6), Color(0xFF2A3B31), Color(0xFF6F8C7B), "Jars")
    ),
    titleFont = FontFamily.Default,
    labelFont = FontFamily.Default,
    maxStroke = 1.5.dp,
    capitals = false,
    shadows = false,
    cards = true,
    style = SkinStyle.JARS,
    buttonRadius = 24.dp
)

val ClassicSkin = Skin(
    label = "8bitstack",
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

val Skins = mapOf(
    "modern" to ModernSkin,
    "kraft" to PaperSkin, // not "paper": that is what Modern was saved as at first
    "cookbook" to CookbookSkin,
    "jars" to JarsSkin,
    "classic" to ClassicSkin
)

fun skinFor(id: String) = Skins[id] ?: ModernSkin

/** Red that stays readable as text on every skin. */
fun dangerText(isDark: Boolean) = if (isDark) Color(0xFFF87171) else Color(0xFFB91C1C)

object PlatefulTheme {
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
    val sans: FontFamily @Composable get() = LocalSkin.current.bodyFont
    val serif: FontFamily @Composable get() = LocalSkin.current.titleFont
    val mono: FontFamily @Composable get() = LocalSkin.current.labelFont

    // Shapes and labels: pass the Classic value, the skin adjusts it
    @Composable
    fun radius(r: Dp): Dp = LocalSkin.current.radius(r)

    @Composable
    fun corner(r: Dp) = RoundedCornerShape(radius(r))

    @Composable
    fun buttonCorner(r: Dp) = RoundedCornerShape(LocalSkin.current.buttonRadius(r))

    @Composable
    fun stroke(w: Dp): Dp = LocalSkin.current.stroke(w)

    @Composable
    fun label(text: String): String = LocalSkin.current.label(text)

    @Composable
    fun tracking(spacing: TextUnit): TextUnit = if (LocalSkin.current.capitals) spacing else 0.sp
}

/** The frame around a list or a block: a card, or just a line underneath. */
@Composable
fun Modifier.cardFrame(borderColor: Color = PlatefulTheme.line): Modifier {
    if (LocalSkin.current.cards) {
        val shape = PlatefulTheme.corner(16.dp)
        return clip(shape).background(PlatefulTheme.surface).border(1.dp, borderColor, shape)
    }
    val dotted = LocalSkin.current.style == SkinStyle.BOOK
    return background(PlatefulTheme.surface).drawWithContent {
        drawContent()
        drawRule(borderColor, dotted, size.height - 0.5.dp.toPx())
    }
}

private fun DrawScope.drawRule(color: Color, dotted: Boolean, y: Float) = drawLine(
    color = color,
    start = Offset(0f, y),
    end = Offset(size.width, y),
    strokeWidth = 1.dp.toPx(),
    pathEffect = if (dotted) PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx())) else null
)

/** The line between rows. */
@Composable
fun Rule() {
    val color = PlatefulTheme.line
    val dotted = LocalSkin.current.style == SkinStyle.BOOK
    Canvas(modifier = Modifier.fillMaxWidth().height(1.dp)) { drawRule(color, dotted, size.height / 2) }
}

val LocalSkin = staticCompositionLocalOf { ModernSkin }
val LocalBrandPalette = staticCompositionLocalOf { IndigoPalette }
val LocalDarkMode = staticCompositionLocalOf { false }
