package com.eightbitstack.plateful

import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarDaysTest {
    private val today = LocalDate.of(2026, 12, 27) // a Sunday
    private val pasta = Recipe("r1", "Pasta", emptyList(), emptyList())

    private fun reminder(id: String, repeat: String, anchor: Int = -1, on: Boolean = true) =
        Reminder(id, id, "09:00", repeat, "banner", dueToday = true, on = on, anchorDay = anchor)

    private fun state(
        reminders: List<Reminder> = emptyList(),
        fridge: List<FridgeItem> = emptyList(),
        meals: List<MealPlanEntry> = emptyList()
    ) = PlatefulState(false, reminders, emptyList(), fridge, recipes = listOf(pasta), mealPlan = meals)

    private fun remindersOn(date: LocalDate, vararg reminders: Reminder) =
        dayContents(state(reminders.toList()), date, today).reminders.map { it.id }

    @Test
    fun gridStartsOnMondayAndFillsWholeWeeks() {
        val monday = monthGrid(YearMonth.of(2027, 2)) // the 1st is a Monday, 28 days
        assertEquals(28, monday.size)
        assertEquals(LocalDate.of(2027, 2, 1), monday.first())

        val sunday = monthGrid(YearMonth.of(2026, 11)) // the 1st is a Sunday
        assertEquals(6, sunday.indexOf(LocalDate.of(2026, 11, 1)))
        assertEquals(0, sunday.size % 7)
        assertEquals(30, sunday.count { it != null })
    }

    @Test
    fun mealsAreInSlotOrderAndSkipDeletedRecipes() {
        val meals = listOf(
            MealPlanEntry("1", "2026-12-30", "dinner", "r1"),
            MealPlanEntry("2", "2026-12-30", "breakfast", "r1"),
            MealPlanEntry("3", "2026-12-30", "lunch", "deleted"),
            MealPlanEntry("4", "2026-12-31", "lunch", "r1")
        )
        val day = dayContents(state(meals = meals), LocalDate.of(2026, 12, 30), today)
        assertEquals(listOf("Breakfast" to pasta, "Dinner" to pasta), day.meals)
    }

    @Test
    fun fridgeItemsShowOnTheirBestBeforeDate() {
        val milk = FridgeItem("f1", "Milk", "1", "2026-12-20", "fridge")
        val salt = FridgeItem("f2", "Salt", "1", "", "pantry")
        val fridge = state(fridge = listOf(milk, salt))
        assertEquals(listOf(milk), dayContents(fridge, LocalDate.of(2026, 12, 20), today).fridge)
        assertEquals(emptyList(), dayContents(fridge, today, today).fridge)
    }

    @Test
    fun repeatingRemindersFallOnTheirDays() {
        val monday = LocalDate.of(2026, 12, 28)
        assertEquals(listOf("d", "w", "wd"), remindersOn(monday, reminder("d", "daily"), reminder("w", "weekly", 1), reminder("wd", "weekdays")))
        assertEquals(listOf("d"), remindersOn(LocalDate.of(2027, 1, 2), reminder("d", "daily"), reminder("w", "weekly", 1), reminder("wd", "weekdays")))
        assertEquals(listOf("m"), remindersOn(LocalDate.of(2027, 2, 28), reminder("m", "monthly", 31)))
        assertEquals(emptyList(), remindersOn(LocalDate.of(2027, 3, 28), reminder("m", "monthly", 31)))
    }

    @Test
    fun pastDaysAndOffRemindersAreEmptyAndOneOffsShowToday() {
        assertEquals(emptyList(), remindersOn(today.minusDays(1), reminder("d", "daily")))
        assertEquals(emptyList(), remindersOn(today, reminder("d", "daily", on = false)))
        assertEquals(listOf("once"), remindersOn(today, reminder("once", "")))
        assertEquals(emptyList(), remindersOn(today.plusDays(1), reminder("once", "")))
    }

    @Test
    fun everydayRemindersAreNotMarked() {
        val monday = LocalDate.of(2026, 12, 28)
        val everyday = state(listOf(reminder("d", "daily"), reminder("wd", "weekdays")))
        assertEquals(false, dayContents(everyday, monday, today).markReminders)
        assertEquals(true, dayContents(state(listOf(reminder("w", "weekly", 1))), monday, today).markReminders)
    }
}
