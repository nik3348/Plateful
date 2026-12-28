package com.eightbitstack.plateful

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
    state: PlatefulState,
    onUsed: (String) -> Unit,
    onBuyAgain: (String) -> Unit,
    onSetLow: (id: String, low: Boolean) -> Unit,
    onSetCollapsed: (id: String, collapsed: Boolean) -> Unit,
    onAddSection: (String) -> Boolean,
    onRenameSection: (id: String, name: String) -> Boolean,
    onMoveSection: (id: String, index: Int) -> Unit,
    onDeleteSection: (id: String, moveTo: String?) -> Unit,
    onSaveItem: (opened: FridgeItem?, name: String, qty: String, date: String, location: String) -> Unit,
    openRequest: OpenRequest?,
    onOpenHandled: () -> Unit
) {
    var expandedId by remember { mutableStateOf<String?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var editFor by remember { mutableStateOf<FridgeItem?>(null) }

    var sectionsOpen by remember { mutableStateOf(false) }
    var chosenId by remember { mutableStateOf<String?>(null) }
    val chosen = state.sections.firstOrNull { it.id == chosenId } // null is All, also once it was deleted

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
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Kicker(text = plural(state.fridge.size, "item"), color = PlatefulTheme.activePalette.primary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Kitchen",
                            fontFamily = PlatefulTheme.serif,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Medium,
                            color = PlatefulTheme.ink,
                            lineHeight = 34.sp,
                            modifier = Modifier.weight(1f)
                        )
                        ChunkyButton(onClick = { sectionsOpen = true }, text = "Edit sections", variant = "outline", size = "sm")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(active = chosen == null, onClick = { chosenId = null }, text = "All")
                    state.sections.forEach { FilterChip(active = it == chosen, onClick = { chosenId = it.id }, text = it.name) }
                }
            }
            if (chosen == null && state.fridge.isEmpty()) {
                item { EmptyNote("Nothing here. Tick things off your shopping list, then tap Put away.") }
            } else if (chosen != null && state.itemsIn(chosen.id).isEmpty()) {
                item { EmptyNote("Nothing in ${chosen.name} yet.") }
            }
            val shown = if (chosen == null) state.sections else listOf(chosen)
            items(shown.filter { state.itemsIn(it.id).isNotEmpty() }, key = { it.id }) { section ->
                val items = state.itemsIn(section.id)
                val open = chosen != null || !section.collapsed
                Column(modifier = Modifier.padding(bottom = if (open) 14.dp else 0.dp)) {
                    if (chosen == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClickLabel = if (open) "Collapse" else "Expand", role = Role.Button) {
                                    onSetCollapsed(section.id, open)
                                }
                                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlyphIcon(if (open) Glyph.DOWN else Glyph.RIGHT, size = 16.dp)
                            Kicker(text = section.name, color = PlatefulTheme.inkMute, modifier = Modifier.weight(1f))
                            Kicker(text = "${items.size}", color = PlatefulTheme.inkMute)
                        }
                    }
                    if (open) Column(modifier = Modifier.fillMaxWidth().cardFrame()) {
                        items.forEachIndexed { index, item ->
                            key(item.id) {
                                val expanded = expandedId == item.id
                                FridgeRow(
                                    item = item,
                                    expanded = expanded,
                                    onExpand = { expandedId = if (expanded) null else item.id },
                                    onUsed = { onUsed(item.id) },
                                    onBuyAgain = { onBuyAgain(item.id) },
                                    onToggleLow = { onSetLow(item.id, !item.low) },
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
            title = if (editFor != null) "Edit item" else "Add to kitchen"
        ) {
            FridgeForm(
                initial = editFor,
                sections = state.sections,
                startIn = editFor?.let { state.sectionOf(it).id } ?: state.sectionOrFirst(chosen?.id).id,
                onSave = { name, qty, date, location ->
                    onSaveItem(editFor, name, qty, date, location)
                    sheetOpen = false
                }
            )
        }

        Sheet(open = sectionsOpen, onClose = { sectionsOpen = false }, title = "Sections") {
            EditSections(
                state = state,
                onAdd = onAddSection,
                onRename = onRenameSection,
                onMove = onMoveSection,
                onDelete = { id, moveTo ->
                    onDeleteSection(id, moveTo)
                    sectionsOpen = false // it would cover the Undo message
                }
            )
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    Text(
        text = text,
        color = PlatefulTheme.inkMute,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .border(PlatefulTheme.stroke(1.5.dp), PlatefulTheme.line, PlatefulTheme.corner(14.dp))
            .padding(16.dp)
    )
}

@Composable
private fun FridgeRow(
    item: FridgeItem,
    expanded: Boolean,
    onExpand: () -> Unit,
    onUsed: () -> Unit,
    onBuyAgain: () -> Unit,
    onToggleLow: () -> Unit,
    onEdit: () -> Unit,
    swipe: SwipeSettings
) {
    val ok = PlatefulTheme.ok
    val accent = PlatefulTheme.activePalette.primary
    fun actionFor(key: String): SwipeAction? = when (key) {
        "consume" -> SwipeAction(Glyph.CHECK, ok, onUsed)
        "restock" -> SwipeAction(Glyph.LIST, accent, onBuyAgain)
        "low" -> SwipeAction(Glyph.DOWN, accent, onToggleLow)
        "edit" -> SwipeAction(Glyph.EDIT, accent, onEdit)
        else -> null
    }

    SwipeableRow(leftAction = actionFor(swipe.fridgeLeft), rightAction = actionFor(swipe.fridgeRight)) {
        Column(modifier = Modifier.fillMaxWidth().background(PlatefulTheme.surface)) {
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
                        color = PlatefulTheme.ink,
                        modifier = Modifier.weight(1f)
                    )
                    Text(text = item.qty, fontSize = 13.sp, color = PlatefulTheme.inkMute)
                }
                val details = listOfNotNull(
                    "Running low".takeIf { item.low },
                    bestBeforeLabel(item.expiry, DateUtils.daysUntil(item.expiry))
                )
                if (details.isNotEmpty()) {
                    Text(text = details.joinToString(" · "), fontSize = 12.sp, color = PlatefulTheme.inkMute)
                }
            }
            if (expanded) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChunkyButton(onClick = onUsed, text = "Used", size = "sm")
                    ChunkyButton(onClick = onBuyAgain, text = "Buy again", variant = "outline", size = "sm")
                    ChunkyButton(onClick = onToggleLow, text = if (item.low) "Not low" else "Running low", variant = "outline", size = "sm")
                    ChunkyButton(onClick = onEdit, text = "Edit", variant = "ghost", size = "sm")
                }
            }
        }
    }
}

@Composable
private fun FridgeForm(
    initial: FridgeItem?,
    sections: List<KitchenSection>,
    startIn: String,
    onSave: (name: String, qty: String, date: String, location: String) -> Unit
) {
    val start = remember { listOf(initial?.name ?: "", initial?.qty ?: "", initial?.expiry ?: "", startIn) }
    var name by remember { mutableStateOf(start[0]) }
    var qty by remember { mutableStateOf(start[1]) }
    var date by remember { mutableStateOf(start[2]) }
    var location by remember { mutableStateOf(start[3]) }

    val canSave = name.isNotBlank()
    val save = { onSave(name.trim(), qty.trim(), date, location) }
    val sheet = LocalSheetGuard.current
    val changed = listOf(name, qty, date, location) != start // read here, not in SideEffect, so edits are tracked
    SideEffect { sheet.changed = changed }

    SheetForm(onSave = save, canSave = canSave) {
        Field(label = "Item") {
            TextInput(
                value = name,
                onChange = { name = it },
                placeholder = "Oat milk",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                autoFocus = true
            )
        }
        Field(label = "Quantity (optional)") {
            TextInput(
                value = qty,
                onChange = { qty = it },
                placeholder = "1 carton",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canSave) save() })
            )
        }
        Field(label = "Where") {
            SectionChips(sections, selected = location) { location = it }
        }
        Field(label = "Best before (optional)") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DateField(value = date, onChange = { date = it }, modifier = Modifier.weight(1f))
                if (date.isNotEmpty()) ChunkyButton(onClick = { date = "" }, text = "Clear", variant = "ghost", size = "sm")
            }
        }
    }
}
