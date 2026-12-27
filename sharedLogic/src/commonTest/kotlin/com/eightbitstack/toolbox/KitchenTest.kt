package com.eightbitstack.toolbox

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class KitchenTest {
    private val storage = MockStorage()
    private val repo = ToolboxRepository(storage)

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
        val state = ToolboxRepository(storage).state
        assertEquals(listOf(FridgeItem("f1", "Rice", "1 bag", "", "pantry", low = false)), state.fridge)
        assertEquals(listOf("Fridge", "Freezer", "Pantry", "Spice rack"), state.sections.map { it.name })
        assertEquals(DEFAULT_SECTIONS, state.sections)
        assertTrue(state.places.isEmpty())
    }

    @Test
    fun sectionsSurviveReload() {
        assertTrue(repo.addSection("Tea | coffee [top]"))
        val tea = repo.state.sections.last().id
        repo.moveSection(tea, 0)
        add("[odd]", tea)
        val loaded = ToolboxRepository(storage).state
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
        val state = ToolboxRepository(storage).state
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
}
