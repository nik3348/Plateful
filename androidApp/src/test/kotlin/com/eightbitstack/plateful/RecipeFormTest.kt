package com.eightbitstack.plateful

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecipeFormTest {
    private val blank = listOf(RecipeIngredient("", ""))
    private val saved = Recipe("r1", "Pasta", listOf(RecipeIngredient("Spaghetti", "200 g")), listOf("Boil"))

    @Test
    fun emptyRowsAreNotChanges() {
        assertFalse(recipeChanged(null, "", blank, listOf("")))
        assertFalse(recipeChanged(saved, "Pasta", saved.ingredients + blank, saved.steps + ""))
    }

    @Test
    fun anyTypingIsAChange() {
        assertTrue(recipeChanged(null, "P", blank, listOf("")))
        assertTrue(recipeChanged(null, "", listOf(RecipeIngredient("", "200 g")), listOf("")))
        assertTrue(recipeChanged(null, "", blank, listOf("Boil")))
        assertTrue(recipeChanged(saved, "Pasta", saved.ingredients, emptyList()))
    }

    @Test
    fun countsReadNaturally() {
        assertEquals("1 ingredient", plural(1, "ingredient"))
        assertEquals("4 steps", plural(4, "step"))
        assertEquals("1 ingredient added", addedToListMessage(1))
        assertEquals("Already on your list", addedToListMessage(0))
        assertEquals("Nothing added", addedToListMessage(0, atHome = 2))
    }

    @Test
    fun leftOffTitleCountsWhatIsAddedBack() {
        val state = PlatefulRepository(MemoryStorage()).state
        val soy = AtHome(RecipeIngredient("Soy sauce", "3 Tbsp"), DEFAULT_SECTIONS.first())
        val leftOff = LeftOff(AddedToList(0, listOf(soy, soy.copy(ingredient = RecipeIngredient("Honey", "")))), state, state)
        assertEquals("You have 2", leftOff.title)
        assertEquals("Added 1, you have 1", leftOff.copy(addedBack = listOf(soy)).title)
    }
}
