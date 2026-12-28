package com.eightbitstack.plateful

// The connector can change an item while its form is open. So a form saves only the fields the
// user changed since opening it, and an item deleted meanwhile is saved as a new one.

private fun <T> merge(opened: T, typed: T, current: T) = if (typed == opened) current else typed

fun PlatefulRepository.saveRecipeForm(opened: Recipe?, name: String, ingredients: List<RecipeIngredient>, steps: List<String>) {
    val current = state.recipes.firstOrNull { it.id == opened?.id }
    if (opened == null || current == null) return addRecipe(name, ingredients, steps)
    updateRecipe(
        current.id,
        merge(opened.name, name, current.name),
        merge(opened.ingredients, ingredients, current.ingredients),
        merge(opened.steps, steps, current.steps)
    )
}

fun PlatefulRepository.saveShoppingForm(opened: ShoppingListItem?, name: String, qty: String) {
    val current = state.shoppingList.firstOrNull { it.id == opened?.id }
    if (opened == null || current == null) return addShoppingItem(name, qty)
    updateShoppingItem(current.id, merge(opened.name, name, current.name), merge(opened.qty, qty, current.qty))
}

fun PlatefulRepository.saveFridgeForm(opened: FridgeItem?, name: String, qty: String, expiry: String, location: String) {
    val current = state.fridge.firstOrNull { it.id == opened?.id }
    if (opened == null || current == null) return addFridge(name, qty, expiry, location)
    updateFridge(
        current.id,
        merge(opened.name, name, current.name),
        merge(opened.qty, qty, current.qty),
        merge(opened.expiry, expiry, current.expiry),
        merge(opened.location, location, current.location)
    )
}

fun PlatefulRepository.saveReminderForm(opened: Reminder?, title: String, time: String, repeat: String, mode: String) {
    val current = state.reminders.firstOrNull { it.id == opened?.id }
    if (opened == null || current == null) return addReminder(title, time, repeat, mode)
    updateReminder(
        current.id,
        merge(opened.title, title, current.title),
        merge(opened.time, time, current.time),
        merge(opened.repeat, repeat, current.repeat),
        merge(opened.mode, mode, current.mode)
    )
}
