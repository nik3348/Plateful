package com.eightbitstack.plateful

data class Reminder(
    val id: String,
    val title: String,
    val time: String, // "HH:MM"
    val repeat: String, // "", "daily", "weekdays", "weekly", "monthly"
    val mode: String, // "banner", "badge", "buzz", "silent"
    val dueToday: Boolean,
    val on: Boolean,
    val anchorDay: Int = -1 // ISO day-of-week (1=Mon..7=Sun) for weekly; day-of-month (1-31) for monthly; -1 = unset
)

data class FridgeItem(
    val id: String,
    val name: String,
    val qty: String,
    val expiry: String, // "YYYY-MM-DD"
    val location: String, // the id of a KitchenSection
    val low: Boolean = false
)

/** A place the user keeps food, such as a freezer or a spice rack. */
data class KitchenSection(
    val id: String,
    val name: String,
    val collapsed: Boolean = false // on the Kitchen screen, only its heading shows
)

data class ShoppingListItem(
    val id: String,
    val name: String,
    val qty: String,
    val checked: Boolean
)

data class RecipeIngredient(
    val name: String,
    val qty: String
)

data class Recipe(
    val id: String,
    val name: String,
    val ingredients: List<RecipeIngredient>,
    val steps: List<String>
)

/** An ingredient left off the shopping list because there is some in [section]. */
data class AtHome(
    val ingredient: RecipeIngredient,
    val section: KitchenSection
)

data class AddedToList(
    val added: Int,
    val atHome: List<AtHome>
)

data class MealPlanEntry(
    val id: String,
    val date: String, // "YYYY-MM-DD"
    val slot: String, // "breakfast", "lunch", "dinner"
    val recipeId: String
)

/** Short weekday name ("Mon".."Sun") for a "YYYY-MM-DD" string, computed purely
 *  (Zeller's congruence) so it needs no platform date APIs. Empty if unparseable. */
fun weekdayShort(date: String): String {
    val p = date.split("-")
    val y = p.getOrNull(0)?.toIntOrNull() ?: return ""
    var m = p.getOrNull(1)?.toIntOrNull() ?: return ""
    val d = p.getOrNull(2)?.toIntOrNull() ?: return ""
    var yy = y
    if (m < 3) { m += 12; yy -= 1 }
    val k = yy % 100
    val j = yy / 100
    val h = (d + (13 * (m + 1)) / 5 + k + k / 4 + j / 4 + 5 * j) % 7
    // Zeller h: 0=Sat,1=Sun,2=Mon,...,6=Fri
    return listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")[h]
}

/** Whether a repeating reminder falls on the given day. Monthly anchors past the
 *  end of a short month fall on its last day. */
fun isRepeatDueOn(repeat: String, anchorDay: Int, dayOfWeek: Int, dayOfMonth: Int, daysInMonth: Int): Boolean = when (repeat) {
    "daily" -> true
    "weekdays" -> dayOfWeek <= 5
    "weekly" -> anchorDay == dayOfWeek
    "monthly" -> anchorDay > 0 && dayOfMonth == minOf(anchorDay, daysInMonth)
    else -> false
}

/** Number of days in the month of a YYYY-MM-DD date. */
fun daysInMonth(date: String): Int {
    val parts = date.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: return 31
    return when (parts.getOrNull(1)?.toIntOrNull()) {
        2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }
}

data class SwipeSettings(
    // Shopping list swipe actions: "delete", "check", "edit", "none"
    val shoppingLeft: String = "edit",
    val shoppingRight: String = "check",
    // Fridge swipe actions: "consume", "restock", "nudge", "edit", "none"
    val fridgeLeft: String = "edit",
    val fridgeRight: String = "restock",
    // Reminders swipe actions: "delete", "toggle", "edit", "none"
    val remindersLeft: String = "edit",
    val remindersRight: String = "toggle"
)

data class AppSettings(
    val accent: String = "indigo",
    val darkMode: Boolean = false,
    val showFlourishes: Boolean = true,
    val backgroundPattern: String = "grid",
    val expiryNotificationsOn: Boolean = true,
    val swipe: SwipeSettings = SwipeSettings(),
    // One of the names in the app's list of skins; it falls back to "modern" for any other
    val skin: String = "modern"
)

data class PlatefulState(
    val quietHoursOn: Boolean,
    val reminders: List<Reminder>,
    val doneIds: List<String>,
    val fridge: List<FridgeItem>,
    val shoppingList: List<ShoppingListItem> = emptyList(),
    val recipes: List<Recipe> = emptyList(),
    val mealPlan: List<MealPlanEntry> = emptyList(),
    val settings: AppSettings = AppSettings(),
    // Last local mutation time (epoch millis). Reserved for future cloud sync
    // conflict resolution (last-write-wins); 0 means "never stamped".
    val updatedAt: Long = 0,
    // Date (YYYY-MM-DD) the daily rollover last ran. Empty until the first run.
    val lastRolloverDate: String = "",
    // In the user's order, and never empty
    val sections: List<KitchenSection> = DEFAULT_SECTIONS,
    // Where each item last lived: nameKey to section id. Kept after the item is used up.
    val places: Map<String, String> = emptyMap()
)
