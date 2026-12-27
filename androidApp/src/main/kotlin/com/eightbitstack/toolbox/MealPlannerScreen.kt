package com.eightbitstack.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Breakfast / lunch / dinner, in display order.
val MEAL_SLOTS = listOf("breakfast" to "Breakfast", "lunch" to "Lunch", "dinner" to "Dinner")

@Composable
fun MealPlannerScreen(
    state: ToolboxState,
    onSetMealSlot: (date: String, slot: String, recipeId: String) -> Unit,
    onClearMealSlot: (date: String, slot: String) -> Unit,
    onSendWeekToShopping: () -> Unit,
    onSendRecipeToShopping: (String) -> Unit,
    onOpenSearch: () -> Unit
) {
    // The (date, slot) that was tapped, and its recipe. Without one, the sheet picks a recipe.
    // Both stay set while the sheet slides away, so it does not change on the way out.
    var picking by remember { mutableStateOf<Pair<String, String>?>(null) }
    var viewing by remember { mutableStateOf<Recipe?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }

    val days = remember { (0 until 7).map { DateUtils.getTodayPlusDays(it) } }
    val plannedCount = state.mealPlan.count { it.date in days.toSet() }

    fun recipeName(id: String): String? = state.recipes.firstOrNull { it.id == id }?.name
    fun entryFor(date: String, slot: String): MealPlanEntry? =
        state.mealPlan.firstOrNull { it.date == date && it.slot == slot }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            item {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Kicker(text = "Next 7 days", color = ToolboxTheme.activePalette.primary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Meal planner",
                                fontFamily = ToolboxTheme.serif,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Medium,
                                color = ToolboxTheme.ink,
                                lineHeight = 34.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            HeaderIcon("🔍", "Search", onOpenSearch)
                            if (plannedCount > 0) {
                                ChunkyButton(
                                    onClick = onSendWeekToShopping,
                                    text = "Add to list",
                                    size = "sm",
                                    icon = { Text("🛒", fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                }
            }

            if (state.recipes.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 40.dp)
                            .border(ToolboxTheme.stroke(1.5.dp), ToolboxTheme.line, ToolboxTheme.corner(14.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Save a recipe first, then plan it onto a day.",
                            color = ToolboxTheme.inkMute,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                items(days.size) { index ->
                    val date = days[index]
                    val label = when (index) {
                        0 -> "Today"
                        1 -> "Tomorrow"
                        else -> weekdayShort(date)
                    }
                    Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                        DayCard(
                            label = label,
                            slotEntry = { slot -> entryFor(date, slot)?.let { recipeName(it.recipeId) } },
                            onPick = { slot ->
                                picking = date to slot
                                viewing = state.recipes.firstOrNull { it.id == entryFor(date, slot)?.recipeId }
                                sheetOpen = true
                            }
                        )
                    }
                }
            }
        }

        // Recipe picker for the tapped (date, slot)
        val pick = picking
        Sheet(
            open = sheetOpen,
            onClose = { sheetOpen = false },
            title = viewing?.name ?: pick?.let { (_, slot) -> "Plan ${MEAL_SLOTS.firstOrNull { it.first == slot }?.second ?: slot}" }
        ) {
            val recipe = viewing
            if (pick != null && recipe != null) {
                RecipeDetail(recipe) {
                    Column {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            ChunkyButton(
                                onClick = {
                                    onSendRecipeToShopping(recipe.id)
                                    sheetOpen = false
                                },
                                text = "Add to list",
                                modifier = Modifier.weight(1f)
                            )
                            ChunkyButton(onClick = { viewing = null }, text = "Change", variant = "outline", modifier = Modifier.weight(1f))
                        }
                        ChunkyButton(
                            onClick = {
                                onClearMealSlot(pick.first, pick.second)
                                sheetOpen = false
                            },
                            text = "Clear",
                            variant = "danger"
                        )
                    }
                }
            } else if (pick != null) {
                val (date, slot) = pick
                val current = entryFor(date, slot)
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    state.recipes.sortedBy { it.name.lowercase() }.forEach { recipe ->
                        val selected = current?.recipeId == recipe.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(ToolboxTheme.corner(12.dp))
                                .background(if (selected) ToolboxTheme.activePaletteTint else ToolboxTheme.surface)
                                .border(
                                    ToolboxTheme.stroke(1.dp),
                                    if (selected) ToolboxTheme.activePaletteBorder else ToolboxTheme.line,
                                    ToolboxTheme.corner(12.dp)
                                )
                                .clickable {
                                    onSetMealSlot(date, slot, recipe.id)
                                    sheetOpen = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = recipe.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ToolboxTheme.ink,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${recipe.ingredients.size} ingr.",
                                fontFamily = ToolboxTheme.mono,
                                fontSize = 12.sp,
                                color = ToolboxTheme.inkMute
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun DayCard(
    label: String,
    slotEntry: (slot: String) -> String?,
    onPick: (slot: String) -> Unit
) {
    Card {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                fontFamily = ToolboxTheme.sans,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = ToolboxTheme.ink
            )
            Spacer(modifier = Modifier.height(8.dp))
            MEAL_SLOTS.forEachIndexed { index, (slotId, slotLabel) ->
                val planned = slotEntry(slotId)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ToolboxTheme.corner(8.dp))
                        .clickable { onPick(slotId) }
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = slotLabel,
                        fontFamily = ToolboxTheme.mono,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = ToolboxTheme.tracking(0.5.sp),
                        color = ToolboxTheme.inkMute,
                        modifier = Modifier.width(78.dp)
                    )
                    if (planned != null) {
                        Text(
                            text = planned,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ToolboxTheme.ink,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Text(
                            text = "— tap to plan",
                            fontSize = 13.sp,
                            color = ToolboxTheme.inkMute,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (index != MEAL_SLOTS.lastIndex) {
                    Rule()
                }
            }
        }
    }
}
