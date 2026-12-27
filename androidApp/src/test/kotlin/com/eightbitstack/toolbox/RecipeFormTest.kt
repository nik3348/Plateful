package com.eightbitstack.toolbox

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
    }
}
