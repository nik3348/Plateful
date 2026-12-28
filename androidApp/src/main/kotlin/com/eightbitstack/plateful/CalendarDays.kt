package com.eightbitstack.plateful

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** The days of a month in whole weeks from Monday; null pads the first and last week. */
fun monthGrid(month: YearMonth): List<LocalDate?> {
    val before = month.atDay(1).dayOfWeek.value - 1
    val days = List(before) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    return days + List((7 - days.size % 7) % 7) { null }
}

data class DayContents(
    val meals: List<Pair<String, Recipe>>, // slot label and recipe
    val fridge: List<FridgeItem>,
    val reminders: List<Reminder>
) {
    val isEmpty get() = meals.isEmpty() && fridge.isEmpty() && reminders.isEmpty()

    /** Daily and weekday reminders are left out: they would mark nearly every day. */
    val markReminders get() = reminders.any { it.repeat != "daily" && it.repeat != "weekdays" }
}

fun dayContents(state: PlatefulState, date: LocalDate, today: LocalDate): DayContents {
    val key = date.toString()
    return DayContents(
        meals = MEAL_SLOTS.mapNotNull { (slot, label) ->
            val entry = state.mealPlan.firstOrNull { it.date == key && it.slot == slot }
            state.recipes.firstOrNull { it.id == entry?.recipeId }?.let { label to it }
        },
        fridge = state.fridge.filter { it.expiry == key },
        reminders = state.reminders.filter { it.on && isOn(it, date, today) }.sortedBy { it.time }
    )
}

// One-off reminders store no date, so like the home screen they count as today's
private fun isOn(reminder: Reminder, date: LocalDate, today: LocalDate): Boolean = when {
    date < today -> false
    reminder.repeat.isEmpty() -> date == today && reminder.dueToday
    else -> isRepeatDueOn(reminder.repeat, reminder.anchorDay, date.dayOfWeek.value, date.dayOfMonth, date.lengthOfMonth())
}

private fun parseDate(date: String): LocalDate? = runCatching { LocalDate.parse(date) }.getOrNull()

/** Days from one YYYY-MM-DD date to another; 0 if either is not a date. */
fun daysBetween(from: String, to: String): Int {
    val start = parseDate(from) ?: return 0
    val end = parseDate(to) ?: return 0
    return (end.toEpochDay() - start.toEpochDay()).toInt()
}

/** "Today", "Tomorrow" or "Wed 30 Dec". */
fun dayLabel(date: String, today: String): String {
    val day = parseDate(date) ?: return date
    return when (daysBetween(today, date)) {
        0 -> "Today"
        1 -> "Tomorrow"
        else -> day.format(DateTimeFormatter.ofPattern("EEE d MMM"))
    }
}
