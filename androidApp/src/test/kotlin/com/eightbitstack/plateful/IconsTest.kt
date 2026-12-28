package com.eightbitstack.plateful

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IconsTest {
    @Test
    fun everyIconHasAValidPath() {
        Glyph.entries.forEach { assertTrue(PathParser().parsePathString(it.path).toNodes().size > 1, it.name) }
    }

    @Test
    fun swipeIconsShowUpOnTheirColour() {
        assertEquals(Color.Black, readableOn(PlatefulTheme.ok))
        assertEquals(Color.White, readableOn(Color(0xFF1F1F1F)))
    }
}
