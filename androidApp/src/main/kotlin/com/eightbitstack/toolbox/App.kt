package com.eightbitstack.toolbox

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay

// One instance per process: each keeps the whole state in memory, so a second writer
// would overwrite the first one's changes.
val sharedRepository by lazy { ToolboxRepository() }

@Composable
fun App(
    onDarkModeChanged: ((Boolean) -> Unit)? = null,
    requestedTab: String? = null,
    onRequestedTabHandled: () -> Unit = {}
) {
    val repository = sharedRepository
    var appState by remember { mutableStateOf(repository.state) }
    // Message and the state before the last delete. Any later change clears it, so
    // undoing can never overwrite newer edits.
    var undo by remember { mutableStateOf<Pair<String, ToolboxState>?>(null) }
    fun undoable(message: String, delete: () -> Unit) {
        val before = repository.state
        delete()
        undo = message to before
    }
    LaunchedEffect(undo) {
        if (undo != null) {
            delay(5000)
            undo = null
        }
    }
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext

    DisposableEffect(repository) {
        val listener = object : ToolboxRepository.Listener {
            override fun onStateChanged(state: ToolboxState) {
                appState = state
                undo = null
                ReminderScheduler.sync(appContext, state)
                ExpiryScheduler.sync(appContext, state)
            }
        }
        repository.addListener(listener)
        onDispose {
            repository.removeListener(listener)
        }
    }

    // Reconcile per-day reminder state (clears yesterday's checkmarks, etc.). On resume,
    // not just launch, because the app can stay in memory overnight.
    LifecycleResumeEffect(repository) {
        repository.rolloverIfNeeded()
        onPauseOrDispose {}
    }

    var activeTab by remember { mutableStateOf("home") }

    // Deep link from a tapped reminder notification. Consuming it resets the request
    // to null so the next tap (even for the same tab) re-triggers this effect.
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            activeTab = requestedTab
            onRequestedTabHandled()
        }
    }

    // Appearance settings live in ToolboxState so they persist across launches
    val settings = appState.settings
    val accent = settings.accent
    val showFlourishes = settings.showFlourishes
    val backgroundPattern = settings.backgroundPattern
    val darkMode = settings.darkMode

    val activePalette = BrandPalettes[accent] ?: IndigoPalette

    LaunchedEffect(darkMode) {
        onDarkModeChanged?.invoke(darkMode)
    }

    CompositionLocalProvider(
        LocalBrandPalette provides activePalette,
        LocalShowFlourishes provides showFlourishes,
        LocalDarkMode provides darkMode
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ToolboxTheme.bgSubtle)
                .drawBehind {
                    if (backgroundPattern == "grid") {
                        val step = 32.dp.toPx()
                        val lineCol = if (darkMode) Color.White.copy(alpha = 0.04f) else Color(0xFF0F172A).copy(alpha = 0.031f)
                        var x = 0f
                        while (x < size.width) {
                            drawLine(lineCol, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                            x += step
                        }
                        var y = 0f
                        while (y < size.height) {
                            drawLine(lineCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                            y += step
                        }
                    } else if (backgroundPattern == "dots") {
                        val step = 24.dp.toPx()
                        val dotCol = if (darkMode) Color.White.copy(alpha = 0.082f) else Color(0xFF0F172A).copy(alpha = 0.071f)
                        var x = 0f
                        while (x < size.width) {
                            var y = 0f
                            while (y < size.height) {
                                drawCircle(dotCol, radius = 1.5.dp.toPx(), center = Offset(x, y))
                                y += step
                            }
                            x += step
                        }
                    }
                }
        ) {
            // Main content based on active screen tab
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                when (activeTab) {
                    "home" -> HomeScreen(
                        state = appState,
                        onNavigate = { activeTab = it },
                        onToggleReminder = { repository.toggleDone(it) },
                        onOpenSettings = { activeTab = "me" },
                        showFlourishes = showFlourishes
                    )
                    "reminders" -> RemindersScreen(
                        state = appState,
                        onSetQuiet = { repository.setQuiet(it) },
                        onSetOn = { id, on -> repository.setOn(id, on) },
                        onSetMode = { id, mode -> repository.setMode(id, mode) },
                        onDelete = { undoable("Reminder deleted") { repository.deleteReminder(it) } },
                        onSaveReminder = { id, title, time, repeat, mode ->
                            if (id != null) {
                                repository.updateReminder(id, title, time, repeat, mode)
                            } else {
                                repository.addReminder(title, time, repeat, mode)
                            }
                        }
                    )
                    "fridge" -> FridgeScreen(
                        state = appState,
                        onConsume = { undoable("Removed from fridge") { repository.consumeFridge(it) } },
                        onRestock = { repository.restockFridgeItem(it) },
                        onNudge = { repository.nudgeFromFridge(it) },
                        onSaveItem = { id, name, qty, expiry, location ->
                            if (id != null) {
                                repository.updateFridge(id, name, qty, expiry, location)
                            } else {
                                repository.addFridge(name, qty, expiry, location)
                            }
                        }
                    )
                    "shopping" -> ShoppingListScreen(
                        state = appState,
                        onSaveItem = { id, name, qty ->
                            if (id != null) {
                                repository.updateShoppingItem(id, name, qty)
                            } else {
                                repository.addShoppingItem(name, qty)
                            }
                        },
                        onToggleItem = { repository.toggleShoppingItem(it) },
                        onDeleteItem = { undoable("Item deleted") { repository.deleteShoppingItem(it) } },
                        onClearChecked = { undoable("Checked items cleared") { repository.clearCheckedShoppingItems() } },
                        onPurchaseItem = { id, location, expiry ->
                            repository.purchaseShoppingItem(id, location, expiry)
                        },
                        onPurchaseChecked = { location, expiry ->
                            repository.purchaseCheckedShoppingItems(location, expiry)
                        }
                    )
                    "recipes" -> RecipesScreen(
                        state = appState,
                        onBack = { activeTab = "home" },
                        onSaveRecipe = { id, name, ingredients, steps ->
                            if (id != null) {
                                repository.updateRecipe(id, name, ingredients, steps)
                            } else {
                                repository.addRecipe(name, ingredients, steps)
                            }
                        },
                        onDeleteRecipe = { undoable("Recipe deleted") { repository.deleteRecipe(it) } },
                        onSendToShoppingList = { repository.sendRecipeToShoppingList(it) },
                        onAddToMealPlan = { id, date, slot -> repository.setMealSlot(date, slot, id) }
                    )
                    "mealplanner" -> MealPlannerScreen(
                        state = appState,
                        onBack = { activeTab = "home" },
                        onSetMealSlot = { date, slot, recipeId -> repository.setMealSlot(date, slot, recipeId) },
                        onClearMealSlot = { date, slot -> repository.clearMealSlot(date, slot) },
                        onSendWeekToShopping = { repository.sendPlannedMealsToShoppingList() }
                    )
                    "me" -> MeScreen(
                        onBack = { activeTab = "home" },
                        onReset = { repository.reset() },
                        accent = accent,
                        onAccentChange = { repository.setAccent(it) },
                        showFlourishes = showFlourishes,
                        onShowFlourishesChange = { repository.setShowFlourishes(it) },
                        backgroundPattern = backgroundPattern,
                        onBackgroundPatternChange = { repository.setBackgroundPattern(it) },
                        darkMode = darkMode,
                        onDarkModeChange = { repository.setDarkMode(it) },
                        expiryNotifications = settings.expiryNotificationsOn,
                        onExpiryNotificationsChange = { repository.setExpiryNotifications(it) },
                        swipe = settings.swipe,
                        onSwipeChange = { repository.setSwipeSettings(it) }
                    )
                }
            }

            undo?.let { (message, before) ->
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 170.dp) // clears the add button
                        .clip(RoundedCornerShape(14.dp))
                        .background(ToolboxTheme.ink)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message,
                        color = ToolboxTheme.bg,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(start = 16.dp)
                    )
                    Text(
                        text = "Undo",
                        color = ToolboxTheme.bg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable { repository.restore(before) }
                            .padding(16.dp)
                    )
                }
            }

            // Tab bar container at the bottom
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .background(ToolboxTheme.surface) // matches light/dark background
                        .border(1.dp, ToolboxTheme.line, RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tabs = listOf(
                        Triple("home", "Home", "🏠"),
                        Triple("reminders", "Quiet", "🔕"),
                        Triple("fridge", "Fridge", "❄"),
                        Triple("shopping", "List", "🛒")
                    )

                    tabs.forEach { (tabId, label, emoji) ->
                        val isActive = activeTab == tabId
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isActive) activePalette.primary else Color.Transparent)
                                .clickable { activeTab = tabId }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = emoji,
                                    fontSize = 18.sp,
                                    color = if (isActive) Color.White else ToolboxTheme.inkMute
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = label.uppercase(),
                                    fontFamily = ToolboxTheme.mono,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = if (isActive) Color.White else ToolboxTheme.inkMute
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}