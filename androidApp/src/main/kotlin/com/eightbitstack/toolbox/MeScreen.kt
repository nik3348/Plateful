package com.eightbitstack.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun MeScreen(
    onBack: () -> Unit,
    onReset: () -> Unit,
    skin: Skin,
    onSkinChange: (String) -> Unit,
    accent: String,
    onAccentChange: (String) -> Unit,
    showFlourishes: Boolean,
    onShowFlourishesChange: (Boolean) -> Unit,
    backgroundPattern: String,
    onBackgroundPatternChange: (String) -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    swipe: SwipeSettings = SwipeSettings(),
    onSwipeChange: (SwipeSettings) -> Unit = {}
) {
    var showResetFeedback by remember { mutableStateOf(false) }
    var resetClickCount by remember { mutableStateOf(0) }
    var confirmReset by remember { mutableStateOf(false) }

    if (confirmReset) {
        ConfirmDialog(
            title = "Reset app data?",
            text = "This deletes your recipes, meal plan, shopping list, reminders and saved fridge items, " +
                "and puts the sample data back. You can't undo it. Your settings stay.",
            confirm = "Delete and reset",
            dismiss = "Cancel",
            onConfirm = {
                confirmReset = false
                onReset()
                resetClickCount++
            },
            onDismiss = { confirmReset = false }
        )
    }

    LaunchedEffect(resetClickCount) {
        if (resetClickCount > 0) {
            showResetFeedback = true
            delay(600.milliseconds)
            showResetFeedback = false
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 8.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(ToolboxTheme.corner(999.dp))
                        .clickable { onBack() }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                ) {
                    Text("‹", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ToolboxTheme.inkMute)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Back",
                        fontFamily = ToolboxTheme.mono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = ToolboxTheme.tracking(0.8.sp),
                        color = ToolboxTheme.inkMute
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Kicker(text = "Settings · Profile", color = ToolboxTheme.activePalette.primary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Me",
                    fontFamily = ToolboxTheme.serif,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Medium,
                    color = ToolboxTheme.ink,
                    lineHeight = 34.sp
                )
            }
        }

        // Profile details
        item {
            Card {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(ToolboxTheme.activePalette.primary, ToolboxTheme.corner(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        ToolboxMark(size = 22.dp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "You",
                            fontFamily = ToolboxTheme.sans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = ToolboxTheme.ink
                        )
                        Text(
                            text = "Local-only · No account yet",
                            fontSize = 12.sp,
                            color = ToolboxTheme.inkMute,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }

        // Brand tweaks
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Kicker(text = "Look", color = ToolboxTheme.inkMute)
                Spacer(modifier = Modifier.height(8.dp))
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column {
                            Text("Skin", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ToolboxTheme.ink)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.selectableGroup()) {
                                Skins.forEach { (id, option) ->
                                    SkinPreview(
                                        skin = option,
                                        palette = option.colors(darkMode).palette ?: BrandPalettes[accent] ?: IndigoPalette,
                                        dark = darkMode,
                                        selected = option === skin,
                                        onSelect = { onSkinChange(id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Dark mode toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Dark mode", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ToolboxTheme.ink)
                            Toggle(value = darkMode, onChange = onDarkModeChange, size = "sm")
                        }

                        if (skin.customizable) {
                            // Accent selector
                            Column {
                                Text("Accent Palette", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ToolboxTheme.ink)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BrandPalettes.keys.forEach { key ->
                                        val active = accent == key
                                        FilterChip(
                                            active = active,
                                            onClick = { onAccentChange(key) },
                                            text = key
                                        )
                                    }
                                }
                            }

                            // 8-bit flourishes toggle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("8-bit flourishes", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ToolboxTheme.ink)
                                Toggle(value = showFlourishes, onChange = onShowFlourishesChange, size = "sm")
                            }
                        }
                    }
                }
            }
        }

        // Backdrop Tweaks
        if (skin.customizable) item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Kicker(text = "Backdrop", color = ToolboxTheme.inkMute)
                Spacer(modifier = Modifier.height(8.dp))
                Card {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Pattern Style", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ToolboxTheme.ink)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("grid" to "Grid", "plain" to "Plain", "dots" to "Dots").forEach { (key, label) ->
                                val active = backgroundPattern == key
                                FilterChip(
                                    active = active,
                                    onClick = { onBackgroundPatternChange(key) },
                                    text = label
                                )
                            }
                        }
                    }
                }
            }
        }

        // Swipe actions settings
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Kicker(text = "Swipe actions", color = ToolboxTheme.inkMute)
                Spacer(modifier = Modifier.height(8.dp))
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SwipeScreenConfig(
                            title = "Shopping list",
                            leftValue = swipe.shoppingLeft,
                            rightValue = swipe.shoppingRight,
                            options = listOf("delete" to "Delete", "check" to "Check", "edit" to "Edit", "none" to "None"),
                            onLeftChange = { onSwipeChange(swipe.copy(shoppingLeft = it)) },
                            onRightChange = { onSwipeChange(swipe.copy(shoppingRight = it)) }
                        )
                        HorizontalRule()
                        SwipeScreenConfig(
                            title = "Reminders",
                            leftValue = swipe.remindersLeft,
                            rightValue = swipe.remindersRight,
                            options = listOf("delete" to "Delete", "toggle" to "On/off", "edit" to "Edit", "none" to "None"),
                            onLeftChange = { onSwipeChange(swipe.copy(remindersLeft = it)) },
                            onRightChange = { onSwipeChange(swipe.copy(remindersRight = it)) }
                        )
                    }
                }
            }
        }

        // Reset button (bottom padding)
        item { Spacer(modifier = Modifier.height(6.dp)) }
        item {
            ChunkyButton(
                onClick = { confirmReset = true },
                text = "Reset app data",
                variant = "outline",
                fullWidth = true,
                size = "sm",
                pressed = showResetFeedback
            )
        }
    }
}

@Composable
private fun HorizontalRule() {
    HorizontalDivider(color = ToolboxTheme.line, thickness = 1.dp)
}

@Composable
private fun SwipeScreenConfig(
    title: String,
    leftValue: String,
    rightValue: String,
    options: List<Pair<String, String>>,
    onLeftChange: (String) -> Unit,
    onRightChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = ToolboxTheme.ink
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "←  Left",
                fontFamily = ToolboxTheme.mono,
                fontSize = 11.sp,
                color = ToolboxTheme.inkMute,
                modifier = Modifier.width(56.dp)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(options) { (key, label) ->
                    FilterChip(
                        active = leftValue == key,
                        onClick = { onLeftChange(key) },
                        text = label
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "→  Right",
                fontFamily = ToolboxTheme.mono,
                fontSize = 11.sp,
                color = ToolboxTheme.inkMute,
                modifier = Modifier.width(56.dp)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(options) { (key, label) ->
                    FilterChip(
                        active = rightValue == key,
                        onClick = { onRightChange(key) },
                        text = label
                    )
                }
            }
        }
    }
}

/** A tiny page drawn in the skin itself, so you can see it before choosing. */
@Composable
private fun SkinPreview(
    skin: Skin,
    palette: BrandPalette,
    dark: Boolean,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = skin.colors(dark)
    Column(
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(if (selected) 2.dp else 1.dp, if (selected) ToolboxTheme.ink else ToolboxTheme.outline)
                .background(colors.bgSubtle)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Pasta", fontFamily = skin.titleFont, fontSize = 16.sp, color = colors.ink)
            HorizontalDivider(color = colors.line, thickness = 1.dp)
            Text(skin.label("200 g"), fontFamily = skin.labelFont, fontSize = 12.sp, color = colors.inkMute)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .background(palette.primary, RoundedCornerShape(skin.radius(12.dp)))
            )
        }
        Text(
            text = skin.label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = ToolboxTheme.ink,
            modifier = Modifier.padding(vertical = 8.dp)
        )
    }
}
