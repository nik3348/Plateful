package com.eightbitstack.toolbox

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchTest {
    private val today = "2026-12-27"
    private val state = ToolboxState(
        quietHoursOn = false,
        reminders = listOf(Reminder("m1", "Buy milk", "18:00", "daily", "banner", dueToday = true, on = true)),
        doneIds = emptyList(),
        fridge = listOf(FridgeItem("f1", "Milk", "1", "", "fridge")),
        shoppingList = listOf(ShoppingListItem("s1", "Oat milk", "2", checked = false)),
        recipes = listOf(
            Recipe("r1", "Pancakes", listOf(RecipeIngredient("Milk", "1 cup")), emptyList()),
            Recipe("r2", "Crème brûlée", emptyList(), emptyList())
        ),
        mealPlan = listOf(
            MealPlanEntry("p1", "2026-12-20", "dinner", "r1"),
            MealPlanEntry("p2", "2026-12-28", "dinner", "r1"),
            MealPlanEntry("p3", "2026-12-28", "lunch", "deleted")
        )
    )

    private fun items(query: String) = search(state, query, today).associate { group -> group.feature to group.items.map { it.id } }
    private fun actions(query: String, from: ToolboxState = state) = search(from, query, today).flatMap { it.actions }.map { it.id }

    @Test
    fun resultsAreGroupedByFeatureInOrder() {
        val groups = search(state, "milk", today)
        assertEquals(listOf(Feature.RECIPES, Feature.SHOPPING, Feature.FRIDGE, Feature.REMINDERS), groups.map { it.feature })
        assertEquals("uses Milk", groups.first().items.single().detail)
    }

    @Test
    fun planCoversTodayOnwardsAndSkipsDeletedRecipes() {
        assertEquals(listOf("p2"), items("pancakes")[Feature.PLAN])
    }

    @Test
    fun caseAccentsAndSpacesAreIgnoredAndEveryWordMustMatch() {
        assertEquals(listOf("r2"), items("  CREME  brulee ")[Feature.RECIPES])
        assertEquals(null, items("creme milk")[Feature.RECIPES])
    }

    @Test
    fun wordsCanMatchDifferentIngredients() {
        val omelette = Recipe("r3", "Omelette", listOf(RecipeIngredient("Eggs", "3"), RecipeIngredient("Salt", ""), RecipeIngredient("Milk", "")), emptyList())
        val found = search(state.copy(recipes = state.recipes + omelette), "milk egg", today).first().items.single()
        assertEquals("Omelette" to "uses Eggs, Milk", found.title to found.detail)
    }

    @Test
    fun nothingTypedListsActionsOnly() {
        for (query in listOf("", "   ")) {
            val groups = search(state, query, today)
            assertTrue(groups.all { it.items.isEmpty() && it.actions.isNotEmpty() })
            assertEquals(Feature.entries.toList(), groups.map { it.feature })
        }
    }

    @Test
    fun actionsAreFoundByTheirWords() {
        assertEquals(listOf(ActionId.DARK_MODE), actions("dark mode"))
        assertTrue(actions("add").containsAll(listOf(ActionId.NEW_RECIPE, ActionId.NEW_SHOPPING, ActionId.NEW_FRIDGE, ActionId.NEW_REMINDER)))
        assertTrue(search(state, "zzz", today).isEmpty())
    }

    @Test
    fun tickedItemActionsNeedATickedItem() {
        assertFalse(ActionId.CLEAR_TICKED in actions(""))
        val ticked = state.copy(shoppingList = state.shoppingList.map { it.copy(checked = true) })
        assertTrue(actions("", ticked).containsAll(listOf(ActionId.CLEAR_TICKED, ActionId.TICKED_TO_FRIDGE)))
    }

    @Test
    fun switchesSayWhatTheyWillDo() {
        fun label(from: ToolboxState) = search(from, "dark", today).single().actions.single().label
        assertEquals("Turn on dark mode", label(state))
        assertEquals("Turn off dark mode", label(state.copy(settings = AppSettings(darkMode = true))))
    }
}
