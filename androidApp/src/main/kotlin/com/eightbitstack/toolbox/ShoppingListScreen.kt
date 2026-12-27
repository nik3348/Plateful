package com.eightbitstack.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShoppingListScreen(
    state: ToolboxState,
    onSaveItem: (opened: ShoppingListItem?, name: String, qty: String) -> Unit,
    onToggleItem: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearChecked: () -> Unit,
    putAwayOpen: Boolean,
    onPutAwayOpen: (Boolean) -> Unit,
    onPutAway: (Map<String, String>) -> Unit,
    openRequest: OpenRequest?,
    onOpenHandled: () -> Unit
) {
    var expandedId by remember { mutableStateOf<String?>(null) }
    var editSheetOpen by remember { mutableStateOf(false) }
    var editFor by remember { mutableStateOf<ShoppingListItem?>(null) }

    val items = state.shoppingList
    val checkedItems = items.filter { it.checked }
    val uncheckedItems = items.filter { !it.checked }

    HandleOpenRequest(openRequest, onOpenHandled) { id ->
        val item = state.shoppingList.firstOrNull { it.id == id }
        if (id == null || item != null) {
            editFor = item
            editSheetOpen = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Header
            item {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    val kickerText = buildString {
                        append("${uncheckedItems.size} left")
                        if (checkedItems.isNotEmpty()) append(" · ${checkedItems.size} in cart")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Kicker(text = kickerText, color = ToolboxTheme.shoppingAccent)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Shopping",
                                fontFamily = ToolboxTheme.serif,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Medium,
                                color = ToolboxTheme.ink,
                                lineHeight = 34.sp
                            )
                        }
                        if (checkedItems.isNotEmpty()) {
                            Row {
                                ChunkyButton(onClick = onClearChecked, text = "Clear", variant = "ghost", size = "sm")
                                ChunkyButton(onClick = { onPutAwayOpen(true) }, text = "Put away", variant = "outline", size = "sm")
                            }
                        }
                    }
                }
            }

            // Item list — receipt-style card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(top = 8.dp)
                ) {
                    if (items.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp)
                                .border(ToolboxTheme.stroke(1.5.dp), ToolboxTheme.line, ToolboxTheme.corner(14.dp))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "List is empty. Tap + to add your first item.",
                                color = ToolboxTheme.inkMute,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .cardFrame()
                        ) {
                            Column {
                                items.forEachIndexed { index, item ->
                                    key(item.id) {
                                        val expanded = expandedId == item.id
                                        val isLast = index == items.lastIndex
                                        ShoppingItemRow(
                                            item = item,
                                            expanded = expanded,
                                            isLast = isLast,
                                            onExpand = { expandedId = if (expanded) null else item.id },
                                            onToggle = {
                                                onToggleItem(item.id)
                                            },
                                            onEdit = {
                                                editFor = item
                                                editSheetOpen = true
                                                expandedId = null
                                            },
                                            onDelete = {
                                                onDeleteItem(item.id)
                                                expandedId = null
                                            },
                                            swipeLeft = state.settings.swipe.shoppingLeft,
                                            swipeRight = state.settings.swipe.shoppingRight
                                        )
                                    }
                                }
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
                editSheetOpen = true
            }
        )

        // Edit Sheet
        Sheet(
            open = editSheetOpen,
            onClose = { editSheetOpen = false },
            title = if (editFor != null) "Edit item" else "Add to list"
        ) {
            ShoppingItemForm(
                initial = editFor,
                onSave = { name, qty ->
                    onSaveItem(editFor, name, qty)
                    editSheetOpen = false
                    editFor = null
                }
            )
        }

        // The connector may take away the last ticked item
        LaunchedEffect(putAwayOpen, checkedItems.isEmpty()) {
            if (putAwayOpen && checkedItems.isEmpty()) onPutAwayOpen(false)
        }
        Sheet(open = putAwayOpen && checkedItems.isNotEmpty(), onClose = { onPutAwayOpen(false) }, title = "Put away") {
            PutAwayForm(state) {
                onPutAway(it)
                onPutAwayOpen(false)
            }
        }
    }
}

/** A section for each ticked item, starting with where it was last kept. */
@Composable
private fun PutAwayForm(state: ToolboxState, onSave: (Map<String, String>) -> Unit) {
    // Kept as they were while the sheet slides away after saving
    var shown by remember { mutableStateOf(state) }
    SideEffect { if (state.shoppingList.any { it.checked }) shown = state }
    val ticked = shown.shoppingList.filter { it.checked }

    var picked by remember { mutableStateOf(emptyMap<String, String>()) }
    fun sectionOf(item: ShoppingListItem) =
        picked[item.id]?.takeIf { id -> shown.sections.any { it.id == id } } ?: shown.sectionFor(item.name).id

    val sheet = LocalSheetGuard.current
    val changed = picked.isNotEmpty()
    SideEffect { sheet.changed = changed }

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            ticked.forEach { item ->
                key(item.id) {
                    Text(text = item.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ToolboxTheme.ink)
                    SectionChips(shown.sections, selected = sectionOf(item)) { picked = picked + (item.id to it) }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChunkyButton(onClick = { sheet.close() }, text = "Cancel", variant = "outline", modifier = Modifier.weight(1f))
            ChunkyButton(onClick = { onSave(ticked.associate { it.id to sectionOf(it) }) }, text = "Save", modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun ShoppingItemRow(
    item: ShoppingListItem,
    expanded: Boolean,
    isLast: Boolean,
    onExpand: () -> Unit,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    swipeLeft: String,
    swipeRight: String
) {
    val danger = ToolboxTheme.danger
    val ok = ToolboxTheme.ok
    val accent = ToolboxTheme.activePalette.primary

    fun actionFor(key: String): SwipeAction? = when (key) {
        "delete" -> SwipeAction(Glyph.DELETE, danger, onDelete)
        "check" -> SwipeAction(if (item.checked) Glyph.UNDO else Glyph.CHECK, ok, onToggle)
        "edit" -> SwipeAction(Glyph.EDIT, accent, onEdit)
        else -> null
    }

    SwipeableRow(
        leftAction = actionFor(swipeLeft),
        rightAction = actionFor(swipeRight)
    ) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (item.checked) ToolboxTheme.bgSubtle else ToolboxTheme.surface)
                .clickable { onExpand() }
                .padding(start = 2.dp, end = 14.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CheckBox(checked = item.checked, label = item.name, onToggle = onToggle)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (item.checked) ToolboxTheme.inkMute else ToolboxTheme.ink,
                    textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1
                )
                if (item.qty.isNotEmpty()) {
                    Text(
                        text = item.qty,
                        fontFamily = ToolboxTheme.mono,
                        fontSize = 12.sp,
                        color = ToolboxTheme.inkMute,
                        modifier = Modifier.padding(top = 1.dp),
                        letterSpacing = ToolboxTheme.tracking(0.5.sp)
                    )
                }
            }

            // Expand arrow
            GlyphIcon(if (expanded) Glyph.DOWN else Glyph.RIGHT, size = 16.dp, modifier = Modifier.padding(start = 4.dp))
        }

        if (expanded) {
            Rule()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ToolboxTheme.bg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChunkyButton(
                    onClick = onEdit,
                    text = "Edit",
                    variant = "outline",
                    size = "sm"
                )
                Spacer(modifier = Modifier.weight(1f))
                ChunkyButton(
                    onClick = onDelete,
                    text = "Delete",
                    variant = "danger",
                    size = "sm"
                )
            }
        }

        if (!isLast && !expanded) {
            Rule()
        }
    }
    } // end SwipeableRow
}

@Composable
fun ShoppingItemForm(
    initial: ShoppingListItem?,
    onSave: (name: String, qty: String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var qty by remember { mutableStateOf(initial?.qty ?: "") }

    val canSave = name.trim().isNotEmpty()
    val sheet = LocalSheetGuard.current
    val changed = name != (initial?.name ?: "") || qty != (initial?.qty ?: "") // read here, not in SideEffect, so edits are tracked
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
                placeholder = "2 cartons",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(name, qty) })
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ChunkyButton(onClick = { sheet.close() }, text = "Cancel", variant = "outline", modifier = Modifier.weight(1f))
            ChunkyButton(
                onClick = { onSave(name, qty) },
                text = "Save",
                modifier = Modifier.weight(1f),
                enabled = canSave
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
