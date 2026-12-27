package com.eightbitstack.toolbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SearchScreen(
    state: ToolboxState,
    today: String,
    query: String,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    onOpen: (Feature, id: String) -> Unit,
    onAction: (ActionId) -> Unit,
    onAddShopping: (String) -> Unit,
    onAddFridge: (String) -> Unit,
    onRecipeToList: (String) -> Unit,
    onPlanRecipe: (id: String, date: String, slot: String) -> Unit,
    onTickShopping: (String) -> Unit,
    onUsed: (String) -> Unit,
    onBuyAgain: (String) -> Unit,
    onReminderDone: (String) -> Unit
) {
    val focus = LocalFocusManager.current
    // Coming back to earlier results, the keyboard would only cover them
    val focusAtStart = remember { query.isEmpty() }
    var planning by remember { mutableStateOf<String?>(null) }
    var planOpen by remember { mutableStateOf(false) }

    // The keyboard goes away first, or it would hide the Undo message
    fun act(action: () -> Unit) {
        focus.clearFocus()
        action()
    }

    val groups = remember(state, query, today) { search(state, query, today) }
    val typed = query.trim()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 8.dp)) {
            Row(modifier = Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                HeaderIcon("←", "Back", onBack)
                TextInput(
                    value = query,
                    onChange = onQuery,
                    placeholder = "Search or do something",
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    autoFocus = focusAtStart
                )
                if (query.isNotEmpty()) HeaderIcon("✕", "Clear search") { onQuery("") }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 170.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (groups.isEmpty()) {
                    item { Text(text = "Nothing found.", fontSize = 13.sp, color = ToolboxTheme.inkMute) }
                }
                items(groups, key = { it.feature }) { group ->
                    Group(group.feature.label) {
                        val rows = group.items.map<SearchItem, @Composable () -> Unit> { item ->
                            {
                                ResultRow(item.title, item.detail, onClick = { act { onOpen(group.feature, item.id) } }) {
                                    when (group.feature) {
                                        Feature.RECIPES -> {
                                            RowButton("Plan") { act { planning = item.id; planOpen = true } }
                                            RowButton("Add to list") { act { onRecipeToList(item.id) } }
                                        }
                                        Feature.SHOPPING -> {
                                            val ticked = state.shoppingList.any { it.id == item.id && it.checked }
                                            RowButton(if (ticked) "Untick" else "Tick off") { act { onTickShopping(item.id) } }
                                        }
                                        Feature.FRIDGE -> {
                                            RowButton("Used") { act { onUsed(item.id) } }
                                            RowButton("Buy again") { act { onBuyAgain(item.id) } }
                                        }
                                        Feature.REMINDERS -> if (state.reminders.any { it.id == item.id && it.on && it.dueToday }) {
                                            RowButton(if (item.id in state.doneIds) "Not done" else "Done") { act { onReminderDone(item.id) } }
                                        }
                                        Feature.PLAN, Feature.SETTINGS -> {}
                                    }
                                }
                            }
                        } + group.actions.map { action -> { ActionRow(action.label) { act { onAction(action.id) } } } }
                        rows.forEachIndexed { index, row ->
                            if (index > 0) Rule()
                            row()
                        }
                    }
                }
                if (typed.isNotEmpty()) {
                    item {
                        Group("Add") {
                            ActionRow("Add “$typed” to shopping list") { act { onAddShopping(typed) } }
                            Rule()
                            ActionRow("Add “$typed” to fridge") { act { onAddFridge(typed) } }
                        }
                    }
                }
            }
        }

        Sheet(
            open = planOpen,
            onClose = { planOpen = false },
            title = state.recipes.firstOrNull { it.id == planning }?.name
        ) {
            Column {
                AddToPlanPanel(
                    onAddToMealPlan = { date, slot ->
                        // The connector may have deleted it while the sheet was open
                        planning?.takeIf { id -> state.recipes.any { it.id == id } }?.let { onPlanRecipe(it, date, slot) }
                        planOpen = false
                    },
                    onCancel = { planOpen = false }
                )
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column {
        Kicker(text = title, color = ToolboxTheme.activePalette.primary, modifier = Modifier.padding(bottom = 6.dp))
        Column(modifier = Modifier.fillMaxWidth().cardFrame()) { content() }
    }
}

@Composable
private fun ResultRow(title: String, detail: String, onClick: () -> Unit, buttons: @Composable RowScope.() -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).heightIn(min = 48.dp).padding(start = 14.dp, top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.Center) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = ToolboxTheme.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(text = detail, fontSize = 12.sp, color = ToolboxTheme.inkMute, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        buttons()
    }
}

@Composable
private fun RowButton(text: String, onClick: () -> Unit) =
    ChunkyButton(onClick = onClick, text = text, variant = "ghost", size = "sm")

@Composable
private fun ActionRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 14.sp, color = ToolboxTheme.ink, modifier = Modifier.weight(1f))
        Text(text = "→", fontSize = 12.sp, color = ToolboxTheme.inkMute)
    }
}
