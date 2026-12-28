package com.eightbitstack.plateful

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val BELL_PATH = "M6 16.5V11A6 6 0 0 1 18 11V16.5L19.5 18H4.5Z M10 21H14"

/** The app's only icon set: outlines on a 24 x 24 grid, all drawn with the same line. Use these, not emoji. */
enum class Glyph(val path: String) {
    RECIPES("M12 6.5V20 M12 6.5C10 5 7 4.5 3 4.5V18C7 18 10 18.5 12 20C14 18.5 17 18 21 18V4.5C17 4.5 14 5 12 6.5Z"),
    SEARCH("M4 10.5A6.5 6.5 0 1 0 17 10.5A6.5 6.5 0 1 0 4 10.5 M15.2 15.2L20.5 20.5"),
    LIST("M2.5 4H5L7.5 15.5H18.5L20.5 7.5H5.8 M7.8 19.5A1.2 1.2 0 1 0 10.2 19.5A1.2 1.2 0 1 0 7.8 19.5 M15.8 19.5A1.2 1.2 0 1 0 18.2 19.5A1.2 1.2 0 1 0 15.8 19.5"),
    FRIDGE("M7.5 3H16.5A1.5 1.5 0 0 1 18 4.5V19.5A1.5 1.5 0 0 1 16.5 21H7.5A1.5 1.5 0 0 1 6 19.5V4.5A1.5 1.5 0 0 1 7.5 3Z M6 10H18 M9 6V7.5 M9 13V16"),
    CALENDAR("M5 5H19A1.5 1.5 0 0 1 20.5 6.5V19A1.5 1.5 0 0 1 19 20.5H5A1.5 1.5 0 0 1 3.5 19V6.5A1.5 1.5 0 0 1 5 5Z M3.5 10H20.5 M8 3V7 M16 3V7"),
    SETTINGS("M4 7H13 M17 7H20 M13 7A2 2 0 1 0 17 7A2 2 0 1 0 13 7 M4 17H7 M11 17H20 M7 17A2 2 0 1 0 11 17A2 2 0 1 0 7 17"),
    CLOCK("M3.5 12A8.5 8.5 0 1 0 20.5 12A8.5 8.5 0 1 0 3.5 12 M12 7V12L15 14"),
    BELL(BELL_PATH),
    BELL_OFF("$BELL_PATH M4 4L20 20"),
    BADGE("M13 5H6.5A1.5 1.5 0 0 0 5 6.5V17.5A1.5 1.5 0 0 0 6.5 19H17.5A1.5 1.5 0 0 0 19 17.5V11 M16 5.5A2.5 2.5 0 1 0 21 5.5A2.5 2.5 0 1 0 16 5.5"),
    BUZZ("M8.5 4H15.5A1 1 0 0 1 16.5 5V19A1 1 0 0 1 15.5 20H8.5A1 1 0 0 1 7.5 19V5A1 1 0 0 1 8.5 4Z M4 9V15 M20 9V15"),
    MOON("M20 14A8.5 8.5 0 1 1 10 4A6.8 6.8 0 0 0 20 14Z"),
    EDIT("M4 20L5 15.5L16 4.5L19.5 8L8.5 19Z M13.5 7L17 10.5"),
    DELETE("M4 6.5H20 M9 6.5V4H15V6.5 M6 6.5L7 20H17L18 6.5 M10 10.5V16 M14 10.5V16"),
    CHECK("M5 12.5L10 17.5L19.5 7"),
    UNDO("M9 5L4.5 9.5L9 14 M4.5 9.5H14.5A5 5 0 0 1 14.5 19.5H9"),
    CLOSE("M6 6L18 18 M18 6L6 18"),
    PLUS("M12 5V19 M5 12H19"),
    ARROW_LEFT("M20 12H4 M10.5 5.5L4 12L10.5 18.5"),
    ARROW_RIGHT("M4 12H20 M13.5 5.5L20 12L13.5 18.5"),
    LEFT("M15 5L8 12L15 19"),
    RIGHT("M9 5L16 12L9 19"),
    UP("M5 15L12 8L19 15"),
    DOWN("M5 9L12 16L19 9"),
    PLATE("M3 12A9 9 0 1 0 21 12A9 9 0 1 0 3 12 M7.5 12A4.5 4.5 0 1 0 16.5 12A4.5 4.5 0 1 0 7.5 12")
}

/** Decorative: whatever holds it says what it means to a screen reader. */
@Composable
fun GlyphIcon(glyph: Glyph, color: Color = PlatefulTheme.inkMute, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(modifier = modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            // Small icons get a slightly heavier line so they do not look faint
            drawPath(path, color, style = Stroke(width = if (size < 18.dp) 2.2f else 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Black or white, whichever shows up better on [background]. */
fun readableOn(background: Color) = if (background.luminance() > 0.179f) Color.Black else Color.White

fun alertGlyph(mode: String) = when (mode) {
    "banner" -> Glyph.BELL
    "badge" -> Glyph.BADGE
    "buzz" -> Glyph.BUZZ
    else -> Glyph.BELL_OFF
}
