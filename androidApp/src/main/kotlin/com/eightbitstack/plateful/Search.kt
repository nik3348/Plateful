package com.eightbitstack.plateful

import java.text.Normalizer

enum class Feature(val label: String) {
    RECIPES("Recipes"),
    PLAN("Meal plan"),
    SHOPPING("Shopping"),
    FRIDGE("Kitchen"),
    REMINDERS("Reminders"),
    SETTINGS("Settings")
}

enum class ActionId {
    NEW_RECIPE, OPEN_PLAN, OPEN_CALENDAR, PLAN_TO_LIST, NEW_SHOPPING, CLEAR_TICKED, PUT_AWAY,
    NEW_FRIDGE, NEW_REMINDER, QUIET_HOURS, DARK_MODE, OPEN_SETTINGS
}

/** Something the app can do. [words] are other ways to ask for it. */
data class AppAction(val id: ActionId, val feature: Feature, val label: String, val words: String = "")

data class SearchItem(val id: String, val title: String, val detail: String)

data class SearchGroup(val feature: Feature, val items: List<SearchItem>, val actions: List<AppAction>)

private fun appActions(state: PlatefulState): List<AppAction> = buildList {
    fun turn(on: Boolean) = if (on) "Turn off" else "Turn on"
    add(AppAction(ActionId.NEW_RECIPE, Feature.RECIPES, "Add a recipe", "new create"))
    add(AppAction(ActionId.OPEN_PLAN, Feature.PLAN, "Plan the next 7 days", "meal planner week"))
    add(AppAction(ActionId.OPEN_CALENDAR, Feature.PLAN, "Open the calendar", "month date"))
    add(AppAction(ActionId.PLAN_TO_LIST, Feature.PLAN, "Add planned meals to shopping list", "week ingredients"))
    add(AppAction(ActionId.NEW_SHOPPING, Feature.SHOPPING, "Add to shopping list", "new buy item"))
    if (state.shoppingList.any { it.checked }) {
        add(AppAction(ActionId.PUT_AWAY, Feature.SHOPPING, "Put away ticked items", "checked bought move fridge kitchen"))
        add(AppAction(ActionId.CLEAR_TICKED, Feature.SHOPPING, "Clear ticked items", "checked delete remove"))
    }
    add(AppAction(ActionId.NEW_FRIDGE, Feature.FRIDGE, "Add to kitchen", "new item food fridge freezer pantry spice"))
    add(AppAction(ActionId.NEW_REMINDER, Feature.REMINDERS, "Add a reminder", "new nudge"))
    add(AppAction(ActionId.QUIET_HOURS, Feature.REMINDERS, "${turn(state.quietHoursOn)} quiet hours", "silent night"))
    add(AppAction(ActionId.DARK_MODE, Feature.SETTINGS, "${turn(state.settings.darkMode)} dark mode", "light theme night"))
    add(AppAction(ActionId.OPEN_SETTINGS, Feature.SETTINGS, "Open settings", "skin look theme swipe reset"))
}

private val accents = Regex("\\p{Mn}+")
private val spaces = Regex("\\s+")

private fun plain(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(accents, "").lowercase()

/** What matches [query], grouped by feature. With nothing typed, every action and no items. */
fun search(state: PlatefulState, query: String, today: String): List<SearchGroup> {
    val words = plain(query).trim().split(spaces).filter { it.isNotEmpty() }
    fun matches(text: String) = plain(text).let { plainText -> words.all { it in plainText } }

    // Actions and kitchen sections match on the start of a word, so a letter or two does not list them all
    fun startsWords(text: String) = plain(text).split(spaces).let { all -> words.all { word -> all.any { it.startsWith(word) } } }
    val actions = appActions(state).filter { startsWords("${it.label} ${it.words}") }

    fun itemsOf(feature: Feature): List<SearchItem> = when (feature) {
        Feature.RECIPES -> state.recipes.sortedBy { it.name.lowercase() }.mapNotNull { recipe ->
            if (matches(recipe.name)) return@mapNotNull SearchItem(recipe.id, recipe.name, plural(recipe.ingredients.size, "ingredient"))
            if (!matches((recipe.ingredients.map { it.name } + recipe.name).joinToString("\n"))) return@mapNotNull null
            val used = recipe.ingredients.filter { ingredient -> words.any { it in plain(ingredient.name) } }
            SearchItem(recipe.id, recipe.name, "uses ${used.joinToString(", ") { it.name }}")
        }
        Feature.PLAN -> state.mealPlan.filter { it.date >= today }
            .sortedWith(compareBy({ it.date }, { meal -> MEAL_SLOTS.indexOfFirst { it.first == meal.slot } }))
            .mapNotNull { meal ->
                val recipe = state.recipes.firstOrNull { it.id == meal.recipeId } ?: return@mapNotNull null
                val slot = MEAL_SLOTS.firstOrNull { it.first == meal.slot }?.second ?: meal.slot
                SearchItem(meal.id, recipe.name, "$slot · ${dayLabel(meal.date, today)}").takeIf { matches(recipe.name) }
            }
        Feature.SHOPPING -> state.shoppingList.filter { matches(it.name) }
            .map { SearchItem(it.id, it.name, if (it.checked) "${it.qty} · ticked off" else it.qty) }
        Feature.FRIDGE -> state.fridge.filter { matches(it.name) || startsWords(state.sectionOf(it).name) }.map { item ->
            val bestBefore = bestBeforeLabel(item.expiry, daysBetween(today, item.expiry))
            SearchItem(item.id, item.name, listOfNotNull(item.qty.ifEmpty { null }, state.sectionOf(item).name, bestBefore).joinToString(" · "))
        }
        Feature.REMINDERS -> state.reminders.filter { matches(it.title) }
            .map { SearchItem(it.id, it.title, if (it.on) format12hTime(it.time) else "${format12hTime(it.time)} · off") }
        Feature.SETTINGS -> emptyList()
    }

    return Feature.entries.map { feature ->
        SearchGroup(feature, if (words.isEmpty()) emptyList() else itemsOf(feature), actions.filter { it.feature == feature })
    }.filter { it.items.isNotEmpty() || it.actions.isNotEmpty() }
}
