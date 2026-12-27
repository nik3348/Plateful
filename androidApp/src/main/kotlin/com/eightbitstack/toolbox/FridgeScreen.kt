package com.eightbitstack.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Null when the item has no date: dates are optional. */
fun bestBeforeLabel(date: String, days: Int): String? = when {
    date.isEmpty() -> null
    days < 0 -> "${plural(-days, "day")} past best before"
    days == 0 -> "Best before today"
    days == 1 -> "Best before tomorrow"
    else -> "Best before in $days days"
}

@Composable
fun FridgeScreen(
    state: ToolboxState,
    onUsed: (String) -> Unit,
    onBuyAgain: (String) -> Unit,
    onSaveItem: (opened: FridgeItem?, name: String, qty: String, date: String, location: String) -> Unit,
    onOpenSearch: () -> Unit,
    openRequest: OpenRequest?,
    onOpenHandled: () -> Unit
) {
    var expandedId by remember { mutableStateOf<String?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var editFor by remember { mutableStateOf<FridgeItem?>(null) }

    // Dated items first, soonest on top
    val items = remember(state.fridge) {
        state.fridge.sortedWith(compareBy({ it.expiry.ifEmpty { "9999" } }, { it.name.lowercase() }))
    }

    HandleOpenRequest(openRequest, onOpenHandled) { id ->
        val item = state.fridge.firstOrNull { it.id == id }
        if (id == null || item != null) {
            editFor = item
            sheetOpen = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 170.dp)
        ) {
            item {
                Row(modifier = Modifier.padding(top = 6.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Kicker(text = plural(items.size, "item"), color = ToolboxTheme.activePalette.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Fridge",
                            fontFamily = ToolboxTheme.serif,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Medium,
                            color = ToolboxTheme.ink,
                            lineHeight = 34.sp
                        )
                    }
                    HeaderIcon("🔍", "Search", onOpenSearch)
                }
            }
            item {
                if (items.isEmpty()) {
                    Text(
                        text = "Nothing here. Tick things off your shopping list, then tap To fridge.",
                        color = ToolboxTheme.inkMute,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(ToolboxTheme.stroke(1.5.dp), ToolboxTheme.line, ToolboxTheme.corner(14.dp))
                            .padding(16.dp)
                    )
                } else {
                    Column(modifier = Modifier.fillMaxWidth().cardFrame()) {
                        items.forEachIndexed { index, item ->
                            key(item.id) {
                                val expanded = expandedId == item.id
                                FridgeRow(
                                    item = item,
                                    expanded = expanded,
                                    onExpand = { expandedId = if (expanded) null else item.id },
                                    onUsed = { onUsed(item.id) },
                                    onBuyAgain = { onBuyAgain(item.id) },
                                    onEdit = {
                                        editFor = item
                                        sheetOpen = true
                                        expandedId = null
                                    },
                                    swipe = state.settings.swipe
                                )
                                if (index != items.lastIndex) Rule()
                            }
                        }
                    }
                }
            }
        }

        AddButton(
            text = "Add",
            onClick = {
                editFor = null
                sheetOpen = true
            }
        )

        Sheet(
            open = sheetOpen,
            onClose = { sheetOpen = false },
            title = if (editFor != null) "Edit item" else "Add to fridge"
        ) {
            FridgeForm(
                initial = editFor,
                onSave = { name, qty, date, location ->
                    onSaveItem(editFor, name, qty, date, location)
                    sheetOpen = false
                }
            )
        }
    }
}

@Composable
private fun FridgeRow(
    item: FridgeItem,
    expanded: Boolean,
    onExpand: () -> Unit,
    onUsed: () -> Unit,
    onBuyAgain: () -> Unit,
    onEdit: () -> Unit,
    swipe: SwipeSettings
) {
    val ok = ToolboxTheme.ok
    val accent = ToolboxTheme.activePalette.primary
    fun actionFor(key: String): SwipeAction? = when (key) {
        "consume" -> SwipeAction("✓", ok, onUsed)
        "restock" -> SwipeAction("🛒", accent, onBuyAgain)
        "edit" -> SwipeAction("✏️", accent, onEdit)
        else -> null
    }

    SwipeableRow(leftAction = actionFor(swipe.fridgeLeft), rightAction = actionFor(swipe.fridgeRight)) {
        Column(modifier = Modifier.fillMaxWidth().background(ToolboxTheme.surface)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onExpand)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row {
                    Text(
                        text = item.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ToolboxTheme.ink,
                        modifier = Modifier.weight(1f)
                    )
                    Text(text = item.qty, fontSize = 13.sp, color = ToolboxTheme.inkMute)
                }
                val details = listOfNotNull(
                    item.location.replaceFirstChar { it.uppercase() }.takeIf { item.location != "fridge" },
                    bestBeforeLabel(item.expiry, DateUtils.daysUntil(item.expiry))
                )
                if (details.isNotEmpty()) {
                    Text(text = details.joinToString(" · "), fontSize = 12.sp, color = ToolboxTheme.inkMute)
                }
            }
            if (expanded) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChunkyButton(onClick = onUsed, text = "Used", size = "sm")
                    ChunkyButton(onClick = onBuyAgain, text = "Buy again", variant = "outline", size = "sm")
                    ChunkyButton(onClick = onEdit, text = "Edit", variant = "ghost", size = "sm")
                }
            }
        }
    }
}

@Composable
private fun FridgeForm(
    initial: FridgeItem?,
    onSave: (name: String, qty: String, date: String, location: String) -> Unit
) {
    val start = listOf(initial?.name ?: "", initial?.qty ?: "", initial?.expiry ?: "", initial?.location ?: "fridge")
    var name by remember { mutableStateOf(start[0]) }
    var qty by remember { mutableStateOf(start[1]) }
    var date by remember { mutableStateOf(start[2]) }
    var location by remember { mutableStateOf(start[3]) }

    val canSave = name.isNotBlank()
    val save = { onSave(name.trim(), qty.trim().ifEmpty { "1" }, date, location) }
    val sheet = LocalSheetGuard.current
    val changed = listOf(name, qty, date, location) != start // read here, not in SideEffect, so edits are tracked
    SideEffect { sheet.changed = changed }

    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Field(label = "Item") {
            TextInput(
                value = name,
                onChange = { name = it },
                placeholder = "Oat milk",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                autoFocus = true
            )
        }
        Field(label = "Quantity") {
            TextInput(
                value = qty,
                onChange = { qty = it },
                placeholder = "1 carton",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canSave) save() })
            )
        }
        Field(label = "Where") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("fridge", "freezer", "pantry").forEach {
                    FilterChip(active = location == it, onClick = { location = it }, text = it)
                }
            }
        }
        Field(label = "Best before (optional)") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DateField(value = date, onChange = { date = it }, modifier = Modifier.weight(1f))
                if (date.isNotEmpty()) ChunkyButton(onClick = { date = "" }, text = "Clear", variant = "ghost", size = "sm")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ChunkyButton(onClick = { sheet.close() }, text = "Cancel", variant = "outline", modifier = Modifier.weight(1f))
            ChunkyButton(onClick = save, text = "Save", modifier = Modifier.weight(1f), enabled = canSave)
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
