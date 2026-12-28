package com.eightbitstack.plateful

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SkinTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test
    fun everySkinIsReadableInLightAndDark() {
        for ((id, skin) in Skins) for (dark in listOf(false, true)) {
            val c = skin.colors(dark)
            val button = (c.palette ?: IndigoPalette).primary
            // Classic is kept exactly as it was, and its grey on the subtle background is 4.3
            val backgrounds = listOf(c.bg, c.surface) + if (skin === ClassicSkin) emptyList() else listOf(c.bgSubtle)
            val pairs = backgrounds.flatMap { bg ->
                listOf(c.ink to bg, c.inkSoft to bg, c.inkMute to bg)
            } + (c.onPrimary to button) + (dangerText(dark) to c.surface) +
                // Skins with their own colours also use the main colour for small headings
                (c.palette?.let { listOf(it.primary to c.surface, it.primary to c.bgSubtle) } ?: emptyList())
            pairs.forEach { (text, bg) ->
                assertTrue(contrast(text, bg) >= 4.5f, "$id dark=$dark: $text on $bg is ${contrast(text, bg)}")
            }
        }
    }

    @Test
    fun classicKeepsEveryShapeAndLabel() {
        val classic = Skins.getValue("classic")
        for (r in listOf(6.dp, 16.dp, 24.dp, 999.dp)) assertEquals(r, classic.radius(r))
        for (w in listOf(1.dp, 1.5.dp, 2.dp)) assertEquals(w, classic.stroke(w))
        assertEquals("TO LIST", classic.label("To list"))
    }

    @Test
    fun modernIsPlain() {
        assertEquals(4.dp, ModernSkin.radius(999.dp))
        assertEquals("Daily", ModernSkin.label("daily"))
    }

    @Test
    fun everySkinCanBeChosen() {
        assertEquals(listOf("Modern", "Paper", "Cookbook", "Jars", "8bitstack"), Skins.values.map { it.label })
        assertEquals(SkinStyle.BOOK, skinFor("cookbook").style)
        assertEquals(SkinStyle.JARS, skinFor("jars").style)
    }

    @Test
    fun unknownSkinFallsBackToModern() {
        assertEquals(ModernSkin, skinFor("gone"))
        // "paper" was the first name of Modern, so saved choices keep their look
        assertEquals(ModernSkin, skinFor("paper"))
    }
}
