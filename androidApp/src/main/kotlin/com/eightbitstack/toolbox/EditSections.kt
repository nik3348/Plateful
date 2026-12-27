package com.eightbitstack.toolbox

import androidx.compose.foundation.layout.*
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

/** Goes in a [Sheet]. [onAdd] and [onRename] return false when the name is blank or taken. */
@Composable
fun EditSections(
    state: ToolboxState,
    onAdd: (String) -> Boolean,
    onRename: (id: String, name: String) -> Boolean,
    onMove: (id: String, index: Int) -> Unit,
    onDelete: (id: String, moveTo: String?) -> Unit
) {
    var renaming by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var renameRefused by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var addRefused by remember { mutableStateOf(false) }

    // Also turns off renaming and deleting, which would drop what was typed
    val sheet = LocalSheetGuard.current
    val changed = newName.isNotBlank() || state.sections.any { it.id == renaming && it.name != renameText }
    SideEffect { sheet.changed = changed }

    Column(modifier = Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())) {
        state.sections.forEachIndexed { index, section ->
            key(section.id) {
                if (renaming == section.id) {
                    val save = {
                        renameRefused = !onRename(section.id, renameText)
                        if (!renameRefused) renaming = null
                    }
                    NameField(renameText, { renameText = it; renameRefused = false }, "Save", save, renameRefused, autoFocus = true)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = section.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ToolboxTheme.ink,
                            modifier = Modifier.weight(1f).padding(vertical = 8.dp)
                        )
                        HeaderIcon(Glyph.UP, "Move ${section.name} up", enabled = index > 0) { onMove(section.id, index - 1) }
                        HeaderIcon(Glyph.DOWN, "Move ${section.name} down", enabled = index < state.sections.lastIndex) {
                            onMove(section.id, index + 1)
                        }
                        HeaderIcon(Glyph.EDIT, "Rename ${section.name}", enabled = !changed) {
                            renaming = section.id
                            renameText = section.name
                            renameRefused = false
                            deleting = null
                        }
                        HeaderIcon(Glyph.DELETE, "Delete ${section.name}", enabled = state.sections.size > 1 && !changed) {
                            if (state.itemsIn(section.id).isEmpty()) onDelete(section.id, null) else deleting = section.id
                            renaming = null
                        }
                    }
                }
                if (deleting == section.id) {
                    Field(label = "Move ${plural(state.itemsIn(section.id).size, "item")} to") {
                        SectionChips(state.sections - section, selected = null) { onDelete(section.id, it) }
                    }
                }
                Rule()
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        val add = {
            addRefused = !onAdd(newName)
            if (!addRefused) newName = ""
        }
        NameField(newName, { newName = it; addRefused = false }, "Add", add, addRefused, placeholder = "New section")
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun NameField(
    value: String,
    onChange: (String) -> Unit,
    button: String,
    onDone: () -> Unit,
    refused: Boolean,
    placeholder: String = "Section name",
    autoFocus: Boolean = false
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextInput(
                value = value,
                onChange = onChange,
                placeholder = placeholder,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                autoFocus = autoFocus
            )
            ChunkyButton(onClick = onDone, text = button, size = "sm")
        }
        if (refused) Text(text = "Use a name you don't have yet.", fontSize = 12.sp, color = ToolboxTheme.dangerText)
    }
}

/** Section names to pick one from, on as many lines as they need. */
@Composable
fun SectionChips(sections: List<KitchenSection>, selected: String?, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        sections.forEach { FilterChip(active = it.id == selected, onClick = { onSelect(it.id) }, text = it.name) }
    }
}
