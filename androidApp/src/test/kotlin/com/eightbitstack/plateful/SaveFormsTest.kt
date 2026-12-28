package com.eightbitstack.plateful

import kotlin.test.Test
import kotlin.test.assertEquals

/** An agent can change or delete an item while its form is open. */
class SaveFormsTest {
    private val repo = PlatefulRepository(MemoryStorage())

    @Test
    fun recipeKeepsChangesMadeWhileOpen() {
        val opened = repo.state.recipes.first()
        val newIngredients = listOf(RecipeIngredient("Pasta", "300 g"))
        repo.updateRecipe(opened.id, opened.name, newIngredients, opened.steps)
        repo.saveRecipeForm(opened, "Tomato pasta", opened.ingredients, opened.steps)
        assertEquals(opened.copy(name = "Tomato pasta", ingredients = newIngredients), repo.state.recipes.first())
    }

    @Test
    fun recipeDeletedWhileOpenIsSavedAsNew() {
        val opened = repo.state.recipes.first()
        repo.deleteRecipe(opened.id)
        repo.saveRecipeForm(opened, "Tomato pasta", opened.ingredients, opened.steps)
        assertEquals("Tomato pasta", repo.state.recipes.last().name)
        assertEquals(opened.ingredients, repo.state.recipes.last().ingredients)
    }

    @Test
    fun otherFormsKeepChangesMadeWhileOpen() {
        val item = repo.state.shoppingList.first()
        repo.updateShoppingItem(item.id, item.name, "9")
        repo.saveShoppingForm(item, "Plantains", item.qty)
        assertEquals(item.copy(name = "Plantains", qty = "9"), repo.state.shoppingList.first())

        val food = repo.state.fridge.first()
        repo.updateFridge(food.id, food.name, food.qty, "2027-01-05", "freezer")
        repo.saveFridgeForm(food, food.name, "2 cartons", food.expiry, food.location)
        assertEquals(food.copy(qty = "2 cartons", expiry = "2027-01-05", location = "freezer"), repo.state.fridge.first())

        val reminder = repo.state.reminders.first()
        repo.updateReminder(reminder.id, reminder.title, "11:00", reminder.repeat, reminder.mode)
        repo.saveReminderForm(reminder, "Drink tea", reminder.time, reminder.repeat, "buzz")
        assertEquals(reminder.copy(title = "Drink tea", time = "11:00", mode = "buzz"), repo.state.reminders.first())
    }

    @Test
    fun newItemsAreAdded() {
        repo.saveRecipeForm(null, "Dal", emptyList(), emptyList())
        repo.saveShoppingForm(null, "Limes", "3")
        repo.saveFridgeForm(null, "Peas", "1", "", "freezer")
        repo.saveReminderForm(null, "Bins", "08:00", "", "banner")
        val s = repo.state
        assertEquals(
            listOf("Dal", "Limes", "Peas", "Bins"),
            listOf(s.recipes.last().name, s.shoppingList.last().name, s.fridge.last().name, s.reminders.last().title)
        )
    }

    @Test
    fun kitchenFormSurvivesASectionDeletedMeanwhile() {
        repo.addFridge("Rice", "1 bag", "", "pantry")
        val rice = repo.state.fridge.last()
        repo.deleteSection("pantry", "freezer")
        repo.saveFridgeForm(rice, rice.name, "2 bags", rice.expiry, rice.location)
        assertEquals(rice.copy(qty = "2 bags", location = "freezer"), repo.state.fridge.last())
        repo.saveFridgeForm(null, "Lentils", "", "", "pantry")
        assertEquals("fridge", repo.state.fridge.last().location)
    }
}
