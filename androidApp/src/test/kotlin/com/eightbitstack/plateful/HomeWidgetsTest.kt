package com.eightbitstack.plateful

import kotlin.test.Test
import kotlin.test.assertEquals

class HomeWidgetsTest {
    private val pasta = Recipe("r1", "Pasta", emptyList(), emptyList())
    private val soup = Recipe("r2", "Soup", emptyList(), emptyList())
    private fun state(vararg meals: MealPlanEntry) =
        PlatefulState(false, emptyList(), emptyList(), emptyList(), recipes = listOf(pasta, soup), mealPlan = meals.toList())

    @Test
    fun planSummaryNamesTodaysMeal() {
        val today = "2026-12-27"
        assertEquals("Nothing today", planSummary(state(), today))
        assertEquals("Pasta", planSummary(state(MealPlanEntry("1", today, "dinner", "r1")), today))
        assertEquals(
            "2 meals today",
            planSummary(state(MealPlanEntry("1", today, "dinner", "r1"), MealPlanEntry("2", today, "lunch", "r2")), today)
        )
        assertEquals(
            "Nothing today",
            planSummary(state(MealPlanEntry("1", "2026-12-28", "dinner", "r1"), MealPlanEntry("2", today, "lunch", "deleted")), today)
        )
    }

    @Test
    fun bestBeforeIsOnlyShownWhenSet() {
        assertEquals(null, bestBeforeLabel("", 0))
        assertEquals("Best before today", bestBeforeLabel("2026-12-27", 0))
        assertEquals("Best before tomorrow", bestBeforeLabel("2026-12-28", 1))
        assertEquals("Best before in 5 days", bestBeforeLabel("2027-01-01", 5))
        assertEquals("1 day past best before", bestBeforeLabel("2026-12-26", -1))
    }
}
