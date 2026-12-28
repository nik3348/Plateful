package com.eightbitstack.plateful

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.LocalDate

// One instance per process: each keeps the whole state in memory, so a second writer
// would overwrite the first one's changes.
val sharedRepository by lazy { PlatefulRepository() }

fun addedToListMessage(added: Int, atHome: Int = 0) = when {
    added > 0 -> "${plural(added, "ingredient")} added"
    atHome > 0 -> "Nothing added"
    else -> "Already on your list"
}

@Composable
fun App(
    onDarkModeChanged: ((Boolean) -> Unit)? = null,
    requestedTab: String? = null,
    onRequestedTabHandled: () -> Unit = {}
) {
    val repository = sharedRepository
    var appState by remember { mutableStateOf(repository.state) }
    // Message, and the state to go back to (null: nothing to undo). Any later change clears
    // it, so undoing can never overwrite newer edits.
    var undo by remember { mutableStateOf<Pair<String, PlatefulState?>?>(null) }
    fun undoable(message: String, delete: () -> Unit) {
        val before = repository.state
        delete()
        undo = message to before
    }
    // Kept after closing, so the sheet does not go blank while it slides away
    var leftOff by remember { mutableStateOf<LeftOff?>(null) }
    var leftOffOpen by remember { mutableStateOf(false) }
    fun addToList(add: () -> AddedToList) {
        val before = repository.state
        val result = add()
        if (result.atHome.isEmpty()) {
            undo = addedToListMessage(result.added) to before.takeIf { result.added > 0 }
        } else {
            undo = null
            leftOff = LeftOff(result, before, after = repository.state)
            leftOffOpen = true
        }
    }
    fun addBack(item: AtHome) {
        val current = leftOff ?: return
        // A change made by the connector meanwhile must not be undone along with these
        val untouched = repository.state == current.after
        repository.addShoppingItem(item.ingredient.name.trim(), item.ingredient.qty.trim())
        leftOff = current.copy(
            addedBack = current.addedBack + item,
            after = if (untouched) repository.state else current.after
        )
    }
    // The sheet covers the Undo message, so it shows once the sheet is closed
    fun closeLeftOff() {
        val current = leftOff?.takeIf { leftOffOpen } ?: return
        leftOffOpen = false
        val canUndo = current.totalAdded > 0 && repository.state == current.after
        undo = addedToListMessage(current.totalAdded, current.result.atHome.size) to current.before.takeIf { canUndo }
    }
    LaunchedEffect(undo) {
        if (undo != null) {
            delay(5000)
            undo = null
        }
    }
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext

    DisposableEffect(repository) {
        val listener = object : PlatefulRepository.Listener {
            override fun onStateChanged(state: PlatefulState) {
                appState = state
                undo = null
                ReminderScheduler.sync(appContext, state)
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

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (Connector.enabled) {
                Connector.sync(appContext)
                delay(10_000)
            }
        }
    }

    var activeTab by remember { mutableStateOf("home") } // home is the recipe book
    // Where Back leads, for screens opened from another one. The tab bar starts afresh.
    var history by remember { mutableStateOf(emptyList<String>()) }
    var openRequest by remember { mutableStateOf<OpenRequest?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var calendarDay by remember { mutableStateOf(LocalDate.now()) }
    var putAwayOpen by remember { mutableStateOf(false) }
    fun switchTab(tab: String) {
        putAwayOpen = false
        history = emptyList()
        searchQuery = ""
        activeTab = tab
    }
    fun goTo(tab: String) {
        putAwayOpen = false
        history = history + activeTab
        activeTab = tab
    }
    fun back() {
        putAwayOpen = false
        activeTab = history.lastOrNull() ?: "home"
        history = history.dropLast(1)
    }
    fun openItem(tab: String, id: String?) {
        openRequest = OpenRequest(tab, id)
        goTo(tab)
    }
    fun openCalendar() {
        calendarDay = LocalDate.now()
        goTo("calendar")
    }
    BackHandler(enabled = activeTab != "home" || history.isNotEmpty()) { back() }

    val clearChecked = { undoable("Checked items cleared") { repository.clearCheckedShoppingItems() } }
    val sendWeekToList = { addToList { repository.sendPlannedMealsToShoppingList() } }
    val addToPlan = { id: String, date: String, slot: String -> undoable("Added to plan") { repository.setMealSlot(date, slot, id) } }
    val useFridgeItem = { id: String -> undoable("Removed from kitchen") { repository.consumeFridge(id) } }
    fun setLow(id: String, low: Boolean) {
        val before = repository.state
        repository.setLow(id, low)
        if (!low) return
        val added = repository.state.shoppingList.size > before.shoppingList.size
        undo = (if (added) "Added to shopping list" else "Marked as running low") to before
    }
    fun addToKitchen(name: String) {
        val section = repository.state.sectionFor(name)
        undoable("Added to ${section.name}") { repository.addFridge(name, "", "", section.id) }
    }
    val buyAgain = { id: String -> undoable("Moved to shopping list") { repository.restockFridgeItem(id) } }
    fun runAction(action: ActionId) = when (action) {
        ActionId.NEW_RECIPE -> openItem("home", null)
        ActionId.OPEN_PLAN -> goTo("mealplanner")
        ActionId.OPEN_CALENDAR -> openCalendar()
        ActionId.PLAN_TO_LIST -> sendWeekToList()
        ActionId.NEW_SHOPPING -> openItem("shopping", null)
        ActionId.CLEAR_TICKED -> clearChecked()
        ActionId.PUT_AWAY -> {
            goTo("shopping")
            putAwayOpen = true
        }
        ActionId.NEW_FRIDGE -> openItem("fridge", null)
        ActionId.NEW_REMINDER -> openItem("reminders", null)
        ActionId.QUIET_HOURS -> repository.setQuiet(!repository.state.quietHoursOn)
        ActionId.DARK_MODE -> repository.setDarkMode(!repository.state.settings.darkMode)
        ActionId.OPEN_SETTINGS -> goTo("me")
    }

    // Deep link from a tapped reminder notification. Consuming it resets the request
    // to null so the next tap (even for the same tab) re-triggers this effect.
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            switchTab(requestedTab)
            onRequestedTabHandled()
        }
    }

    // Appearance settings live in PlatefulState so they persist across launches
    val settings = appState.settings
    val accent = settings.accent
    val skin = skinFor(settings.skin)
    val backgroundPattern = if (skin.customizable) settings.backgroundPattern else "plain"
    val darkMode = settings.darkMode

    val activePalette = skin.colors(darkMode).palette ?: BrandPalettes[accent] ?: IndigoPalette

    LaunchedEffect(darkMode) {
        onDarkModeChanged?.invoke(darkMode)
    }

    CompositionLocalProvider(
        LocalSkin provides skin,
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = skin.bodyFont),
        LocalBrandPalette provides activePalette,
        LocalDarkMode provides darkMode
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PlatefulTheme.bgSubtle)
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
                    "reminders" -> RemindersScreen(
                        state = appState,
                        onBack = ::back,
                        onSetQuiet = { repository.setQuiet(it) },
                        onSetOn = { id, on -> repository.setOn(id, on) },
                        onSetMode = { id, mode -> repository.setMode(id, mode) },
                        onDelete = { undoable("Reminder deleted") { repository.deleteReminder(it) } },
                        onSaveReminder = { opened, title, time, repeat, mode -> repository.saveReminderForm(opened, title, time, repeat, mode) },
                        openRequest = openRequest,
                        onOpenHandled = { openRequest = null }
                    )
                    "shopping" -> ShoppingListScreen(
                        state = appState,
                        onSaveItem = { opened, name, qty -> repository.saveShoppingForm(opened, name, qty) },
                        onToggleItem = { repository.toggleShoppingItem(it) },
                        onDeleteItem = { undoable("Item deleted") { repository.deleteShoppingItem(it) } },
                        onClearChecked = clearChecked,
                        putAwayOpen = putAwayOpen,
                        onPutAwayOpen = { putAwayOpen = it },
                        onPutAway = { undoable("Put away") { repository.putAway(it) } },
                        openRequest = openRequest,
                        onOpenHandled = { openRequest = null }
                    )
                    "fridge" -> FridgeScreen(
                        state = appState,
                        onUsed = useFridgeItem,
                        onBuyAgain = buyAgain,
                        onSetLow = ::setLow,
                        onSetCollapsed = { id, collapsed -> repository.setCollapsed(id, collapsed) },
                        onAddSection = { repository.addSection(it) },
                        onRenameSection = { id, name -> repository.renameSection(id, name) },
                        onMoveSection = { id, index -> repository.moveSection(id, index) },
                        onDeleteSection = { id, moveTo -> undoable("Section deleted") { repository.deleteSection(id, moveTo) } },
                        onSaveItem = { opened, name, qty, date, location -> repository.saveFridgeForm(opened, name, qty, date, location) },
                        openRequest = openRequest,
                        onOpenHandled = { openRequest = null }
                    )
                    "home" -> RecipesScreen(
                        state = appState,
                        onSaveRecipe = { opened, name, ingredients, steps -> repository.saveRecipeForm(opened, name, ingredients, steps) },
                        onDeleteRecipe = { undoable("Recipe deleted") { repository.deleteRecipe(it) } },
                        onSendToShoppingList = { addToList { repository.sendRecipeToShoppingList(it) } },
                        onAddToMealPlan = addToPlan,
                        onOpenSettings = { goTo("me") },
                        onOpenCalendar = ::openCalendar,
                        openRequest = openRequest,
                        onOpenHandled = { openRequest = null },
                        widgets = {
                            HomeWidgets(
                                state = appState,
                                onNavigate = { goTo(it) },
                                onToggleReminder = { repository.toggleDone(it) }
                            )
                        }
                    )
                    "mealplanner" -> MealPlannerScreen(
                        state = appState,
                        onSetMealSlot = { date, slot, recipeId -> addToPlan(recipeId, date, slot) },
                        onClearMealSlot = { date, slot -> undoable("Meal cleared") { repository.clearMealSlot(date, slot) } },
                        onSendRecipeToShopping = { addToList { repository.sendRecipeToShoppingList(it) } },
                        onSendWeekToShopping = sendWeekToList,
                        onBack = ::back
                    )
                    "calendar" -> CalendarScreen(
                        state = appState,
                        today = LocalDate.now(),
                        selected = calendarDay,
                        onSelect = { calendarDay = it },
                        onBack = ::back,
                        onOpenRecipe = { openItem("home", it) },
                        onOpenFridge = { openItem("fridge", it) },
                        onOpenReminder = { openItem("reminders", it) }
                    )
                    "search" -> SearchScreen(
                        state = appState,
                        today = DateUtils.getTodayPlusDays(0),
                        query = searchQuery,
                        onQuery = { searchQuery = it },
                        onOpen = { feature, id ->
                            when (feature) {
                                Feature.RECIPES -> openItem("home", id)
                                Feature.PLAN -> appState.mealPlan.firstOrNull { it.id == id }?.let { openItem("home", it.recipeId) }
                                Feature.SHOPPING -> openItem("shopping", id)
                                Feature.FRIDGE -> openItem("fridge", id)
                                Feature.REMINDERS -> openItem("reminders", id)
                                Feature.SETTINGS -> {}
                            }
                        },
                        onAction = ::runAction,
                        onAddShopping = { undoable("Added to list") { repository.addShoppingItem(it, "1") } },
                        onAddFridge = ::addToKitchen,
                        onRecipeToList = { addToList { repository.sendRecipeToShoppingList(it) } },
                        onPlanRecipe = addToPlan,
                        onTickShopping = { repository.toggleShoppingItem(it) },
                        onUsed = useFridgeItem,
                        onBuyAgain = buyAgain,
                        onReminderDone = { repository.toggleDone(it) }
                    )
                    "me" -> MeScreen(
                        onBack = ::back,
                        onReset = { repository.reset() },
                        skin = skin,
                        onSkinChange = { repository.setSkin(it) },
                        accent = accent,
                        onAccentChange = { repository.setAccent(it) },
                        backgroundPattern = backgroundPattern,
                        onBackgroundPatternChange = { repository.setBackgroundPattern(it) },
                        darkMode = darkMode,
                        onDarkModeChange = { repository.setDarkMode(it) },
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
                        .clip(PlatefulTheme.corner(14.dp))
                        .background(PlatefulTheme.ink)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message,
                        color = PlatefulTheme.bg,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                    if (before != null) Text(
                        text = "Undo",
                        color = PlatefulTheme.bg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable { repository.restore(before) }
                            .padding(16.dp)
                    )
                }
            }

            Sheet(open = leftOffOpen, onClose = ::closeLeftOff, title = leftOff?.title) {
                leftOff?.let { LeftOffList(it, onAdd = ::addBack, onDone = ::closeLeftOff) }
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
                        .clip(PlatefulTheme.corner(999.dp))
                        .background(PlatefulTheme.surface) // matches light/dark background
                        .border(PlatefulTheme.stroke(1.dp), PlatefulTheme.line, PlatefulTheme.corner(999.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tabs = listOf(
                        Triple("home", "Recipes", Glyph.RECIPES),
                        Triple("search", "Search", Glyph.SEARCH),
                        Triple("shopping", "List", Glyph.LIST),
                        Triple("fridge", "Kitchen", Glyph.FRIDGE)
                    )

                    tabs.forEach { (tabId, label, icon) ->
                        val isActive = activeTab == tabId
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(PlatefulTheme.corner(999.dp))
                                .background(if (isActive) activePalette.primary else Color.Transparent)
                                .clickable { switchTab(tabId) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                GlyphIcon(icon, if (isActive) PlatefulTheme.onPrimary else PlatefulTheme.inkMute, size = 22.dp)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = PlatefulTheme.label(label),
                                    fontFamily = PlatefulTheme.mono,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = PlatefulTheme.tracking(0.8.sp),
                                    color = if (isActive) PlatefulTheme.onPrimary else PlatefulTheme.inkMute
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}