package com.eightbitstack.toolbox

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AddReceiverTest {
    private val repo = ToolboxRepository(object : StorageProvider {
        private val saved = mutableMapOf<String, String>()
        override fun saveString(key: String, value: String) { saved[key] = value }
        override fun getString(key: String): String? = saved[key]
    })

    private fun add(vararg extras: Pair<String, String>) = addFromCommand(repo, extras.toMap()::get)

    @Test
    fun addsShoppingItem() {
        assertTrue(add("type" to "shopping", "name" to "Limes", "qty" to "3").startsWith("ok"))
        assertEquals("3", repo.state.shoppingList.single { it.name == "Limes" }.qty)
    }

    @Test
    fun addsFridgeItemWithTheFormsDefaults() {
        assertTrue(add("type" to "fridge", "name" to "Ham").startsWith("ok"))
        val ham = repo.state.fridge.single { it.name == "Ham" }
        assertEquals(listOf("1", DateUtils.getTodayPlusDays(5), "fridge"), listOf(ham.qty, ham.expiry, ham.location))
    }

    @Test
    fun addsReminder() {
        assertTrue(add("type" to "reminder", "name" to "Bins", "time" to "08:00", "repeat" to "weekly").startsWith("ok"))
        val bins = repo.state.reminders.single { it.title == "Bins" }
        assertEquals(listOf("08:00", "weekly", "banner"), listOf(bins.time, bins.repeat, bins.mode))
    }

    @Test
    fun rejectsBadInputWithoutChangingAnything() {
        val before = repo.state
        listOf(
            add("type" to "shopping", "name" to " "),
            add("type" to "recipe", "name" to "Soup"),
            add("type" to "reminder", "name" to "Bins"),
            add("type" to "reminder", "name" to "Bins", "time" to "93:0"),
            add("type" to "reminder", "name" to "Bins", "time" to "08:00", "repeat" to "yearly"),
            add("type" to "fridge", "name" to "Ham", "expiry" to "Friday"),
            add("type" to "fridge", "name" to "Ham", "location" to "garage")
        ).forEach { assertTrue(it.startsWith("error"), it) }
        assertEquals(before, repo.state)
    }
}
