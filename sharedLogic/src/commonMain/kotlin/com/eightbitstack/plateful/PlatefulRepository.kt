package com.eightbitstack.plateful

class PlatefulRepository(private val storage: StorageProvider = KeyValueStorage()) {
    
    interface Listener {
        fun onStateChanged(state: PlatefulState)
    }

    private val listeners = mutableListOf<Listener>()
    
    private val storageKey = "toolbox-state-v1"
    
    var state: PlatefulState = loadState()
        private set(value) {
            // Stamp every mutation so a future cloud sync has a conflict key.
            field = value.copy(updatedAt = DateUtils.epochMillis())
            saveState(field)
            notifyListeners()
        }

    fun addListener(listener: Listener) {
        listeners.add(listener)
        listener.onStateChanged(state)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    private fun notifyListeners() {
        val currentState = state
        for (l in listeners) {
            l.onStateChanged(currentState)
        }
    }

    // --- Action methods (Reducer equivalent) ---

    fun toggleDone(id: String) {
        val currentDone = state.doneIds
        val newDone = if (currentDone.contains(id)) {
            currentDone.filter { it != id }
        } else {
            currentDone + id
        }
        state = state.copy(doneIds = newDone)
    }

    /** Puts back a state taken just before a delete, for Undo. */
    fun restore(previous: PlatefulState) {
        state = previous
    }

    fun setOn(id: String, on: Boolean) {
        val newReminders = state.reminders.map {
            if (it.id == id) it.copy(on = on) else it
        }
        state = state.copy(reminders = newReminders)
    }

    fun setMode(id: String, mode: String) {
        val newReminders = state.reminders.map {
            if (it.id == id) it.copy(mode = mode) else it
        }
        state = state.copy(reminders = newReminders)
    }

    fun setQuiet(on: Boolean) {
        state = state.copy(quietHoursOn = on)
    }

    fun deleteReminder(id: String) {
        val newReminders = state.reminders.filter { it.id != id }
        val newDone = state.doneIds.filter { it != id }
        state = state.copy(reminders = newReminders, doneIds = newDone)
    }

    fun updateReminder(id: String, title: String, time: String, repeat: String, mode: String) {
        val newReminders = state.reminders.map {
            if (it.id != id) return@map it
            val edited = it.copy(title = title, time = time, repeat = repeat, mode = mode)
            // Keep the day it repeats on unless the repeat itself changed
            if (it.repeat == repeat) return@map edited
            val anchor = anchorDayFor(repeat)
            edited.copy(anchorDay = anchor, dueToday = repeat.isEmpty() || isDueToday(repeat, anchor))
        }
        state = state.copy(reminders = newReminders)
    }

    fun addReminder(title: String, time: String, repeat: String, mode: String) {
        val id = "r_" + getUniqueId()
        val anchor = anchorDayFor(repeat)
        val reminder = Reminder(id, title, time, repeat, mode, dueToday = true, on = true, anchorDay = anchor)
        state = state.copy(reminders = state.reminders + reminder)
    }

    /** Moves a weekly (1=Mon..7=Sun) or monthly (1-31) reminder to another day. */
    fun setRepeatDay(id: String, day: Int) {
        val newReminders = state.reminders.map {
            if (it.id == id) it.copy(anchorDay = day, dueToday = isDueToday(it.repeat, day)) else it
        }
        state = state.copy(reminders = newReminders)
    }

    private fun anchorDayFor(repeat: String): Int = when (repeat) {
        "weekly" -> DateUtils.todayDayOfWeek()
        "monthly" -> DateUtils.todayDayOfMonth()
        else -> -1
    }

    private fun isDueToday(repeat: String, anchorDay: Int): Boolean = isRepeatDueOn(
        repeat,
        anchorDay,
        dayOfWeek = DateUtils.todayDayOfWeek(),
        dayOfMonth = DateUtils.todayDayOfMonth(),
        daysInMonth = daysInMonth(DateUtils.getTodayPlusDays(0))
    )

    fun consumeFridge(id: String) {
        val newFridge = state.fridge.filter { it.id != id }
        state = state.copy(fridge = newFridge)
    }

    fun updateFridge(id: String, name: String, qty: String, expiry: String, location: String) {
        if (state.fridge.none { it.id == id }) return
        val section = state.sectionOrFirst(location).id
        val newFridge = state.fridge.map {
            if (it.id == id) it.copy(name = name, qty = qty, expiry = expiry, location = section) else it
        }
        state = state.copy(fridge = newFridge, places = state.places + (nameKey(name) to section))
    }

    fun addFridge(name: String, qty: String, expiry: String, location: String) {
        state = state.stock(name, qty, expiry, location)
    }

    /** Marks an item as running low, which also puts it on the shopping list unless it is there already. */
    fun setLow(id: String, low: Boolean) {
        val item = state.fridge.firstOrNull { it.id == id } ?: return
        val key = nameKey(item.name)
        val toBuy = if (low && state.shoppingList.none { nameKey(it.name) == key }) {
            listOf(ShoppingListItem("s_" + getUniqueId(), item.name, item.qty.ifBlank { "1" }, checked = false))
        } else {
            emptyList()
        }
        state = state.copy(
            fridge = state.fridge.map { if (it.id == id) it.copy(low = low) else it },
            shoppingList = state.shoppingList + toBuy
        )
    }

    /** Moves ticked shopping items into the kitchen. [sections] maps shopping item ids to section
     *  ids; anything no longer ticked is skipped. The quantity is left out, because on the list it
     *  says what a recipe needs rather than what was bought. */
    fun putAway(sections: Map<String, String>) {
        val bought = state.shoppingList.filter { it.checked && it.id in sections }
        if (bought.isEmpty()) return
        state = bought.fold(state) { next, item -> next.stockBought(item.name, "", "", sections.getValue(item.id)) }
            .copy(shoppingList = state.shoppingList - bought.toSet())
    }

    /** Refreshes an item that was running low, or adds a new one. */
    private fun PlatefulState.stockBought(name: String, qty: String, expiry: String, location: String): PlatefulState {
        val key = nameKey(name)
        val low = fridge.firstOrNull { it.low && nameKey(it.name) == key } ?: return stock(name, qty, expiry, location)
        val section = sectionOrFirst(location).id
        val fresh = low.copy(qty = qty, expiry = expiry, location = section, low = false)
        return copy(fridge = fridge.map { if (it.id == low.id) fresh else it }, places = places + (key to section))
    }

    private fun PlatefulState.stock(name: String, qty: String, expiry: String, location: String): PlatefulState {
        val section = sectionOrFirst(location).id
        val item = FridgeItem("f_" + getUniqueId(), name, qty, expiry, section)
        return copy(fridge = fridge + item, places = places + (nameKey(name) to section))
    }

    // --- Kitchen sections. These return false, and change nothing, when a rule is broken. ---

    fun addSection(name: String): Boolean {
        if (!isFreeSectionName(name, null)) return false
        state = state.copy(sections = state.sections + KitchenSection("sec_" + getUniqueId(), name.trim()))
        return true
    }

    fun renameSection(id: String, name: String): Boolean {
        if (state.sections.none { it.id == id } || !isFreeSectionName(name, id)) return false
        state = state.copy(sections = state.sections.map { if (it.id == id) it.copy(name = name.trim()) else it })
        return true
    }

    private fun isFreeSectionName(name: String, ownId: String?): Boolean =
        name.isNotBlank() && state.sections.none { it.id != ownId && it.name.equals(name.trim(), ignoreCase = true) }

    fun setCollapsed(id: String, collapsed: Boolean) {
        state = state.copy(sections = state.sections.map { if (it.id == id) it.copy(collapsed = collapsed) else it })
    }

    fun moveSection(id: String, index: Int) {
        val section = state.sections.firstOrNull { it.id == id } ?: return
        val others = state.sections - section
        val at = index.coerceIn(0, others.size)
        state = state.copy(sections = others.take(at) + section + others.drop(at))
    }

    /** Items go to [moveTo], which is only optional when there are none. */
    fun deleteSection(id: String, moveTo: String?): Boolean {
        val others = state.sections.filter { it.id != id }
        if (others.isEmpty() || others.size == state.sections.size) return false
        if (moveTo != null && others.none { it.id == moveTo }) return false
        val moving = state.itemsIn(id).map { it.id }.toSet()
        if (moveTo == null && moving.isNotEmpty()) return false
        state = state.copy(
            sections = others,
            fridge = state.fridge.map { if (moveTo != null && it.id in moving) it.copy(location = moveTo) else it },
            places = if (moveTo == null) {
                state.places.filterValues { it != id }
            } else {
                state.places.mapValues { if (it.value == id) moveTo else it.value }
            }
        )
        return true
    }

    fun nudgeFromFridge(itemName: String) {
        addReminder(
            title = "Use the ${itemName.lowercase()}",
            time = "18:00",
            repeat = "",
            mode = "banner"
        )
    }

    fun toggleShoppingItem(id: String) {
        val newList = state.shoppingList.map {
            if (it.id == id) it.copy(checked = !it.checked) else it
        }
        state = state.copy(shoppingList = newList)
    }

    fun deleteShoppingItem(id: String) {
        val newList = state.shoppingList.filter { it.id != id }
        state = state.copy(shoppingList = newList)
    }

    fun updateShoppingItem(id: String, name: String, qty: String) {
        val newList = state.shoppingList.map {
            if (it.id == id) it.copy(name = name, qty = qty.ifBlank { "1" }) else it
        }
        state = state.copy(shoppingList = newList)
    }

    /** Adds an item, or tops up the quantity if it is already on the list unchecked. */
    fun addShoppingItem(name: String, qty: String) {
        val key = name.trim().lowercase()
        val existing = state.shoppingList.firstOrNull { !it.checked && it.name.trim().lowercase() == key }
        if (existing != null) {
            updateShoppingItem(existing.id, existing.name, combineQuantities(existing.qty, qty))
            return
        }
        val id = "s_" + getUniqueId()
        val item = ShoppingListItem(id, name, qty.ifBlank { "1" }, checked = false)
        state = state.copy(shoppingList = state.shoppingList + item)
    }

    /** Sums whole numbers; quantities are free text, so anything else is joined. */
    private fun combineQuantities(a: String, b: String): String {
        val x = a.trim().toIntOrNull()
        val y = b.trim().toIntOrNull()
        return when {
            x != null && y != null -> (x + y).toString()
            b.isBlank() -> a
            a.isBlank() -> b.trim()
            else -> "${a.trim()} + ${b.trim()}"
        }
    }

    fun clearCheckedShoppingItems() {
        val newList = state.shoppingList.filter { !it.checked }
        state = state.copy(shoppingList = newList)
    }

    fun restockFridgeItem(id: String) {
        val item = state.fridge.firstOrNull { it.id == id } ?: return
        val alreadyListed = state.shoppingList.any { !it.checked && it.name.equals(item.name, ignoreCase = true) }
        val newList = if (alreadyListed) {
            state.shoppingList
        } else {
            state.shoppingList + ShoppingListItem("s_" + getUniqueId(), item.name, item.qty.ifBlank { "1" }, checked = false)
        }
        state = state.copy(fridge = state.fridge.filter { it.id != id }, shoppingList = newList)
    }

    fun purchaseShoppingItem(itemId: String, location: String, expiry: String) {
        val item = state.shoppingList.firstOrNull { it.id == itemId } ?: return
        state = state.stockBought(item.name, item.qty, expiry, location)
            .copy(shoppingList = state.shoppingList.filter { it.id != itemId })
    }

    fun purchaseCheckedShoppingItems(location: String, expiry: String) {
        val checked = state.shoppingList.filter { it.checked }
        if (checked.isEmpty()) return
        state = checked.fold(state) { next, item -> next.stockBought(item.name, item.qty, expiry, location) }
            .copy(shoppingList = state.shoppingList.filter { !it.checked })
    }

    fun addRecipe(name: String, ingredients: List<RecipeIngredient>, steps: List<String>) {
        val id = "rc_" + getUniqueId()
        val recipe = Recipe(id, name, ingredients, steps)
        state = state.copy(recipes = state.recipes + recipe)
    }

    fun updateRecipe(id: String, name: String, ingredients: List<RecipeIngredient>, steps: List<String>) {
        val newRecipes = state.recipes.map {
            if (it.id == id) it.copy(name = name, ingredients = ingredients, steps = steps) else it
        }
        state = state.copy(recipes = newRecipes)
    }

    fun deleteRecipe(id: String) {
        state = state.copy(
            recipes = state.recipes.filter { it.id != id },
            mealPlan = state.mealPlan.filter { it.recipeId != id }
        )
    }

    /** Leaves off what is at home, unless [all]. */
    fun sendRecipeToShoppingList(id: String, all: Boolean = false): AddedToList {
        val recipe = state.recipes.firstOrNull { it.id == id } ?: return AddedToList(0, emptyList())
        return addMissingToShoppingList(recipe.ingredients, all)
    }

    /** Adds each ingredient once, skipping what is already on the list unchecked, and what is at home unless [all]. */
    private fun addMissingToShoppingList(ingredients: List<RecipeIngredient>, all: Boolean): AddedToList {
        val today = DateUtils.getTodayPlusDays(0)
        val listed = state.shoppingList.filter { !it.checked }.map { it.name.trim().lowercase() }.toSet()
        val (atHome, missing) = ingredients
            .distinctBy { it.name.trim().lowercase() }
            .filter { it.name.isNotBlank() && it.name.trim().lowercase() !in listed }
            .map { it to if (all) null else state.itemAtHome(it.name, today) }
            .partition { (_, item) -> item != null }
        if (missing.isNotEmpty()) {
            val newItems = missing.map { (ingredient, _) ->
                ShoppingListItem("s_" + getUniqueId(), ingredient.name.trim(), ingredient.qty.trim().ifEmpty { "1" }, checked = false)
            }
            state = state.copy(shoppingList = state.shoppingList + newItems)
        }
        return AddedToList(missing.size, atHome.map { (ingredient, item) -> AtHome(ingredient, state.sectionOf(item!!)) })
    }

    /** For the iPhone app: whether a recipe would leave this ingredient off the list. */
    fun isAtHome(name: String): Boolean = state.itemAtHome(name, DateUtils.getTodayPlusDays(0)) != null

    // --- Meal planner ---

    /** Assigns a recipe to a day's slot, replacing whatever was there (one per slot). */
    fun setMealSlot(date: String, slot: String, recipeId: String) {
        val others = state.mealPlan.filter { !(it.date == date && it.slot == slot) }
        val entry = MealPlanEntry("mp_" + getUniqueId(), date, slot, recipeId)
        state = state.copy(mealPlan = others + entry)
    }

    fun clearMealSlot(date: String, slot: String) {
        state = state.copy(mealPlan = state.mealPlan.filter { !(it.date == date && it.slot == slot) })
    }

    /** Adds the ingredients of every recipe planned in the next [days] days to the
     *  shopping list, skipping anything already on it, and what is at home unless [all]. */
    fun sendPlannedMealsToShoppingList(days: Int = 7, all: Boolean = false): AddedToList {
        val window = (0 until days).map { DateUtils.getTodayPlusDays(it) }.toSet()
        val recipeIds = state.mealPlan.filter { it.date in window }.map { it.recipeId }.toSet()
        return addMissingToShoppingList(state.recipes.filter { it.id in recipeIds }.flatMap { it.ingredients }, all)
    }

    fun setAccent(accent: String) {
        state = state.copy(settings = state.settings.copy(accent = accent))
    }

    fun setDarkMode(on: Boolean) {
        state = state.copy(settings = state.settings.copy(darkMode = on))
    }

    fun setShowFlourishes(on: Boolean) {
        state = state.copy(settings = state.settings.copy(showFlourishes = on))
    }

    fun setBackgroundPattern(pattern: String) {
        state = state.copy(settings = state.settings.copy(backgroundPattern = pattern))
    }

    fun setSkin(skin: String) {
        state = state.copy(settings = state.settings.copy(skin = skin))
    }

    fun setExpiryNotifications(on: Boolean) {
        state = state.copy(settings = state.settings.copy(expiryNotificationsOn = on))
    }

    fun setSwipeSettings(swipe: SwipeSettings) {
        state = state.copy(settings = state.settings.copy(swipe = swipe))
    }

    fun reset() {
        // Resets demo data but keeps the user's appearance settings
        state = getSeedState().copy(settings = state.settings)
    }

    /** Reconciles per-day reminder state with the calendar. Call on app open.
     *  Once the date changes: clears the "done" checkmarks of repeating reminders
     *  (they recur) while leaving one-shot completions intact, and recomputes the
     *  repeats' due-today flag (daily, weekdays Mon–Fri, weekly/monthly by anchor day).
     *  No-op if it already ran today. */
    fun rolloverIfNeeded() {
        val today = DateUtils.getTodayPlusDays(0)
        if (state.lastRolloverDate == today) return

        val newReminders = state.reminders.map { r ->
            if (r.repeat.isEmpty()) return@map r // one-shots left as-is
            // Reminders saved before anchors existed never stored their day; start from today
            val anchor = if (r.anchorDay > 0) r.anchorDay else anchorDayFor(r.repeat)
            r.copy(anchorDay = anchor, dueToday = isDueToday(r.repeat, anchor))
        }
        val repeatingIds = state.reminders.filter { it.repeat.isNotEmpty() }.map { it.id }.toSet()
        val newDone = state.doneIds.filter { !repeatingIds.contains(it) }

        state = state.copy(reminders = newReminders, doneIds = newDone, lastRolloverDate = today)
    }

    // --- Persistence helper ---


    private fun loadState(): PlatefulState {
        val raw = storage.getString(storageKey) ?: return getSeedState()
        return try {
            deserializeState(raw)
        } catch (e: Exception) {
            getSeedState()
        }
    }

    private fun saveState(s: PlatefulState) {
        try {
            storage.saveString(storageKey, serializeState(s))
        } catch (e: Exception) {
            // Ignore
        }
    }

    /** Items that never had their place recorded, as before sections existed, are remembered where they are now. */
    private fun PlatefulState.withPlaces() = copy(places = fridge.associate { nameKey(it.name) to it.location } + places)

    // --- Helper math & seed generator ---

    private fun getUniqueId(): String {
        val allowedChars = ('A'..'Z') + ('a'..'z') + ('0'..'9')
        val suffix = (1..4).map { allowedChars.random() }.joinToString("")
        return DateUtils.epochMillis().toString(36) + suffix
    }

    // A small, realistic starter set shown on first launch and after a reset.
    // Intentionally minimal and example-like so new users can clear it quickly.
    private fun getSeedState(): PlatefulState {
        return PlatefulState(
            quietHoursOn = true,
            reminders = listOf(
                Reminder("r1", "Drink some water", "10:00", "daily", "banner", dueToday = true, on = true),
                Reminder("r2", "Tidy up for five minutes", "19:00", "daily", "badge", dueToday = true, on = true)
            ),
            doneIds = emptyList(),
            fridge = listOf(
                FridgeItem("f1", "Milk", "1 carton", DateUtils.getTodayPlusDays(2), "fridge"),
                FridgeItem("f2", "Leftovers", "1 box", DateUtils.getTodayPlusDays(5), "fridge")
            ),
            shoppingList = listOf(
                ShoppingListItem("s1", "Bananas", "1 bunch", false),
                ShoppingListItem("s2", "Bread", "1 loaf", false)
            ),
            recipes = listOf(
                Recipe(
                    id = "rc1",
                    name = "Creamy tomato pasta",
                    ingredients = listOf(
                        RecipeIngredient("Pasta", "200 g"),
                        RecipeIngredient("Tomatoes", "2"),
                        RecipeIngredient("Milk", "splash"),
                        RecipeIngredient("Garlic", "2 cloves")
                    ),
                    steps = listOf(
                        "Boil the pasta until just tender.",
                        "Soften the garlic, add chopped tomatoes and a splash of milk.",
                        "Toss the pasta through the sauce and serve."
                    )
                ),
                Recipe(
                    id = "rc2",
                    name = "Leftovers night",
                    ingredients = listOf(
                        RecipeIngredient("Leftovers", "1 box")
                    ),
                    steps = listOf(
                        "Reheat the leftovers and enjoy a no-cook evening."
                    )
                )
            ),
            mealPlan = listOf(
                MealPlanEntry("mp1", DateUtils.getTodayPlusDays(0), "dinner", "rc1")
            )
        ).withPlaces()
    }

    // --- Custom Text-based Serialization ---

    private fun escape(s: String): String = s.replace("\\", "\\\\").replace("|", "\\p").replace("\n", "\\n")
    // One pass, so the second half of an escaped backslash never starts another escape
    private fun unescape(s: String): String = Regex("""\\([\\np])""").replace(s) {
        when (it.groupValues[1]) {
            "n" -> "\n"
            "p" -> "|"
            else -> "\\"
        }
    }

    private fun serializeState(s: PlatefulState): String {
        val sb = StringBuilder()
        sb.append("QUIETHOURS=").append(s.quietHoursOn).append("\n")
        sb.append("DONEIDS=").append(s.doneIds.joinToString(",")).append("\n")
        sb.append("ACCENT=").append(escape(s.settings.accent)).append("\n")
        sb.append("DARKMODE=").append(s.settings.darkMode).append("\n")
        sb.append("FLOURISHES=").append(s.settings.showFlourishes).append("\n")
        sb.append("PATTERN=").append(escape(s.settings.backgroundPattern)).append("\n")
        sb.append("SKIN=").append(escape(s.settings.skin)).append("\n")
        sb.append("EXPIRYNOTIFS=").append(s.settings.expiryNotificationsOn).append("\n")
        sb.append("SWIPE_SL=").append(escape(s.settings.swipe.shoppingLeft)).append("\n")
        sb.append("SWIPE_SR=").append(escape(s.settings.swipe.shoppingRight)).append("\n")
        sb.append("SWIPE_FL=").append(escape(s.settings.swipe.fridgeLeft)).append("\n")
        sb.append("SWIPE_FR=").append(escape(s.settings.swipe.fridgeRight)).append("\n")
        sb.append("SWIPE_RL=").append(escape(s.settings.swipe.remindersLeft)).append("\n")
        sb.append("SWIPE_RR=").append(escape(s.settings.swipe.remindersRight)).append("\n")
        sb.append("UPDATEDAT=").append(s.updatedAt).append("\n")
        sb.append("ROLLOVER=").append(escape(s.lastRolloverDate)).append("\n")
        sb.append("[REMINDERS]\n")
        for (r in s.reminders) {
            sb.append(escape(r.id)).append("|")
              .append(escape(r.title)).append("|")
              .append(escape(r.time)).append("|")
              .append(escape(r.repeat)).append("|")
              .append(escape(r.mode)).append("|")
              .append(r.dueToday).append("|")
              .append(r.on).append("|")
              .append(r.anchorDay).append("\n")
        }
        sb.append("[FRIDGE]\n")
        for (f in s.fridge) {
            sb.append(escape(f.id)).append("|")
              .append(escape(f.name)).append("|")
              .append(escape(f.qty)).append("|")
              .append(escape(f.expiry)).append("|")
              .append(escape(f.location)).append("|")
              .append(f.low).append("\n")
        }
        sb.append("[SECTIONS]\n")
        for (section in s.sections) {
            sb.append(escape(section.id)).append("|").append(escape(section.name)).append("|").append(section.collapsed).append("\n")
        }
        sb.append("[PLACES]\n")
        for ((key, sectionId) in s.places) {
            sb.append(escape(sectionId)).append("|").append(escape(key)).append("\n")
        }
        sb.append("[SHOPPING]\n")
        for (sh in s.shoppingList) {
            sb.append(escape(sh.id)).append("|")
              .append(escape(sh.name)).append("|")
              .append(escape(sh.qty)).append("|")
              .append(sh.checked).append("\n")
        }
        sb.append("[RECIPES]\n")
        // Each recipe is a multi-line record: an R header line followed by
        // its I (ingredient) and S (step) lines, until the next R line
        for (rc in s.recipes) {
            sb.append("R|").append(escape(rc.id)).append("|").append(escape(rc.name)).append("\n")
            for (ing in rc.ingredients) {
                sb.append("I|").append(escape(ing.name)).append("|").append(escape(ing.qty)).append("\n")
            }
            for (step in rc.steps) {
                sb.append("S|").append(escape(step)).append("\n")
            }
        }
        sb.append("[MEALPLAN]\n")
        for (mp in s.mealPlan) {
            sb.append(escape(mp.id)).append("|")
              .append(escape(mp.date)).append("|")
              .append(escape(mp.slot)).append("|")
              .append(escape(mp.recipeId)).append("\n")
        }
        return sb.toString()
    }

    private fun deserializeState(raw: String): PlatefulState {
        var quietHoursOn = true
        var doneIds = listOf<String>()
        var settings = AppSettings()
        var swipe = SwipeSettings()
        var updatedAt = 0L
        var lastRolloverDate = ""
        val reminders = mutableListOf<Reminder>()
        val fridge = mutableListOf<FridgeItem>()
        val sections = mutableListOf<KitchenSection>()
        val places = mutableMapOf<String, String>()
        val shoppingList = mutableListOf<ShoppingListItem>()
        val recipes = mutableListOf<Recipe>()
        val mealPlan = mutableListOf<MealPlanEntry>()

        var section = ""
        val lines = raw.split("\n")
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                section = trimmed
                continue
            }
            if (section.isEmpty()) {
                if (trimmed.startsWith("QUIETHOURS=")) {
                    quietHoursOn = trimmed.substringAfter("QUIETHOURS=").toBoolean()
                } else if (trimmed.startsWith("DONEIDS=")) {
                    val rawIds = trimmed.substringAfter("DONEIDS=")
                    doneIds = if (rawIds.isEmpty()) emptyList() else rawIds.split(",")
                } else if (trimmed.startsWith("ACCENT=")) {
                    settings = settings.copy(accent = unescape(trimmed.substringAfter("ACCENT=")))
                } else if (trimmed.startsWith("DARKMODE=")) {
                    settings = settings.copy(darkMode = trimmed.substringAfter("DARKMODE=").toBoolean())
                } else if (trimmed.startsWith("FLOURISHES=")) {
                    settings = settings.copy(showFlourishes = trimmed.substringAfter("FLOURISHES=").toBoolean())
                } else if (trimmed.startsWith("PATTERN=")) {
                    settings = settings.copy(backgroundPattern = unescape(trimmed.substringAfter("PATTERN=")))
                } else if (trimmed.startsWith("SKIN=")) {
                    settings = settings.copy(skin = unescape(trimmed.substringAfter("SKIN=")))
                } else if (trimmed.startsWith("EXPIRYNOTIFS=")) {
                    settings = settings.copy(expiryNotificationsOn = trimmed.substringAfter("EXPIRYNOTIFS=").toBoolean())
                } else if (trimmed.startsWith("SWIPE_SL=")) {
                    swipe = swipe.copy(shoppingLeft = unescape(trimmed.substringAfter("SWIPE_SL=")))
                } else if (trimmed.startsWith("SWIPE_SR=")) {
                    swipe = swipe.copy(shoppingRight = unescape(trimmed.substringAfter("SWIPE_SR=")))
                } else if (trimmed.startsWith("SWIPE_FL=")) {
                    swipe = swipe.copy(fridgeLeft = unescape(trimmed.substringAfter("SWIPE_FL=")))
                } else if (trimmed.startsWith("SWIPE_FR=")) {
                    swipe = swipe.copy(fridgeRight = unescape(trimmed.substringAfter("SWIPE_FR=")))
                } else if (trimmed.startsWith("SWIPE_RL=")) {
                    swipe = swipe.copy(remindersLeft = unescape(trimmed.substringAfter("SWIPE_RL=")))
                } else if (trimmed.startsWith("SWIPE_RR=")) {
                    swipe = swipe.copy(remindersRight = unescape(trimmed.substringAfter("SWIPE_RR=")))
                } else if (trimmed.startsWith("UPDATEDAT=")) {
                    updatedAt = trimmed.substringAfter("UPDATEDAT=").toLongOrNull() ?: 0L
                } else if (trimmed.startsWith("ROLLOVER=")) {
                    lastRolloverDate = unescape(trimmed.substringAfter("ROLLOVER="))
                }
            } else if (section == "[REMINDERS]") {
                val parts = trimmed.split("|")
                if (parts.size >= 7) {
                    reminders.add(
                        Reminder(
                            id = unescape(parts[0]),
                            title = unescape(parts[1]),
                            time = unescape(parts[2]),
                            repeat = unescape(parts[3]),
                            mode = unescape(parts[4]),
                            dueToday = parts[5].toBoolean(),
                            on = parts[6].toBoolean(),
                            anchorDay = parts.getOrNull(7)?.toIntOrNull() ?: -1
                        )
                    )
                }
            } else if (section == "[FRIDGE]") {
                val parts = trimmed.split("|")
                if (parts.size >= 5) {
                    fridge.add(
                        FridgeItem(
                            id = unescape(parts[0]),
                            name = unescape(parts[1]),
                            qty = unescape(parts[2]),
                            expiry = unescape(parts[3]),
                            location = unescape(parts[4]),
                            low = parts.getOrNull(5).toBoolean()
                        )
                    )
                }
            } else if (section == "[SECTIONS]") {
                val parts = trimmed.split("|")
                if (parts.size >= 2) {
                    sections.add(KitchenSection(unescape(parts[0]), unescape(parts[1]), parts.getOrNull(2).toBoolean()))
                }
            } else if (section == "[PLACES]") {
                val parts = trimmed.split("|")
                if (parts.size >= 2) places[unescape(parts[1])] = unescape(parts[0])
            } else if (section == "[SHOPPING]") {
                val parts = trimmed.split("|")
                if (parts.size >= 4) {
                    shoppingList.add(
                        ShoppingListItem(
                            id = unescape(parts[0]),
                            name = unescape(parts[1]),
                            qty = unescape(parts[2]),
                            checked = parts[3].toBoolean()
                        )
                    )
                }
            } else if (section == "[RECIPES]") {
                val parts = trimmed.split("|")
                if (parts.isNotEmpty()) {
                    when (parts[0]) {
                        "R" -> if (parts.size >= 3) {
                            recipes.add(Recipe(
                                id = unescape(parts[1]),
                                name = unescape(parts[2]),
                                ingredients = emptyList(),
                                steps = emptyList()
                            ))
                        }
                        "I" -> if (parts.size >= 2 && recipes.isNotEmpty()) {
                            val last = recipes.last()
                            val qty = if (parts.size >= 3) unescape(parts[2]) else ""
                            recipes[recipes.lastIndex] = last.copy(
                                ingredients = last.ingredients + RecipeIngredient(unescape(parts[1]), qty)
                            )
                        }
                        "S" -> if (parts.size >= 2 && recipes.isNotEmpty()) {
                            val last = recipes.last()
                            recipes[recipes.lastIndex] = last.copy(steps = last.steps + unescape(parts[1]))
                        }
                    }
                }
            } else if (section == "[MEALPLAN]") {
                val parts = trimmed.split("|")
                if (parts.size >= 4) {
                    mealPlan.add(
                        MealPlanEntry(
                            id = unescape(parts[0]),
                            date = unescape(parts[1]),
                            slot = unescape(parts[2]),
                            recipeId = unescape(parts[3])
                        )
                    )
                }
            }
        }
        return PlatefulState(quietHoursOn, reminders, doneIds, fridge, shoppingList, recipes, mealPlan, settings.copy(swipe = swipe), updatedAt, lastRolloverDate, sections.ifEmpty { DEFAULT_SECTIONS }, places).withPlaces()
    }
}
