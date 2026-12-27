package com.eightbitstack.toolbox

import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MemoryStorage : StorageProvider {
    private val saved = mutableMapOf<String, String>()
    override fun saveString(key: String, value: String) { saved[key] = value }
    override fun getString(key: String): String? = saved[key]
}

class CommandsTest {
    private val repo = ToolboxRepository(MemoryStorage())

    private fun run(json: String) = applyCommand(repo, JSONObject(json))

    private fun ok(json: String) = run(json).also { assertTrue(it.startsWith("ok: "), it) }

    private fun refused(json: String): String {
        val before = repo.state
        val message = run(json)
        assertTrue(message.startsWith("error: "), "$json gave $message")
        assertEquals(before, repo.state, json)
        return message
    }

    @Test
    fun addsRecipe() {
        ok("""{"do":"add","type":"recipe","name":" Dal ","ingredients":[{"name":"Lentils","qty":"200 g"},{"name":"Salt"}],"steps":["Boil","Season"]}""")
        val dal = repo.state.recipes.last()
        assertEquals("Dal", dal.name)
        assertEquals(listOf(RecipeIngredient("Lentils", "200 g"), RecipeIngredient("Salt", "")), dal.ingredients)
        assertEquals(listOf("Boil", "Season"), dal.steps)
    }

    @Test
    fun refusesExistingRecipeName() {
        refused("""{"do":"add","type":"recipe","name":"CREAMY TOMATO PASTA"}""")
    }

    @Test
    fun editKeepsOmittedFields() {
        val before = repo.state.recipes.first()
        ok("""{"do":"edit","type":"recipe","match":"creamy tomato pasta","steps":["Order in"]}""")
        assertEquals(before.copy(steps = listOf("Order in")), repo.state.recipes.first())
    }

    @Test
    fun addsEditsDeletesShopping() {
        val before = repo.state.shoppingList
        ok("""{"do":"add","type":"shopping","name":"Limes","qty":3}""")
        val limes = repo.state.shoppingList.last()
        assertEquals(listOf("Limes", "3"), listOf(limes.name, limes.qty))
        ok("""{"do":"edit","type":"shopping","match":"limes","checked":true}""")
        assertEquals(limes.copy(checked = true), repo.state.shoppingList.last())
        ok("""{"do":"edit","type":"shopping","match":"limes","qty":"4"}""")
        assertEquals(limes.copy(checked = true, qty = "4"), repo.state.shoppingList.last())
        ok("""{"do":"delete","type":"shopping","match":"limes"}""")
        assertEquals(before, repo.state.shoppingList)
    }

    @Test
    fun addsEditsDeletesFridge() {
        val before = repo.state.fridge
        ok("""{"do":"add","type":"fridge","name":"Peas","qty":"1 bag"}""")
        val peas = repo.state.fridge.last()
        assertEquals(listOf("Peas", "1 bag", "", "fridge"), listOf(peas.name, peas.qty, peas.expiry, peas.location))
        ok("""{"do":"edit","type":"fridge","match":"${peas.id}","location":"freezer","expiry":"2027-02-28"}""")
        assertEquals(peas.copy(location = "freezer", expiry = "2027-02-28"), repo.state.fridge.last())
        ok("""{"do":"delete","type":"fridge","match":"peas"}""")
        assertEquals(before, repo.state.fridge)
    }

    @Test
    fun addsEditsDeletesReminder() {
        val before = repo.state.reminders
        ok("""{"do":"add","type":"reminder","name":"Bins","time":"08:00","repeat":"weekly"}""")
        val bins = repo.state.reminders.last()
        assertEquals(listOf("Bins", "08:00", "weekly", "banner"), listOf(bins.title, bins.time, bins.repeat, bins.mode))
        ok("""{"do":"edit","type":"reminder","match":"bins","time":"09:30","on":false,"done":true}""")
        assertEquals(bins.copy(time = "09:30", on = false), repo.state.reminders.last())
        assertEquals(listOf(bins.id), repo.state.doneIds)
        ok("""{"do":"edit","type":"reminder","match":"bins","done":true}""")
        assertEquals(listOf(bins.id), repo.state.doneIds)
        ok("""{"do":"delete","type":"reminder","match":"bins"}""")
        assertEquals(before, repo.state.reminders)
    }

    @Test
    fun remindersRepeatOnTheDayAsked() {
        val today = DateUtils.todayDayOfWeek()
        val names = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")
        val other = today % 7 + 1
        val message = ok("""{"do":"add","type":"reminder","name":"Bins","time":"08:00","repeat":"weekly","day":"${names[other - 1]}"}""")
        assertTrue("\"day\":\"${names[other - 1]}\"" in message, message)
        assertEquals(listOf(other, false), repo.state.reminders.last().let { listOf(it.anchorDay, it.dueToday) })
        ok("""{"do":"edit","type":"reminder","match":"Bins","day":"${names[today - 1]}"}""")
        assertEquals(listOf(today, true), repo.state.reminders.last().let { listOf(it.anchorDay, it.dueToday) })
        ok("""{"do":"edit","type":"reminder","match":"Bins","repeat":"monthly","day":31}""")
        assertEquals(31, repo.state.reminders.last().anchorDay)
        val shown = snapshot(repo.state, "2027-01-05").getJSONArray("reminders")
        assertEquals(31, shown.getJSONObject(shown.length() - 1).getInt("day"))
        assertFalse(shown.getJSONObject(0).has("day"))
    }

    @Test
    fun deleteReturnsItem() {
        val today = repo.state.mealPlan.single().date
        val message = ok("""{"do":"delete","type":"recipe","match":"rc1"}""")
        listOf("Garlic", "2 cloves", "Boil the pasta until just tender.", today, "dinner").forEach {
            assertTrue(it in message, "$it missing from $message")
        }
        assertFalse(repo.state.recipes.any { it.id == "rc1" })
        assertTrue(repo.state.mealPlan.isEmpty())
    }

    @Test
    fun ambiguousNameChangesNothing() {
        repo.addFridge("milk", "2", "", "fridge")
        val ids = repo.state.fridge.filter { it.name.equals("milk", ignoreCase = true) }.map { it.id }
        val message = refused("""{"do":"delete","type":"fridge","match":"Milk"}""")
        ids.forEach { assertTrue(it in message, message) }
        ok("""{"do":"delete","type":"fridge","match":"${ids[0]}"}""")
        assertEquals(listOf(ids[1]), repo.state.fridge.filter { it.name.equals("milk", ignoreCase = true) }.map { it.id })
    }

    @Test
    fun unknownNameSuggests() {
        val message = refused("""{"do":"delete","type":"recipe","match":"pasta"}""")
        assertTrue("Creamy tomato pasta" in message, message)
    }

    @Test
    fun plansAndUnplans() {
        ok("""{"do":"plan","recipe":"rc1","date":"2027-01-05","slot":"dinner"}""")
        ok("""{"do":"plan","recipe":"Leftovers night","date":"2027-01-05","slot":"dinner"}""")
        assertEquals(listOf("rc2"), repo.state.mealPlan.filter { it.date == "2027-01-05" }.map { it.recipeId })
        ok("""{"do":"unplan","date":"2027-01-05","slot":"dinner"}""")
        assertTrue(repo.state.mealPlan.none { it.date == "2027-01-05" })
        refused("""{"do":"unplan","date":"2027-01-05","slot":"dinner"}""")
    }

    @Test
    fun sendsToList() {
        assertEquals("ok: 4 ingredients added", run("""{"do":"to-list","recipe":"rc1"}"""))
        assertEquals("ok: Already on your list", run("""{"do":"to-list","recipe":"rc1"}"""))
        assertEquals("ok: Already on your list", run("""{"do":"to-list","days":7}"""))
    }

    @Test
    fun changesSettings() {
        val swipe = repo.state.settings.swipe
        ok("""{"do":"settings","skin":"jars"}""")
        assertEquals(AppSettings(skin = "jars"), repo.state.settings)
        ok("""{"do":"settings","darkMode":true,"accent":"cyber","pattern":"dots","quietHours":false,"expiryNotifications":false}""")
        assertEquals(
            AppSettings(accent = "cyber", darkMode = true, backgroundPattern = "dots", expiryNotificationsOn = false, swipe = swipe, skin = "jars"),
            repo.state.settings
        )
        assertFalse(repo.state.quietHoursOn)
    }

    @Test
    fun refusesBadInput() {
        listOf(
            """{}""",
            """{"do":"reset"}""",
            """{"do":"add","type":"car","name":"x"}""",
            """{"do":"add","type":"shopping","name":"x","quantity":"2"}""",
            """{"do":"add","type":"shopping","name":" "}""",
            """{"do":"add","type":"shopping","name":null}""",
            """{"do":"add","type":"shopping","name":"x","checked":true}""",
            """{"do":"edit","type":"shopping","match":"Bread","name":""}""",
            """{"do":"edit","type":"shopping","match":"Bread","name":"Rolls","checked":"yes"}""",
            """{"do":"edit","type":"shopping","match":"Bread"}""",
            """{"do":"add","type":"recipe","name":"x","ingredients":[{"name":" ","qty":"1"}]}""",
            """{"do":"add","type":"recipe","name":"x","ingredients":["salt"]}""",
            """{"do":"add","type":"recipe","name":"x","steps":"Boil"}""",
            """{"do":"add","type":"reminder","name":"x"}""",
            """{"do":"add","type":"reminder","name":"x","time":"93:0"}""",
            """{"do":"add","type":"reminder","name":"x","time":"08:00","repeat":"yearly"}""",
            """{"do":"add","type":"reminder","name":"x","time":"08:00","day":"mon"}""",
            """{"do":"add","type":"reminder","name":"x","time":"08:00","repeat":"daily","day":"mon"}""",
            """{"do":"add","type":"reminder","name":"x","time":"08:00","repeat":"weekly","day":"someday"}""",
            """{"do":"add","type":"reminder","name":"x","time":"08:00","repeat":"weekly","day":1}""",
            """{"do":"add","type":"reminder","name":"x","time":"08:00","repeat":"monthly","day":32}""",
            """{"do":"edit","type":"reminder","match":"r1","name":"x","day":"mon"}""",
            """{"do":"add","type":"fridge","name":"x","expiry":"soon"}""",
            """{"do":"add","type":"fridge","name":"x","location":"shed"}""",
            """{"do":"plan","recipe":"rc1","date":"2026-02-30","slot":"dinner"}""",
            """{"do":"plan","recipe":"rc1","date":"2027-01-05","slot":"brunch"}""",
            """{"do":"to-list"}""",
            """{"do":"to-list","recipe":"rc1","days":7}""",
            """{"do":"to-list","days":0}""",
            """{"do":"settings"}""",
            """{"do":"settings","skin":"paper"}""",
            """{"do":"settings","darkMode":true,"accent":"pink"}"""
        ).forEach { refused(it) }
    }

    @Test
    fun snapshotHasEverything() {
        repo.toggleDone("r1")
        val s = JSONObject(snapshot(repo.state, "2027-01-05").toString())
        assertEquals(setOf("today", "recipes", "plan", "shopping", "fridge", "reminders", "settings"), s.keys().asSequence().toSet())
        assertEquals("2027-01-05", s.getString("today"))
        val pasta = s.getJSONArray("recipes").getJSONObject(0)
        assertEquals("rc1", pasta.getString("id"))
        assertEquals("200 g", pasta.getJSONArray("ingredients").getJSONObject(0).getString("qty"))
        assertEquals(3, pasta.getJSONArray("steps").length())
        val meal = s.getJSONArray("plan").getJSONObject(0)
        assertEquals(listOf("Creamy tomato pasta", "rc1"), listOf(meal.getString("recipe"), meal.getString("recipeId")))
        assertEquals("Bananas", s.getJSONArray("shopping").getJSONObject(0).getString("name"))
        assertEquals("fridge", s.getJSONArray("fridge").getJSONObject(0).getString("location"))
        assertTrue(s.getJSONArray("reminders").getJSONObject(0).getBoolean("done"))
        assertEquals("modern", s.getJSONObject("settings").getString("skin"))
    }
}
