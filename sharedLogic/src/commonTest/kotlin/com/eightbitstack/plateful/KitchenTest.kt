package com.eightbitstack.plateful

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class KitchenTest {
    private val storage = MockStorage()
    private val repo = PlatefulRepository(storage)

    private fun add(name: String, section: String, qty: String = "", expiry: String = ""): FridgeItem {
        repo.addFridge(name, qty, expiry, section)
        return repo.state.fridge.last()
    }

    private fun item(id: String) = repo.state.fridge.first { it.id == id }
    private fun sectionNames() = repo.state.sections.map { it.name }

    @Test
    fun namesMatchIgnoringCapitalsSpacesAndPlurals() {
        listOf(
            "Green onions" to "green  onion", "Berries" to "berry", "Tomatoes" to " tomato",
            "Radishes" to "radish", "Peas" to "pea", "Pies" to "pie", "Hummus" to "hummus"
        ).forEach { (a, b) -> assertEquals(nameKey(a), nameKey(b)) }
        assertNotEquals(nameKey("Salmon"), nameKey("Salmon fillets"))
        assertEquals("watercress", nameKey("Watercress"))
    }

    @Test
    fun oldSavedDataLoads() {
        storage.saveString("toolbox-state-v1", "QUIETHOURS=true\n[FRIDGE]\nf1|Rice|1 bag||pantry\n")
        val state = PlatefulRepository(storage).state
        assertEquals(listOf(FridgeItem("f1", "Rice", "1 bag", "", "pantry", low = false)), state.fridge)
        assertEquals(listOf("Fridge", "Freezer", "Pantry", "Spice rack"), state.sections.map { it.name })
        assertEquals(DEFAULT_SECTIONS, state.sections)
    }

    @Test
    fun itemsSavedBeforeSectionsAreRememberedWhereTheyWere() {
        storage.saveString("toolbox-state-v1", "[FRIDGE]\nf1|Rice|1 bag||pantry\nf2|Peas|1||freezer\n[PLACES]\nspices|pea\n")
        val old = PlatefulRepository(storage)
        old.consumeFridge("f1")
        assertEquals("pantry", old.state.sectionFor("rice").id)
        assertEquals("spices", old.state.sectionFor("Peas").id) // a saved place wins
    }

    @Test
    fun sectionsSurviveReload() {
        assertTrue(repo.addSection("Tea | coffee [top]"))
        val tea = repo.state.sections.last().id
        repo.moveSection(tea, 0)
        add("[odd]", tea)
        val loaded = PlatefulRepository(storage).state
        assertEquals("Tea | coffee [top]", loaded.sections.first().name)
        assertEquals(repo.state.sections, loaded.sections)
        assertEquals(repo.state.fridge, loaded.fridge)
        assertEquals(repo.state.places, loaded.places)
    }

    @Test
    fun sectionNamesMustBeUniqueAndNotBlank() {
        val before = repo.state
        assertFalse(repo.addSection(" "))
        assertFalse(repo.addSection("FRIDGE"))
        assertFalse(repo.renameSection("pantry", "freezer"))
        assertFalse(repo.renameSection("gone", "Shed"))
        assertEquals(before, repo.state)
        assertTrue(repo.renameSection("fridge", "FRIDGE"))
        assertTrue(repo.addSection("  Dry cupboard "))
        assertEquals(listOf("FRIDGE", "Freezer", "Pantry", "Spice rack", "Dry cupboard"), sectionNames())
    }

    @Test
    fun movingASectionStaysInsideTheList() {
        repo.moveSection("fridge", 99)
        assertEquals(listOf("Freezer", "Pantry", "Spice rack", "Fridge"), sectionNames())
        repo.moveSection("fridge", -1)
        assertEquals(DEFAULT_SECTIONS, repo.state.sections)
    }

    @Test
    fun deletingASectionMovesItsItems() {
        val rice = add("Rice", "pantry")
        val before = repo.state
        assertFalse(repo.deleteSection("pantry", null))
        assertFalse(repo.deleteSection("pantry", "pantry"))
        assertFalse(repo.deleteSection("pantry", "gone"))
        assertEquals(before, repo.state)
        assertTrue(repo.deleteSection("pantry", "spices"))
        assertEquals(listOf("Fridge", "Freezer", "Spice rack"), sectionNames())
        assertEquals("spices", item(rice.id).location)
        repo.consumeFridge(rice.id)
        assertEquals("spices", repo.state.sectionFor("rice").id)
    }

    @Test
    fun deletingAnEmptySectionForgetsItsPlaces() {
        repo.consumeFridge(add("Rice", "pantry").id)
        assertEquals("pantry", repo.state.sectionFor("Rice").id)
        assertTrue(repo.deleteSection("pantry", null))
        assertEquals("fridge", repo.state.sectionFor("Rice").id)
        assertTrue(repo.state.places.none { it.value == "pantry" })
    }

    @Test
    fun theLastSectionStays() {
        listOf("freezer", "pantry", "spices").forEach { assertTrue(repo.deleteSection(it, null)) }
        repo.state.fridge.forEach { repo.consumeFridge(it.id) }
        assertFalse(repo.deleteSection("fridge", null))
        assertEquals(listOf("Fridge"), sectionNames())
    }

    @Test
    fun itemsInAMissingSectionShowInTheFirst() {
        assertEquals("fridge", add("Tea", "gone").location)
        storage.saveString("toolbox-state-v1", "[FRIDGE]\nf1|Rice|1 bag||gone\n")
        val state = PlatefulRepository(storage).state
        assertEquals(listOf("Rice"), state.itemsIn("fridge").map { it.name })
    }

    @Test
    fun sectionsListDatedItemsFirstThenNames() {
        add("Turmeric", "spices")
        add("cumin", "spices")
        add("Old", "spices", expiry = "2027-02-01")
        add("Older", "spices", expiry = "2027-01-01")
        add("Rice", "pantry")
        assertEquals(listOf("Older", "Old", "cumin", "Turmeric"), repo.state.itemsIn("spices").map { it.name })
    }

    @Test
    fun placesFollowTheLatestSave() {
        val cumin = add("Cumin", "pantry")
        repo.updateFridge(cumin.id, "Cumin", "", "", "spices")
        assertEquals("spices", repo.state.sectionFor("cumins").id)
    }

    private fun ticked(name: String, qty: String = ""): String {
        repo.addShoppingItem(name, qty)
        val id = repo.state.shoppingList.last().id
        repo.toggleShoppingItem(id)
        return id
    }

    private fun listed(name: String) = repo.state.shoppingList.filter { it.name == name }

    @Test
    fun runningLowAddsToTheListOnce() {
        val paprika = add("Paprika", "spices")
        repo.setLow(paprika.id, true)
        assertEquals(paprika.copy(low = true), item(paprika.id))
        assertEquals(listOf("1" to false), listed("Paprika").map { it.qty to it.checked })
        val list = repo.state.shoppingList
        repo.setLow(paprika.id, true)
        assertEquals(list, repo.state.shoppingList)
        repo.setLow(paprika.id, false)
        assertEquals(paprika, item(paprika.id))
        assertEquals(list, repo.state.shoppingList)
    }

    @Test
    fun runningLowSkipsWhatIsAlreadyListedEvenTicked() {
        ticked("paprikas")
        repo.addShoppingItem("cumin", "1")
        val list = repo.state.shoppingList
        repo.setLow(add("Paprika", "spices").id, true)
        repo.setLow(add("Cumin", "spices").id, true)
        assertEquals(list, repo.state.shoppingList)
    }

    @Test
    fun lowSurvivesReloadAndEdits() {
        val paprika = add("Paprika", "spices")
        repo.setLow(paprika.id, true)
        repo.updateFridge(paprika.id, "Smoked paprika", "1 jar", "", "pantry")
        assertTrue(item(paprika.id).low)
        assertTrue(PlatefulRepository(storage).state.fridge.last().low)
    }

    @Test
    fun putAwayUsesEachPickedSection() {
        val soy = ticked("Soy sauce", "3 Tbsp")
        val oats = ticked("Oats", "2 bags")
        repo.addShoppingItem("Limes", "3")
        repo.putAway(mapOf(soy to "pantry", oats to "fridge"))
        assertEquals(
            listOf(Triple("Soy sauce", "", "pantry"), Triple("Oats", "", "fridge")),
            repo.state.fridge.takeLast(2).map { Triple(it.name, it.qty + it.expiry, it.location) }
        )
        assertTrue(repo.state.shoppingList.none { it.id == soy || it.id == oats })
        assertEquals(1, listed("Limes").size)
        assertEquals("pantry", repo.state.sectionFor("soy sauce").id)
    }

    @Test
    fun putAwayRefreshesALowItem() {
        val paprika = add("Paprika", "pantry", "1 jar", "2027-01-01")
        repo.setLow(paprika.id, true)
        val bought = listed("Paprika").single().id
        repo.toggleShoppingItem(bought)
        val size = repo.state.fridge.size
        repo.putAway(mapOf(bought to "spices"))
        assertEquals(size, repo.state.fridge.size)
        assertEquals(FridgeItem(paprika.id, "Paprika", "", "", "spices"), item(paprika.id))
    }

    @Test
    fun putAwayAddsBesideAnItemThatIsNotLow() {
        val milk = repo.state.fridge.first { it.name == "Milk" }
        repo.putAway(mapOf(ticked("Milk") to "fridge"))
        assertEquals(2, repo.state.fridge.count { it.name == "Milk" })
        assertEquals(milk, item(milk.id))
    }

    @Test
    fun putAwaySkipsItemsThatChangedMeanwhile() {
        val deleted = ticked("Oats")
        val unticked = ticked("Limes")
        val kept = ticked("Rice")
        val notPicked = ticked("Tea")
        repo.deleteShoppingItem(deleted)
        repo.toggleShoppingItem(unticked)
        val shelf = repo.state.fridge.size
        repo.putAway(listOf(deleted, unticked, kept).associateWith { "pantry" })
        assertEquals(listOf("Rice"), repo.state.fridge.drop(shelf).map { it.name })
        assertEquals(listOf(unticked, notPicked), repo.state.shoppingList.takeLast(2).map { it.id })
    }

    @Test
    fun buyAgainWithoutAQuantityListsOne() {
        repo.restockFridgeItem(add("Cumin", "spices").id)
        assertEquals("1", listed("Cumin").single().qty)
    }

    private val today = DateUtils.getTodayPlusDays(0)

    private fun recipe(vararg ingredients: Pair<String, String>): String {
        repo.addRecipe("Test meal", ingredients.map { RecipeIngredient(it.first, it.second) }, emptyList())
        return repo.state.recipes.last().id
    }

    @Test
    fun recipesLeaveOffWhatIsAtHome() {
        add("soy  sauce", "pantry")
        add("Green onion", "spices")
        val id = recipe("Soy sauce" to "3 Tbsp", "Green onions" to "2", "Salmon fillets" to "2")
        val result = repo.sendRecipeToShoppingList(id)
        assertEquals(1, result.added)
        assertEquals(
            listOf("Soy sauce" to "Pantry", "Green onions" to "Spice rack"),
            result.atHome.map { it.ingredient.name to it.section.name }
        )
        assertEquals("3 Tbsp", result.atHome.first().ingredient.qty)
        assertEquals(1, listed("Salmon fillets").size)
        assertTrue(listed("Soy sauce").isEmpty())
    }

    @Test
    fun aSimilarNameIsNotAtHome() {
        add("Salmon", "freezer")
        assertEquals(1, repo.sendRecipeToShoppingList(recipe("Salmon fillets" to "2")).added)
    }

    @Test
    fun whatIsRunningLowIsBought() {
        repo.setLow(add("Paprika", "spices").id, true)
        repo.deleteShoppingItem(listed("Paprika").single().id)
        assertEquals(1, repo.sendRecipeToShoppingList(recipe("Paprika" to "1 tsp")).added)
    }

    @Test
    fun foodPastItsDateIsBoughtButNotOnTheDayItself() {
        add("Cream", "fridge", expiry = DateUtils.getTodayPlusDays(-1))
        add("Yogurt", "fridge", expiry = today)
        val result = repo.sendRecipeToShoppingList(recipe("Cream" to "1", "Yogurt" to "1"))
        assertEquals(listOf("Yogurt"), result.atHome.map { it.ingredient.name })
        assertEquals(1, listed("Cream").size)
    }

    @Test
    fun aFreshOneCountsBesideAnOldOne() {
        add("Cream", "fridge", expiry = DateUtils.getTodayPlusDays(-1))
        add("Cream", "freezer")
        assertEquals("Freezer", repo.sendRecipeToShoppingList(recipe("Cream" to "1")).atHome.single().section.name)
    }

    @Test
    fun whatIsListedIsNotReportedAsAtHome() {
        add("Oats", "pantry")
        repo.addShoppingItem("Oats", "1")
        val result = repo.sendRecipeToShoppingList(recipe("Oats" to "1 cup"))
        assertEquals(0, result.added)
        assertTrue(result.atHome.isEmpty())
    }

    @Test
    fun everythingCanBeAddedAnyway() {
        add("Oats", "pantry")
        val result = repo.sendRecipeToShoppingList(recipe("Oats" to "1 cup"), all = true)
        assertEquals(1, result.added)
        assertTrue(result.atHome.isEmpty())
    }

    @Test
    fun plannedMealsLeaveOffWhatIsAtHomeOnce() {
        repo.state.mealPlan.forEach { repo.clearMealSlot(it.date, it.slot) }
        add("Oats", "pantry")
        repo.setMealSlot(today, "breakfast", recipe("Oats" to "1 cup", "Honey" to "1"))
        repo.setMealSlot(today, "lunch", recipe("oats" to "2 cups"))
        val result = repo.sendPlannedMealsToShoppingList(7)
        assertEquals(1, result.added)
        assertEquals(listOf("Oats"), result.atHome.map { it.ingredient.name })
    }

    @Test
    fun collapsedSectionsStayCollapsed() {
        repo.setCollapsed("pantry", true)
        repo.renameSection("pantry", "Dry cupboard")
        assertEquals(listOf("pantry"), PlatefulRepository(storage).state.sections.filter { it.collapsed }.map { it.id })
        repo.setCollapsed("pantry", false)
        assertTrue(PlatefulRepository(storage).state.sections.none { it.collapsed })
    }

    @Test
    fun sectionsSavedBeforeCollapsingAreOpen() {
        storage.saveString("toolbox-state-v1", "[SECTIONS]\nfridge|Fridge\n")
        assertEquals(listOf(KitchenSection("fridge", "Fridge")), PlatefulRepository(storage).state.sections)
    }
}
