package com.eightbitstack.plateful

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlatefulRepositoryTest {

    @Test
    fun testBackslashesSurviveReload() {
        val storage = MockStorage()
        val steps = listOf("a\\nb", "a\\pb", "a|b", "a\nb", "ends \\")
        PlatefulRepository(storage).addRecipe("Odd \\new", emptyList(), steps)
        val loaded = PlatefulRepository(storage).state.recipes.last()
        assertEquals("Odd \\new", loaded.name)
        assertEquals(steps, loaded.steps)
    }

    @Test
    fun testDefaultStateSeeding() {
        val repo = PlatefulRepository(MockStorage())
        val state = repo.state
        assertTrue(state.quietHoursOn)
        // Production starter set: a small, example-like seed (not the old demo data).
        assertEquals(2, state.reminders.size)
        assertTrue(state.doneIds.isEmpty())
        assertEquals(2, state.fridge.size)
        assertEquals(2, state.shoppingList.size)
    }

    @Test
    fun testRolloverClearsRepeatingDoneButKeepsOneShot() {
        val repo = PlatefulRepository(MockStorage())
        // A repeating (daily) and a one-shot reminder, both marked done today.
        repo.addReminder("Daily thing", "08:00", "daily", "banner")
        repo.addReminder("Once thing", "08:00", "", "banner")
        val daily = repo.state.reminders.first { it.title == "Daily thing" }
        val once = repo.state.reminders.first { it.title == "Once thing" }
        repo.toggleDone(daily.id)
        repo.toggleDone(once.id)
        assertTrue(repo.state.doneIds.contains(daily.id))
        assertTrue(repo.state.doneIds.contains(once.id))

        // A fresh repo has never rolled over (lastRolloverDate is empty), so the
        // first call runs and reconciles done-state as if the day changed.
        repo.rolloverIfNeeded()

        // Repeating reminder's checkmark resets; one-shot completion is preserved.
        assertTrue(!repo.state.doneIds.contains(daily.id))
        assertTrue(repo.state.doneIds.contains(once.id))
    }

    @Test
    fun testRolloverIsNoOpWhenAlreadyRunToday() {
        val repo = PlatefulRepository(MockStorage())
        repo.rolloverIfNeeded()
        repo.addReminder("Daily", "08:00", "daily", "banner")
        val daily = repo.state.reminders.first { it.title == "Daily" }
        repo.toggleDone(daily.id)
        // Same day: another rollover should not wipe today's done state.
        repo.rolloverIfNeeded()
        assertTrue(repo.state.doneIds.contains(daily.id))
    }

    @Test
    fun testRolloverDateRoundTrips() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        repo.rolloverIfNeeded()
        val stamped = repo.state.lastRolloverDate
        assertTrue(stamped.isNotEmpty())

        val repo2 = PlatefulRepository(storage)
        assertEquals(stamped, repo2.state.lastRolloverDate)
    }

    @Test
    fun testUpdatedAtStampedOnMutationAndRoundTrips() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        // Fresh seed has never been stamped.
        assertEquals(0L, repo.state.updatedAt)

        repo.addShoppingItem("Marker", "1")
        assertTrue(repo.state.updatedAt > 0L, "mutation should stamp updatedAt")

        // Persisted timestamp survives a reload.
        val repo2 = PlatefulRepository(storage)
        assertEquals(repo.state.updatedAt, repo2.state.updatedAt)
    }

    @Test
    fun testToggleDone() {
        val repo = PlatefulRepository(MockStorage())
        repo.toggleDone("r1")
        assertTrue(repo.state.doneIds.contains("r1"))
        repo.toggleDone("r1")
        assertTrue(!repo.state.doneIds.contains("r1"))
    }

    @Test
    fun testAddReminder() {
        val repo = PlatefulRepository(MockStorage())
        repo.addReminder("Test Nudge", "08:00", "daily", "banner")
        val found = repo.state.reminders.firstOrNull { it.title == "Test Nudge" }
        assertTrue(found != null)
        assertEquals("08:00", found.time)
        assertEquals("daily", found.repeat)
        assertEquals("banner", found.mode)
    }

    @Test
    fun testShoppingListOperations() {
        val repo = PlatefulRepository(MockStorage())
        
        // Add
        repo.addShoppingItem("Apples", "6")
        val apples = repo.state.shoppingList.firstOrNull { it.name == "Apples" }
        assertTrue(apples != null)
        assertEquals("6", apples.qty)
        assertTrue(!apples.checked)

        // Toggle
        repo.toggleShoppingItem(apples.id)
        assertTrue(repo.state.shoppingList.first { it.id == apples.id }.checked)

        // Update
        repo.updateShoppingItem(apples.id, "Organic Apples", "10")
        val updatedApples = repo.state.shoppingList.first { it.id == apples.id }
        assertEquals("Organic Apples", updatedApples.name)
        assertEquals("10", updatedApples.qty)

        // Purchase / Move to fridge
        val originalFridgeSize = repo.state.fridge.size
        repo.purchaseShoppingItem(apples.id, "fridge", "2026-06-15")
        assertEquals(originalFridgeSize + 1, repo.state.fridge.size)
        assertTrue(repo.state.fridge.any { it.name == "Organic Apples" && it.qty == "10" && it.location == "fridge" })

        // Clear checked
        repo.clearCheckedShoppingItems()
        assertTrue(repo.state.shoppingList.none { it.id == apples.id })
    }

    @Test
    fun testPurchaseShoppingItemMovesToFridge() {
        val repo = PlatefulRepository(MockStorage())
        repo.addShoppingItem("Lemons", "4")
        val lemons = repo.state.shoppingList.first { it.name == "Lemons" }

        repo.purchaseShoppingItem(lemons.id, "pantry", "2026-07-01")

        assertTrue(repo.state.shoppingList.none { it.id == lemons.id })
        assertTrue(repo.state.fridge.any { it.name == "Lemons" && it.location == "pantry" && it.expiry == "2026-07-01" })
    }

    @Test
    fun testRestockFridgeItem() {
        val repo = PlatefulRepository(MockStorage())
        repo.addFridge("Hummus", "1 tub", "2026-06-20", "fridge")
        val hummus = repo.state.fridge.first { it.name == "Hummus" }

        repo.restockFridgeItem(hummus.id)

        assertTrue(repo.state.fridge.none { it.id == hummus.id })
        val listed = repo.state.shoppingList.first { it.name == "Hummus" }
        assertEquals("1 tub", listed.qty)
        assertTrue(!listed.checked)
    }

    @Test
    fun testRestockSkipsDuplicateAlreadyOnList() {
        val repo = PlatefulRepository(MockStorage())
        repo.addShoppingItem("Hummus", "2 tubs")
        repo.addFridge("hummus", "1 tub", "2026-06-20", "fridge")
        val fridgeItem = repo.state.fridge.first { it.name == "hummus" }

        repo.restockFridgeItem(fridgeItem.id)

        assertTrue(repo.state.fridge.none { it.id == fridgeItem.id })
        assertEquals(1, repo.state.shoppingList.count { it.name.equals("hummus", ignoreCase = true) })
    }

    @Test
    fun testPurchaseCheckedShoppingItemsMovesAllToFridge() {
        val repo = PlatefulRepository(MockStorage())
        repo.addShoppingItem("Bagels", "6")
        repo.addShoppingItem("Cream cheese", "1 tub")
        repo.addShoppingItem("Capers", "1 jar")
        val bagels = repo.state.shoppingList.first { it.name == "Bagels" }
        val creamCheese = repo.state.shoppingList.first { it.name == "Cream cheese" }
        repo.toggleShoppingItem(bagels.id)
        repo.toggleShoppingItem(creamCheese.id)

        repo.purchaseCheckedShoppingItems("freezer", "2026-08-01")

        assertTrue(repo.state.fridge.any { it.name == "Bagels" && it.location == "freezer" && it.expiry == "2026-08-01" })
        assertTrue(repo.state.fridge.any { it.name == "Cream cheese" && it.location == "freezer" })
        assertTrue(repo.state.shoppingList.none { it.checked })
        assertTrue(repo.state.shoppingList.any { it.name == "Capers" })
    }

    @Test
    fun testFridgeItemWithoutADateSurvivesReload() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        repo.addShoppingItem("Bagels", "6")
        repo.toggleShoppingItem(repo.state.shoppingList.first { it.name == "Bagels" }.id)

        repo.purchaseCheckedShoppingItems("fridge", "")

        val bagels = PlatefulRepository(storage).state.fridge.first { it.name == "Bagels" }
        assertEquals("", bagels.expiry)
        assertEquals("6", bagels.qty)
    }

    @Test
    fun testSerializationRoundTripWithSpecialCharacters() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        repo.addShoppingItem("Salt | pepper \\ mix", "1")
        repo.addFridge("Multi\nline", "2", "2026-06-20", "pantry")
        repo.addReminder("Pipes | and \\ slashes", "07:15", "weekly", "badge")

        val repo2 = PlatefulRepository(storage)

        assertTrue(repo2.state.shoppingList.any { it.name == "Salt | pepper \\ mix" })
        assertTrue(repo2.state.fridge.any { it.name == "Multi\nline" && it.location == "pantry" })
        val reminder = repo2.state.reminders.first { it.title == "Pipes | and \\ slashes" }
        assertEquals("07:15", reminder.time)
        assertEquals("weekly", reminder.repeat)
    }

    @Test
    fun testSettingsRoundTrip() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        repo.setAccent("forest")
        repo.setDarkMode(true)
        repo.setShowFlourishes(false)
        repo.setBackgroundPattern("dots")

        val repo2 = PlatefulRepository(storage)

        assertEquals(AppSettings("forest", true, false, "dots"), repo2.state.settings)
    }

    @Test
    fun testSkinSavesAndReloads() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        assertEquals("modern", repo.state.settings.skin)

        repo.setSkin("classic")

        assertEquals("classic", PlatefulRepository(storage).state.settings.skin)
    }

    @Test
    fun testDataSavedBeforeSkinsLoadsAsModernWithNothingLost() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        repo.setAccent("forest")
        repo.addRecipe("Mine", listOf(RecipeIngredient("Tofu", "1")), listOf("Cook."))
        repo.setSkin("classic")
        val saved = storage.getString("toolbox-state-v1")!!
        storage.saveString("toolbox-state-v1", saved.lines().filterNot { it.startsWith("SKIN=") }.joinToString("\n"))

        val old = PlatefulRepository(storage).state

        assertEquals(repo.state.copy(settings = repo.state.settings.copy(skin = "modern")), old)
    }

    @Test
    fun testResetKeepsSettings() {
        val repo = PlatefulRepository(MockStorage())
        repo.setAccent("sunset")
        repo.setDarkMode(true)
        repo.addShoppingItem("Scratch item", "1")

        repo.reset()

        assertEquals("sunset", repo.state.settings.accent)
        assertTrue(repo.state.settings.darkMode)
        assertTrue(repo.state.shoppingList.none { it.name == "Scratch item" })
    }

    @Test
    fun testRecipeOperations() {
        val repo = PlatefulRepository(MockStorage())

        repo.addRecipe(
            "Pasta",
            listOf(RecipeIngredient("Spaghetti", "200 g"), RecipeIngredient("Garlic", "2 cloves")),
            listOf("Boil the pasta.", "Fry the garlic and toss together.")
        )
        val pasta = repo.state.recipes.first { it.name == "Pasta" }
        assertEquals(2, pasta.ingredients.size)
        assertEquals(2, pasta.steps.size)

        repo.updateRecipe(
            pasta.id,
            "Garlic pasta",
            pasta.ingredients + RecipeIngredient("Chilli flakes", "1 pinch"),
            pasta.steps
        )
        val updated = repo.state.recipes.first { it.id == pasta.id }
        assertEquals("Garlic pasta", updated.name)
        assertEquals(3, updated.ingredients.size)

        repo.setMealSlot(DateUtils.getTodayPlusDays(1), "dinner", pasta.id)
        repo.deleteRecipe(pasta.id)
        assertTrue(repo.state.recipes.none { it.id == pasta.id })
        assertTrue(repo.state.mealPlan.none { it.recipeId == pasta.id })
    }

    @Test
    fun testRecipeSerializationRoundTrip() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        repo.addRecipe(
            "Tricky | recipe \\ name",
            listOf(RecipeIngredient("Salt | flakes", "1 tsp")),
            listOf("Step with | pipe", "Step with\nnewline")
        )

        val repo2 = PlatefulRepository(storage)

        val recipe = repo2.state.recipes.first { it.name == "Tricky | recipe \\ name" }
        assertEquals(RecipeIngredient("Salt | flakes", "1 tsp"), recipe.ingredients.single())
        assertEquals(listOf("Step with | pipe", "Step with\nnewline"), recipe.steps)
    }

    @Test
    fun testSendRecipeToShoppingListAddsEverythingNotAlreadyListed() {
        val repo = PlatefulRepository(MockStorage())
        // Set up the scenario explicitly so it doesn't depend on seed contents:
        // "Tofu" is long past its date, so it does not count as at home; "Coffee beans" is already on the list.
        repo.addFridge("Tofu", "1 block", "2020-12-31", "fridge")
        repo.addShoppingItem("Coffee beans", "1 bag")
        repo.addRecipe(
            "Test meal",
            listOf(
                RecipeIngredient("Tofu", "1 block"),
                RecipeIngredient("Coffee beans", "1 bag"),
                RecipeIngredient("Coconut milk", "1 can")
            ),
            listOf("Cook it.")
        )
        val recipe = repo.state.recipes.first { it.name == "Test meal" }
        val sizeBefore = repo.state.shoppingList.size

        assertEquals(2, repo.sendRecipeToShoppingList(recipe.id).added)
        assertEquals(0, repo.sendRecipeToShoppingList(recipe.id).added, "everything is already on the list")

        assertEquals(sizeBefore + 2, repo.state.shoppingList.size)
        assertTrue(repo.state.shoppingList.any { it.name == "Tofu" && !it.checked })
        assertTrue(repo.state.shoppingList.any { it.name == "Coconut milk" && !it.checked })
    }

    @Test
    fun testSetMealSlotUpsertsOnePerSlot() {
        val repo = PlatefulRepository(MockStorage())
        val date = DateUtils.getTodayPlusDays(1)
        repo.setMealSlot(date, "dinner", "rc1")
        assertEquals(1, repo.state.mealPlan.count { it.date == date && it.slot == "dinner" })
        // Re-assigning the same slot replaces, not appends.
        repo.setMealSlot(date, "dinner", "rc2")
        val slot = repo.state.mealPlan.filter { it.date == date && it.slot == "dinner" }
        assertEquals(1, slot.size)
        assertEquals("rc2", slot.first().recipeId)
        // A different slot on the same day coexists.
        repo.setMealSlot(date, "lunch", "rc1")
        assertEquals(2, repo.state.mealPlan.count { it.date == date })
        // Clearing removes just that slot.
        repo.clearMealSlot(date, "dinner")
        assertTrue(repo.state.mealPlan.none { it.date == date && it.slot == "dinner" })
        assertEquals(1, repo.state.mealPlan.count { it.date == date && it.slot == "lunch" })
    }

    @Test
    fun testSendPlannedMealsAddsMissingIngredientsForWindow() {
        val repo = PlatefulRepository(MockStorage())
        repo.addFridge("Eggs", "6", "", "fridge")
        repo.addRecipe("Omelette", listOf(RecipeIngredient("Eggs", "3"), RecipeIngredient("Cheese", "50 g")), listOf("Cook."))
        val omelette = repo.state.recipes.first { it.name == "Omelette" }
        repo.setMealSlot(DateUtils.getTodayPlusDays(2), "breakfast", omelette.id)
        // A recipe planned outside the 7-day window must be ignored.
        repo.addRecipe("FarOff", listOf(RecipeIngredient("Truffle", "1")), listOf("Cook."))
        val farOff = repo.state.recipes.first { it.name == "FarOff" }
        repo.setMealSlot(DateUtils.getTodayPlusDays(30), "dinner", farOff.id)

        val sizeBefore = repo.state.shoppingList.size
        val added = repo.sendPlannedMealsToShoppingList(days = 7).added

        assertTrue(added > 0)
        assertEquals(sizeBefore + added, repo.state.shoppingList.size)

        assertTrue(repo.state.shoppingList.any { it.name == "Cheese" && !it.checked }) // missing -> added
        assertTrue(repo.state.shoppingList.none { it.name == "Eggs" }) // at home -> left off
        assertTrue(repo.state.shoppingList.none { it.name == "Truffle" }) // outside window -> skipped
    }

    @Test
    fun testMealPlanRoundTrips() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        val date = DateUtils.getTodayPlusDays(3)
        repo.setMealSlot(date, "dinner", "rc1")

        val repo2 = PlatefulRepository(storage)
        val entry = repo2.state.mealPlan.firstOrNull { it.date == date && it.slot == "dinner" }
        assertTrue(entry != null)
        assertEquals("rc1", entry.recipeId)
    }

    @Test
    fun testGarbageStorageDoesNotCrash() {
        val storage = MockStorage()
        storage.saveString("toolbox-state-v1", "not a valid state\n[GARBAGE]\n???|x")
        val repo = PlatefulRepository(storage)
        // Lenient parser skips unparseable lines rather than throwing
        assertTrue(repo.state.reminders.isEmpty())
        assertTrue(repo.state.quietHoursOn)
    }

    @Test
    fun testPersistence() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        repo.toggleDone("r1") // modify state
        
        // Re-instantiate repo with same storage to check if modified state is loaded
        val repo2 = PlatefulRepository(storage)
        assertTrue(repo2.state.doneIds.contains("r1"))
    }

    // --- Weekly / monthly anchors ---

    /** Storage holding one repeating reminder whose anchor day is [anchor], or a
     *  record saved before anchors existed when [anchor] is null. */
    private fun storageWithReminder(repeat: String, anchor: Int?, dueToday: Boolean = true): MockStorage {
        val storage = MockStorage()
        PlatefulRepository(storage).addReminder("Bins out", "08:00", repeat, "banner")
        val raw = storage.getString("toolbox-state-v1")!!
        val edited = raw.lines().joinToString("\n") { line ->
            if (!line.contains("|Bins out|")) line
            else (line.split("|").take(5) + listOf(dueToday.toString(), "true") + listOfNotNull(anchor?.toString())).joinToString("|")
        }
        storage.saveString("toolbox-state-v1", edited)
        return storage
    }

    private fun PlatefulRepository.bins() = state.reminders.first { it.title == "Bins out" }

    private fun otherWeekday() = DateUtils.todayDayOfWeek() % 7 + 1

    @Test
    fun testAnchorRoundTrips() {
        val repo = PlatefulRepository(storageWithReminder("weekly", otherWeekday()))
        assertEquals(otherWeekday(), repo.bins().anchorDay)
    }

    @Test
    fun testWeeklyReminderIsNotDueOnOtherWeekdays() {
        val repo = PlatefulRepository(storageWithReminder("weekly", otherWeekday()))
        repo.rolloverIfNeeded()
        assertTrue(!repo.bins().dueToday)
    }

    @Test
    fun testReminderSavedBeforeAnchorsStaysDueAfterRollover() {
        for (repeat in listOf("weekly", "monthly")) {
            val repo = PlatefulRepository(storageWithReminder(repeat, anchor = null))
            repo.rolloverIfNeeded()
            assertTrue(repo.bins().dueToday, "$repeat reminder should still come due")
        }
    }

    @Test
    fun testReminderSavedBeforeAnchorsGetsAnAnchorOnRollover() {
        val repo = PlatefulRepository(storageWithReminder("weekly", anchor = null))
        repo.rolloverIfNeeded()
        assertEquals(DateUtils.todayDayOfWeek(), repo.bins().anchorDay)
    }

    @Test
    fun testEditingTitleKeepsWeeklyAnchor() {
        val repo = PlatefulRepository(storageWithReminder("weekly", otherWeekday()))
        val r = repo.bins()
        repo.updateReminder(r.id, "Recycling out", r.time, r.repeat, r.mode)
        assertEquals(otherWeekday(), repo.state.reminders.first { it.id == r.id }.anchorDay)
    }

    @Test
    fun testChangingRepeatRecomputesDueToday() {
        val repo = PlatefulRepository(storageWithReminder("weekly", otherWeekday(), dueToday = false))
        val r = repo.bins()
        repo.updateReminder(r.id, r.title, r.time, "daily", r.mode)
        assertTrue(repo.bins().dueToday)
    }

    @Test
    fun testMonthlyAnchorFallsBackToLastDayOfShortMonth() {
        assertTrue(isRepeatDueOn("monthly", 31, dayOfWeek = 7, dayOfMonth = 28, daysInMonth = 28))
        assertTrue(!isRepeatDueOn("monthly", 31, dayOfWeek = 6, dayOfMonth = 27, daysInMonth = 28))
        assertTrue(!isRepeatDueOn("monthly", 31, dayOfWeek = 2, dayOfMonth = 30, daysInMonth = 31))
    }

    // --- Duplicate shopping items ---

    @Test
    fun testAddingListedItemSumsPlainQuantities() {
        val repo = PlatefulRepository(MockStorage())
        repo.addShoppingItem("Limes", "2")
        repo.addShoppingItem(" limes ", "3")
        assertEquals("5", repo.state.shoppingList.single { it.name == "Limes" }.qty)
        assertTrue(repo.state.shoppingList.none { it.name == " limes " })
    }

    @Test
    fun testAddingListedItemKeepsBothTextQuantities() {
        val repo = PlatefulRepository(MockStorage())
        repo.addShoppingItem("Rice", "1 bag")
        repo.addShoppingItem("Rice", "500 g")
        assertEquals("1 bag + 500 g", repo.state.shoppingList.single { it.name == "Rice" }.qty)
    }

    @Test
    fun testBlankQuantityIsOneForNewItemsAndLeavesListedItemsAlone() {
        val repo = PlatefulRepository(MockStorage())
        repo.addShoppingItem("Rice", "1 bag")
        repo.addShoppingItem("Rice", "")
        repo.addShoppingItem("Limes", "")
        assertEquals("1 bag", repo.state.shoppingList.single { it.name == "Rice" }.qty)
        val limes = repo.state.shoppingList.single { it.name == "Limes" }
        assertEquals("1", limes.qty)
        repo.updateShoppingItem(limes.id, "Limes", "")
        assertEquals("1", repo.state.shoppingList.single { it.name == "Limes" }.qty)
    }

    @Test
    fun testAddingItemAlreadyCheckedOffAddsNewEntry() {
        val repo = PlatefulRepository(MockStorage())
        repo.addShoppingItem("Limes", "2")
        repo.toggleShoppingItem(repo.state.shoppingList.first { it.name == "Limes" }.id)
        repo.addShoppingItem("Limes", "3")
        assertEquals(listOf("2", "3"), repo.state.shoppingList.filter { it.name == "Limes" }.map { it.qty })
    }

    @Test
    fun testRestoreBringsBackDeletedReminderAndSavesIt() {
        val storage = MockStorage()
        val repo = PlatefulRepository(storage)
        repo.toggleDone("r1")
        val before = repo.state
        repo.deleteReminder("r1")
        repo.restore(before)
        val reloaded = PlatefulRepository(storage).state
        assertEquals(before.reminders, reloaded.reminders)
        assertEquals(listOf("r1"), reloaded.doneIds)
    }

    @Test
    fun testSwipeSettingsRoundTrip() {
        val storage = MockStorage()
        val swipe = SwipeSettings("edit", "none", "nudge", "edit", "none", "edit")
        PlatefulRepository(storage).setSwipeSettings(swipe)
        assertEquals(swipe, PlatefulRepository(storage).state.settings.swipe)
    }
}

class MockStorage : StorageProvider {
    private val map = mutableMapOf<String, String>()
    
    override fun saveString(key: String, value: String) {
        map[key] = value
    }

    override fun getString(key: String): String? {
        return map[key]
    }
}
// Note: Overriding expect class is allowed in Kotlin multiplatform test mock as long as the mock has the same methods.
// To avoid compilation errors about expect class sub-classing, we can make KeyValueStorage open or define an interface, 
// but since KeyValueStorage is expect class, let's make sure it compiles. If expect class cannot be subclassed, 
// MockStorage can just implement a simple delegate or be defined natively. Let's see if this compiles!
