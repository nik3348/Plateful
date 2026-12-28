package com.eightbitstack.plateful

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** What a recipe left off the shopping list, and what the user has added back since.
 *  [before] and [after] are the app's state around those changes, for Undo. */
data class LeftOff(
    val result: AddedToList,
    val before: PlatefulState,
    val after: PlatefulState,
    val addedBack: List<AtHome> = emptyList()
) {
    val totalAdded get() = result.added + addedBack.size
    val title get() = if (totalAdded == 0) "You have ${result.atHome.size}" else "Added $totalAdded, you have ${result.atHome.size - addedBack.size}"
}

/** Goes in a [Sheet]. */
@Composable
fun LeftOffList(leftOff: LeftOff, onAdd: (AtHome) -> Unit, onDone: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            leftOff.result.atHome.forEachIndexed { index, item ->
                if (index > 0) Rule()
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = item.ingredient.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PlatefulTheme.ink)
                        Text(text = item.section.name, fontSize = 12.sp, color = PlatefulTheme.inkMute)
                    }
                    val added = item in leftOff.addedBack
                    ChunkyButton(
                        onClick = { onAdd(item) },
                        text = if (added) "Added" else "Add",
                        variant = "outline",
                        size = "sm",
                        enabled = !added
                    )
                }
            }
        }
        ChunkyButton(onClick = onDone, text = "Done", fullWidth = true, modifier = Modifier.padding(vertical = 8.dp))
    }
}
