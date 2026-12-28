package com.eightbitstack.plateful

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun planSummary(state: PlatefulState, today: String): String {
    val meals = state.mealPlan.filter { it.date == today }
        .mapNotNull { meal -> state.recipes.firstOrNull { it.id == meal.recipeId }?.name }
    return when (meals.size) {
        0 -> "Nothing today"
        1 -> meals.first()
        else -> "${meals.size} meals today"
    }
}

/** What sits under the recipe book, in the order food moves: plan, list, kitchen. */
@Composable
fun HomeWidgets(
    state: PlatefulState,
    onNavigate: (String) -> Unit,
    onToggleReminder: (String) -> Unit
) {
    val toBuy = state.shoppingList.count { !it.checked }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val modifier = Modifier.weight(1f).fillMaxHeight()
            SmallWidget("Meal plan", planSummary(state, DateUtils.getTodayPlusDays(0)), { onNavigate("mealplanner") }, modifier)
            SmallWidget("Shopping", if (toBuy == 0) "Nothing to buy" else "$toBuy to buy", { onNavigate("shopping") }, modifier)
            SmallWidget("Kitchen", if (state.fridge.isEmpty()) "Empty" else plural(state.fridge.size, "item"), { onNavigate("fridge") }, modifier)
        }
        RemindersWidget(state, onOpen = { onNavigate("reminders") }, onToggle = onToggleReminder)
    }
}

@Composable
private fun Modifier.widgetFrame(onClick: () -> Unit): Modifier {
    val shape = PlatefulTheme.corner(14.dp)
    return clip(shape)
        .background(PlatefulTheme.surface)
        .border(1.dp, PlatefulTheme.line, shape)
        .clickable(onClick = onClick)
}

@Composable
private fun SmallWidget(title: String, value: String, onClick: () -> Unit, modifier: Modifier) {
    Column(modifier = modifier.widgetFrame(onClick).heightIn(min = 64.dp).padding(10.dp)) {
        Text(text = title, fontSize = 12.sp, color = PlatefulTheme.inkMute)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PlatefulTheme.ink, maxLines = 2)
    }
}

@Composable
private fun RemindersWidget(state: PlatefulState, onOpen: () -> Unit, onToggle: (String) -> Unit) {
    val today = state.reminders.filter { it.on && it.dueToday }.sortedBy { it.time }
    Column(modifier = Modifier.fillMaxWidth().widgetFrame(onOpen).padding(vertical = 10.dp)) {
        Text(
            text = "Reminders today",
            fontSize = 12.sp,
            color = PlatefulTheme.inkMute,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        if (today.isEmpty()) {
            Text(
                text = "Nothing today",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PlatefulTheme.ink,
                modifier = Modifier.padding(start = 10.dp, top = 4.dp)
            )
        }
        today.take(3).forEach { reminder ->
            val done = reminder.id in state.doneIds
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 10.dp)) {
                CheckBox(checked = done, label = reminder.title, onToggle = { onToggle(reminder.id) })
                Text(
                    text = reminder.title,
                    fontSize = 14.sp,
                    color = if (done) PlatefulTheme.inkMute else PlatefulTheme.ink,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(text = format12hTime(reminder.time), fontSize = 12.sp, color = PlatefulTheme.inkMute)
            }
        }
        if (today.size > 3) {
            Text(
                text = "+ ${today.size - 3} more",
                fontSize = 12.sp,
                color = PlatefulTheme.inkMute,
                modifier = Modifier.padding(start = 10.dp, top = 4.dp)
            )
        }
    }
}

// Helpers for formatted text
fun format12hTime(timeStr: String): String {
    val parts = timeStr.split(":")
    if (parts.size < 2) return timeStr
    val h = parts[0].toIntOrNull() ?: 9
    val m = parts[1].toIntOrNull() ?: 0
    val am = h < 12
    val h12 = if (h == 0) 12 else if (h > 12) h - 12 else h
    return "$h12:${m.toString().padStart(2, '0')} ${if (am) "AM" else "PM"}"
}
