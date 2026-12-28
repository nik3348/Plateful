package com.eightbitstack.plateful

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val monthTitle = DateTimeFormatter.ofPattern("MMMM yyyy")
private val spokenDay = DateTimeFormatter.ofPattern("EEEE d MMMM")
private val weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** A month of meals, best-before dates and reminders. The month shown is the one [selected] is in. */
@Composable
fun CalendarScreen(
    state: PlatefulState,
    today: LocalDate,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onBack: () -> Unit,
    onOpenRecipe: (String) -> Unit,
    onOpenFridge: (String) -> Unit,
    onOpenReminder: (String) -> Unit
) {
    val month = YearMonth.from(selected)
    val weeks = remember(month) { monthGrid(month).chunked(7) }
    val contents = remember(state, month, today) {
        weeks.flatten().filterNotNull().associateWith { dayContents(state, it, today) }
    }
    fun show(other: YearMonth) = onSelect(if (other == YearMonth.from(today)) today else other.atDay(1))

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                BackButton(onBack)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = month.format(monthTitle),
                        fontFamily = PlatefulTheme.serif,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        color = PlatefulTheme.ink,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected != today) {
                        ChunkyButton(onClick = { onSelect(today) }, text = "Today", variant = "ghost", size = "sm")
                    }
                    HeaderIcon(Glyph.LEFT, "Previous month") { show(month.minusMonths(1)) }
                    HeaderIcon(Glyph.RIGHT, "Next month") { show(month.plusMonths(1)) }
                }
            }
        }

        item {
            Column(modifier = Modifier.fillMaxWidth().cardFrame().padding(6.dp)) {
                Row(modifier = Modifier.clearAndSetSemantics {}) { // each day already says its weekday
                    weekdays.forEach {
                        Text(
                            text = it,
                            fontSize = 12.sp,
                            color = PlatefulTheme.inkMute,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).padding(vertical = 6.dp)
                        )
                    }
                }
                weeks.forEach { week ->
                    Row {
                        week.forEach { date ->
                            if (date == null) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                DayCell(
                                    date = date,
                                    contents = contents.getValue(date),
                                    isToday = date == today,
                                    isSelected = date == selected,
                                    onSelect = { onSelect(date) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)
                ) {
                    Legend("Meals", mealMark)
                    Legend("Best before", fridgeMark)
                    Legend("Reminders", reminderMark)
                }
            }
        }

        item {
            val day = contents.getValue(selected)
            Kicker(text = dayLabel(selected.toString(), today.toString()), color = PlatefulTheme.activePalette.primary)
            Spacer(modifier = Modifier.height(8.dp))
            if (day.isEmpty) {
                Text(text = "Nothing on this day.", fontSize = 13.sp, color = PlatefulTheme.inkMute)
            } else {
                Column(modifier = Modifier.fillMaxWidth().cardFrame()) {
                    day.meals.forEach { (slot, recipe) -> DayRow(slot, recipe.name, mealMark) { onOpenRecipe(recipe.id) } }
                    day.fridge.forEach { item -> DayRow("Best before", item.name, fridgeMark) { onOpenFridge(item.id) } }
                    day.reminders.forEach { item -> DayRow(format12hTime(item.time), item.title, reminderMark) { onOpenReminder(item.id) } }
                }
            }
        }
    }
}

private val mealMark: Color @Composable get() = PlatefulTheme.activePalette.primary
private val fridgeMark: Color @Composable get() = PlatefulTheme.danger
private val reminderMark: Color @Composable get() = PlatefulTheme.ink

@Composable
private fun Mark(color: Color) = Box(modifier = Modifier.size(6.dp).background(color, CircleShape))

@Composable
private fun Legend(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Mark(color)
        Text(text = text, fontSize = 12.sp, color = PlatefulTheme.inkMute)
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    contents: DayContents,
    isToday: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier
) {
    val shape = PlatefulTheme.corner(10.dp)
    val spoken = listOfNotNull(
        date.format(spokenDay),
        "today".takeIf { isToday },
        plural(contents.meals.size, "meal").takeIf { contents.meals.isNotEmpty() },
        "${contents.fridge.size} best before".takeIf { contents.fridge.isNotEmpty() },
        plural(contents.reminders.size, "reminder").takeIf { contents.reminders.isNotEmpty() }
    ).joinToString(", ")
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .then(
                if (isSelected) Modifier.background(PlatefulTheme.activePaletteTint).border(1.5.dp, PlatefulTheme.activePalette.primary, shape)
                else Modifier
            )
            .selectable(selected = isSelected, onClick = onSelect)
            .semantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            fontSize = 14.sp,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday) PlatefulTheme.activePalette.primary else PlatefulTheme.ink,
            modifier = Modifier.clearAndSetSemantics {}
        )
        Row(modifier = Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            if (contents.meals.isNotEmpty()) Mark(mealMark)
            if (contents.fridge.isNotEmpty()) Mark(fridgeMark)
            if (contents.markReminders) Mark(reminderMark)
        }
    }
}

@Composable
private fun DayRow(label: String, title: String, mark: Color, onOpen: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Mark(mark)
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = PlatefulTheme.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(text = label, fontSize = 12.sp, color = PlatefulTheme.inkMute)
    }
}
