package com.eightbitstack.plateful

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException

// The changes an agent can make through the connector. The fields are listed in
// CLAUDE.md.

private class Refused(message: String) : Exception(message)

private fun refuse(message: String): Nothing = throw Refused(message)

/** Checks the whole command, then applies it: a refused one changes nothing.
 *  Returns "ok: ..." or "error: ...". */
internal fun applyCommand(repo: PlatefulRepository, command: JSONObject): String = try {
    "ok: " + when (val action = command.oneOf("do", listOf("add", "edit", "delete", "plan", "unplan", "to-list", "settings"))) {
        "add", "edit", "delete" -> changeItem(repo, action, command)
        "plan" -> plan(repo, command)
        "unplan" -> unplan(repo, command)
        "to-list" -> toList(repo, command)
        "settings" -> changeSettings(repo, command)
        else -> refuse("do is missing")
    }
} catch (e: Refused) {
    "error: ${e.message}"
}

/** Everything in the app, under the same field names the commands use. */
internal fun snapshot(state: PlatefulState, today: String): JSONObject = JSONObject()
    .put("today", today)
    .put("recipes", state.recipes.toJson { it.toJson() })
    .put("plan", state.mealPlan.toJson { it.toJson(state) })
    .put("shopping", state.shoppingList.toJson { it.toJson() })
    .put("sections", state.sections.toJson { it.toJson() })
    .put("fridge", state.fridge.toJson { it.toJson(state) })
    .put("reminders", state.reminders.toJson { it.toJson(state) })
    .put(
        "settings", JSONObject()
            .put("skin", state.settings.skin)
            .put("darkMode", state.settings.darkMode)
            .put("accent", state.settings.accent)
            .put("pattern", state.settings.backgroundPattern)
            .put("quietHours", state.quietHoursOn)
            .put("expiryNotifications", state.settings.expiryNotificationsOn)
    )

// --- Items ---

private val itemFields = mapOf(
    "recipe" to listOf("name", "ingredients", "steps"),
    "shopping" to listOf("name", "qty", "checked"),
    "fridge" to listOf("name", "qty", "expiry", "location", "low"),
    "section" to listOf("name", "position"),
    "reminder" to listOf("name", "time", "repeat", "day", "mode", "on", "done")
)
private val editOnly = listOf("checked", "on", "done", "position")

private fun changeItem(repo: PlatefulRepository, action: String, c: JSONObject): String {
    val type = c.oneOf("type", itemFields.keys) ?: refuse("type is missing")
    val fields = itemFields.getValue(type)
    c.allowOnly(
        listOf("do", "type") + when (action) {
            "add" -> fields - editOnly
            "edit" -> fields + "match"
            else -> if (type == "section") listOf("match", "moveTo") else listOf("match")
        }
    )
    if (action == "edit" && fields.none { c.has(it) }) refuse("nothing to change")
    return when (type) {
        "recipe" -> changeRecipe(repo, action, c)
        "shopping" -> changeShopping(repo, action, c)
        "fridge" -> changeFridge(repo, action, c)
        "section" -> changeSection(repo, action, c)
        else -> changeReminder(repo, action, c)
    }
}

private fun changeRecipe(repo: PlatefulRepository, action: String, c: JSONObject): String {
    val name = c.name(required = action == "add")
    val ingredients = c.ingredients()
    val steps = c.steps()
    if (action == "add") {
        val existing = repo.state.recipes.firstOrNull { it.name.trim().equals(name, ignoreCase = true) }
        if (existing != null) refuse("there is already a recipe called ${existing.name} (${existing.id}); edit it instead")
        repo.addRecipe(name!!, ingredients.orEmpty(), steps.orEmpty())
        return "added ${repo.state.recipes.last().toJson()}"
    }
    val old = findRecipe(repo, c, "match")
    if (action == "delete") {
        val meals = repo.state.mealPlan.filter { it.recipeId == old.id }.toJson { it.toJson(repo.state) }
        repo.deleteRecipe(old.id)
        return "deleted ${old.toJson()}" + if (meals.length() > 0) " and its planned meals $meals" else ""
    }
    repo.updateRecipe(old.id, name ?: old.name, ingredients ?: old.ingredients, steps ?: old.steps)
    return "changed to ${repo.state.recipes.first { it.id == old.id }.toJson()}"
}

private fun changeShopping(repo: PlatefulRepository, action: String, c: JSONObject): String {
    val name = c.name(required = action == "add")
    val qty = c.text("qty")
    val checked = c.flag("checked")
    if (action == "add") {
        repo.addShoppingItem(name!!, qty.orEmpty())
        // It may have topped up an item already on the list
        val item = repo.state.shoppingList.last { !it.checked && it.name.trim().equals(name, ignoreCase = true) }
        return "on the list: ${item.toJson()}"
    }
    val old = find(repo.state.shoppingList, c, "match", { it.id }, { it.name })
    if (action == "delete") {
        repo.deleteShoppingItem(old.id)
        return "deleted ${old.toJson()}"
    }
    if (name != null || qty != null) repo.updateShoppingItem(old.id, name ?: old.name, qty ?: old.qty)
    if (checked != null && checked != old.checked) repo.toggleShoppingItem(old.id)
    return "changed to ${repo.state.shoppingList.first { it.id == old.id }.toJson()}"
}

private fun changeFridge(repo: PlatefulRepository, action: String, c: JSONObject): String {
    val name = c.name(required = action == "add")
    val qty = c.text("qty")
    val expiry = if (c.text("expiry") == "") "" else c.date("expiry")
    val location = if (c.has("location")) findSection(repo, c, "location").id else null
    val low = c.flag("low")
    if (action == "add") {
        repo.addFridge(name!!, qty.orEmpty(), expiry.orEmpty(), location ?: repo.state.sections.first().id)
        if (low == true) repo.setLow(repo.state.fridge.last().id, true)
        return "added ${repo.state.fridge.last().toJson(repo.state)}"
    }
    val old = find(repo.state.fridge, c, "match", { it.id }, { it.name })
    if (action == "delete") {
        repo.consumeFridge(old.id)
        return "deleted ${old.toJson(repo.state)}"
    }
    repo.updateFridge(old.id, name ?: old.name, qty ?: old.qty, expiry ?: old.expiry, location ?: old.location)
    if (low != null && low != old.low) repo.setLow(old.id, low)
    return "changed to ${repo.state.fridge.first { it.id == old.id }.toJson(repo.state)}"
}

private fun changeSection(repo: PlatefulRepository, action: String, c: JSONObject): String {
    val sections = repo.state.sections
    val name = c.name(required = action == "add")
    if (action == "add") {
        if (!repo.addSection(name!!)) refuse("there is already a section called $name")
        return "added ${repo.state.sections.last().toJson()}"
    }
    val old = findSection(repo, c, "match")
    if (action == "delete") {
        val moveTo = if (c.has("moveTo")) findSection(repo, c, "moveTo") else null
        val items = repo.state.itemsIn(old.id)
        if (sections.size == 1) refuse("the last section cannot be deleted")
        if (moveTo == old) refuse("moveTo must be another section")
        if (moveTo == null && items.isNotEmpty()) refuse("${old.name} holds ${plural(items.size, "item")}, say where they go with moveTo")
        repo.deleteSection(old.id, moveTo?.id)
        return "deleted ${old.toJson()}" + if (moveTo != null) " and moved ${plural(items.size, "item")} to ${moveTo.name}" else ""
    }
    val position = if (c.has("position")) c.get("position") as? Int ?: 0 else null
    if (position != null && position !in 1..sections.size) refuse("position must be a whole number from 1 to ${sections.size}")
    if (name != null && !repo.renameSection(old.id, name)) refuse("there is already a section called $name")
    if (position != null) repo.moveSection(old.id, position - 1)
    return "changed, the sections are now ${repo.state.sections.joinToString { it.name }}"
}

private fun changeReminder(repo: PlatefulRepository, action: String, c: JSONObject): String {
    val name = c.name(required = action == "add")
    val time = c.text("time")
    if (time != null && !Regex("([01]\\d|2[0-3]):[0-5]\\d").matches(time)) refuse("time must be HH:MM")
    val repeat = c.oneOf("repeat", listOf("", "daily", "weekdays", "weekly", "monthly"))
    val mode = c.oneOf("mode", listOf("banner", "badge", "buzz", "silent"))
    val on = c.flag("on")
    val done = c.flag("done")
    if (action == "add") {
        val day = c.repeatDay(repeat.orEmpty())
        repo.addReminder(name!!, time ?: refuse("time is missing"), repeat.orEmpty(), mode ?: "banner")
        if (day != null) repo.setRepeatDay(repo.state.reminders.last().id, day)
        return "added ${repo.state.reminders.last().toJson(repo.state)}"
    }
    val old = find(repo.state.reminders, c, "match", { it.id }, { it.title })
    val before = old.toJson(repo.state)
    if (action == "delete") {
        repo.deleteReminder(old.id)
        return "deleted $before"
    }
    val day = c.repeatDay(repeat ?: old.repeat)
    if (listOf(name, time, repeat, mode).any { it != null }) {
        repo.updateReminder(old.id, name ?: old.title, time ?: old.time, repeat ?: old.repeat, mode ?: old.mode)
    }
    if (day != null) repo.setRepeatDay(old.id, day)
    if (on != null) repo.setOn(old.id, on)
    if (done != null && done != (old.id in repo.state.doneIds)) repo.toggleDone(old.id)
    return "changed to ${repo.state.reminders.first { it.id == old.id }.toJson(repo.state)}"
}

private val weekdays = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

/** The day a weekly or monthly reminder falls on, as the app stores it. */
private fun JSONObject.repeatDay(repeat: String): Int? {
    if (!has("day")) return null
    return when (repeat) {
        "weekly" -> (get("day") as? String)?.let { weekdays.indexOf(it) + 1 }?.takeIf { it > 0 }
            ?: refuse("day must be one of: ${weekdays.joinToString()}")
        "monthly" -> (get("day") as? Int)?.takeIf { it in 1..31 } ?: refuse("day must be a number from 1 to 31")
        else -> refuse("day is only for weekly and monthly")
    }
}

// --- Plan, list and settings ---

private val slots = listOf("breakfast", "lunch", "dinner")

private fun plan(repo: PlatefulRepository, c: JSONObject): String {
    c.allowOnly(listOf("do", "recipe", "date", "slot"))
    val recipe = findRecipe(repo, c, "recipe")
    val date = c.date("date") ?: refuse("date is missing")
    val slot = c.oneOf("slot", slots) ?: refuse("slot is missing")
    repo.setMealSlot(date, slot, recipe.id)
    return "planned ${recipe.name} for $slot on $date"
}

private fun unplan(repo: PlatefulRepository, c: JSONObject): String {
    c.allowOnly(listOf("do", "date", "slot"))
    val date = c.date("date") ?: refuse("date is missing")
    val slot = c.oneOf("slot", slots) ?: refuse("slot is missing")
    val meal = repo.state.mealPlan.firstOrNull { it.date == date && it.slot == slot }
        ?: refuse("nothing is planned for $slot on $date")
    val removed = meal.toJson(repo.state)
    repo.clearMealSlot(date, slot)
    return "removed $removed"
}

private fun toList(repo: PlatefulRepository, c: JSONObject): String {
    c.allowOnly(listOf("do", "recipe", "days", "all"))
    val all = c.flag("all") == true
    if (c.has("recipe") == c.has("days")) refuse("give either recipe or days")
    if (c.has("recipe")) return addedAnswer(repo.sendRecipeToShoppingList(findRecipe(repo, c, "recipe").id, all))
    val days = c.get("days") as? Int
    if (days == null || days !in 1..31) refuse("days must be a whole number from 1 to 31")
    return addedAnswer(repo.sendPlannedMealsToShoppingList(days, all))
}

private fun addedAnswer(result: AddedToList): String {
    val message = addedToListMessage(result.added, result.atHome.size)
    if (result.atHome.isEmpty()) return message
    return "$message. Left off, at home: ${result.atHome.joinToString { "${it.ingredient.name} (${it.section.name})" }}"
}

private fun changeSettings(repo: PlatefulRepository, c: JSONObject): String {
    c.allowOnly(listOf("do", "skin", "darkMode", "accent", "pattern", "quietHours", "expiryNotifications"))
    if (c.length() == 1) refuse("nothing to change")
    val skin = c.oneOf("skin", Skins.keys)
    val darkMode = c.flag("darkMode")
    val accent = c.oneOf("accent", BrandPalettes.keys)
    val pattern = c.oneOf("pattern", listOf("grid", "plain", "dots"))
    val quietHours = c.flag("quietHours")
    val expiryNotifications = c.flag("expiryNotifications")
    skin?.let(repo::setSkin)
    darkMode?.let(repo::setDarkMode)
    accent?.let(repo::setAccent)
    pattern?.let(repo::setBackgroundPattern)
    quietHours?.let(repo::setQuiet)
    expiryNotifications?.let(repo::setExpiryNotifications)
    return "settings changed"
}

// --- Finding things ---

private fun findRecipe(repo: PlatefulRepository, c: JSONObject, key: String) =
    find(repo.state.recipes, c, key, { it.id }, { it.name })

/** Names win here: the id "fridge" outlives renaming that section, and another may take its name. */
private fun findSection(repo: PlatefulRepository, c: JSONObject, key: String): KitchenSection {
    val wanted = c.text(key)
    return repo.state.sections.firstOrNull { it.name.equals(wanted, ignoreCase = true) }
        ?: find(repo.state.sections, c, key, { it.id }, { it.name })
}

/** By id, or by exact name ignoring case. Anything less certain is refused, with candidates. */
private fun <T> find(items: List<T>, c: JSONObject, key: String, id: (T) -> String, name: (T) -> String): T {
    val wanted = c.text(key)?.ifEmpty { null } ?: refuse("$key is missing")
    items.firstOrNull { id(it) == wanted }?.let { return it }
    val matches = items.filter { name(it).trim().equals(wanted, ignoreCase = true) }
    if (matches.size == 1) return matches.single()
    fun list(found: List<T>) = found.joinToString { "${name(it)} (${id(it)})" }
    if (matches.size > 1) refuse("several are called $wanted, use an id: ${list(matches)}")
    val close = items.filter { name(it).contains(wanted, ignoreCase = true) }.ifEmpty { items }
    refuse("nothing is called $wanted. There is: ${list(close)}")
}

// --- Reading fields: null when absent, refused when wrong ---

private fun JSONObject.allowOnly(allowed: List<String>) {
    keys().forEach { if (it !in allowed) refuse("unknown field $it, use ${allowed.joinToString()}") }
}

private fun JSONObject.text(key: String): String? {
    if (!has(key)) return null
    return when (val value = get(key)) {
        is String -> value.trim()
        is Number -> value.toString() // a quantity written as 3
        else -> refuse("$key must be text")
    }
}

private fun JSONObject.name(required: Boolean): String? {
    val name = text("name")
    if (name == "" || (required && name == null)) refuse("name is empty")
    return name
}

private fun JSONObject.flag(key: String): Boolean? {
    if (!has(key)) return null
    return get(key) as? Boolean ?: refuse("$key must be true or false")
}

private fun JSONObject.oneOf(key: String, allowed: Collection<String>): String? {
    val value = text(key) ?: return null
    if (value !in allowed) refuse("$key must be one of: ${allowed.joinToString { it.ifEmpty { "\"\"" } }}")
    return value
}

private fun JSONObject.date(key: String): String? {
    val value = text(key) ?: return null
    try {
        LocalDate.parse(value)
    } catch (e: DateTimeParseException) {
        refuse("$key must be a real date, YYYY-MM-DD")
    }
    return value
}

private fun JSONObject.list(key: String): List<Any>? {
    if (!has(key)) return null
    val array = get(key) as? JSONArray ?: refuse("$key must be a list")
    return (0 until array.length()).map { array.get(it) }
}

private fun JSONObject.ingredients(): List<RecipeIngredient>? = list("ingredients")?.map {
    if (it !is JSONObject) refuse("each ingredient needs a name and a qty")
    it.allowOnly(listOf("name", "qty"))
    RecipeIngredient(it.name(required = true)!!, it.text("qty").orEmpty())
}

private fun JSONObject.steps(): List<String>? = list("steps")?.map {
    (it as? String)?.trim()?.ifEmpty { null } ?: refuse("each step must be text")
}

// --- Writing items ---

private fun <T> List<T>.toJson(item: (T) -> JSONObject) = JSONArray(map(item))

private fun Recipe.toJson() = JSONObject()
    .put("id", id)
    .put("name", name)
    .put("ingredients", ingredients.toJson { JSONObject().put("name", it.name).put("qty", it.qty) })
    .put("steps", JSONArray(steps))

private fun MealPlanEntry.toJson(state: PlatefulState) = JSONObject()
    .put("date", date)
    .put("slot", slot)
    .put("recipe", state.recipes.firstOrNull { it.id == recipeId }?.name.orEmpty())
    .put("recipeId", recipeId)

private fun ShoppingListItem.toJson() = JSONObject().put("id", id).put("name", name).put("qty", qty).put("checked", checked)

private fun KitchenSection.toJson() = JSONObject().put("id", id).put("name", name)

private fun FridgeItem.toJson(state: PlatefulState) = JSONObject()
    .put("id", id)
    .put("name", name)
    .put("qty", qty)
    .put("expiry", expiry)
    .put("location", state.sectionOf(this).name)
    .put("low", low)

private fun Reminder.toJson(state: PlatefulState) = JSONObject()
    .put("id", id)
    .put("name", title)
    .put("time", time)
    .put("repeat", repeat)
    // Putting null leaves the field out
    .put("day", if (repeat == "weekly") weekdays.getOrNull(anchorDay - 1) else anchorDay.takeIf { repeat == "monthly" && it > 0 })
    .put("mode", mode)
    .put("on", on)
    .put("done", id in state.doneIds)
