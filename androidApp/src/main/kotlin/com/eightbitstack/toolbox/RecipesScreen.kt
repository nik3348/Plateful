package com.eightbitstack.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Few enough that the widgets below stay within reach
private const val HOME_RECIPES = 5

@Composable
fun RecipesScreen(
    state: ToolboxState,
    onSaveRecipe: (opened: Recipe?, name: String, ingredients: List<RecipeIngredient>, steps: List<String>) -> Unit,
    onDeleteRecipe: (String) -> Unit,
    onSendToShoppingList: (String) -> Unit,
    onAddToMealPlan: (id: String, date: String, slot: String) -> Unit,
    onOpenSettings: () -> Unit,
    widgets: @Composable () -> Unit
) {
    var showAll by remember { mutableStateOf(false) }
    var editSheetOpen by remember { mutableStateOf(false) }
    var detailSheetOpen by remember { mutableStateOf(false) }
    var editFor by remember { mutableStateOf<Recipe?>(null) }
    var detailId by remember { mutableStateOf<String?>(null) }
    // Looked up, not kept, because the connector can change or delete it while the sheet is open
    val detail = state.recipes.firstOrNull { it.id == detailId }

    val recipes = remember(state.recipes) { state.recipes.sortedBy { it.name.lowercase() } }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Kicker(text = "${recipes.size} saved", color = ToolboxTheme.activePalette.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Recipe book",
                            fontFamily = ToolboxTheme.serif,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Medium,
                            color = ToolboxTheme.ink,
                            lineHeight = 34.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(onClickLabel = "Open settings", role = Role.Button, onClick = onOpenSettings)
                            .semantics { contentDescription = "Settings" },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("⚙", fontSize = 20.sp, color = ToolboxTheme.inkMute)
                    }
                }
            }

            if (recipes.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 40.dp)
                            .border(ToolboxTheme.stroke(1.5.dp), ToolboxTheme.line, ToolboxTheme.corner(14.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No recipes yet. Tap + to save your first one.",
                            color = ToolboxTheme.inkMute,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                items(
                    items = if (showAll) recipes else recipes.take(HOME_RECIPES),
                    key = { it.id }
                ) { recipe ->
                    Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                        RecipeCard(
                            recipe = recipe,
                            onOpen = {
                                detailId = recipe.id
                                detailSheetOpen = true
                            }
                        )
                    }
                }
            }
            if (recipes.size > HOME_RECIPES) {
                item {
                    ChunkyButton(
                        onClick = { showAll = !showAll },
                        text = if (showAll) "Show fewer" else "Show all ${recipes.size}",
                        variant = "ghost",
                        size = "sm"
                    )
                }
            }
            item { Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) { widgets() } }
        }

        AddButton(
            text = "Add",
            onClick = {
                editFor = null
                editSheetOpen = true
            }
        )

        // Detail Sheet
        Sheet(
            open = detailSheetOpen && detail != null,
            onClose = { detailSheetOpen = false },
            title = detail?.name
        ) {
            if (detail != null) {
                RecipeDetail(detail) {
                RecipeActions(
                    onEdit = {
                        editFor = detail
                        detailSheetOpen = false
                        editSheetOpen = true
                    },
                    onDelete = {
                        onDeleteRecipe(detail.id)
                        detailSheetOpen = false
                        detailId = null
                    },
                    onSendToShoppingList = {
                        onSendToShoppingList(detail.id)
                        detailSheetOpen = false
                    },
                    onAddToMealPlan = { date, slot ->
                        onAddToMealPlan(detail.id, date, slot)
                        detailSheetOpen = false
                    }
                )
                }
            }
        }

        // Add / Edit Sheet
        Sheet(
            open = editSheetOpen,
            onClose = { editSheetOpen = false },
            title = if (editFor != null) "Edit recipe" else "New recipe"
        ) {
            RecipeForm(
                initial = editFor,
                onSave = { name, ingredients, steps ->
                    onSaveRecipe(editFor, name, ingredients, steps)
                    editSheetOpen = false
                    editFor = null
                    detailId = null
                }
            )
        }
    }
}

@Composable
fun RecipeCard(
    recipe: Recipe,
    onOpen: () -> Unit
) {
    Card(onClick = onOpen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recipe.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ToolboxTheme.ink,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(text = plural(recipe.ingredients.size, "ingredient"))
                    if (recipe.steps.isNotEmpty()) Tag(text = plural(recipe.steps.size, "step"))
                }
            }
            Text(
                text = "→",
                fontFamily = ToolboxTheme.mono,
                fontSize = 12.sp,
                color = ToolboxTheme.inkMute,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@Composable
fun RecipeDetail(recipe: Recipe, actions: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            Kicker(text = "Ingredients", color = ToolboxTheme.inkMute)
            Spacer(modifier = Modifier.height(8.dp))
            if (LocalSkin.current.style == SkinStyle.JARS) JarShelves(recipe.ingredients) else IngredientLines(recipe.ingredients)

            if (recipe.steps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Kicker(text = "Steps", color = ToolboxTheme.inkMute)
                Spacer(modifier = Modifier.height(8.dp))
            }
            recipe.steps.forEachIndexed { index, step ->
                Row(modifier = Modifier.padding(bottom = 12.dp)) {
                    Text(
                        text = "${index + 1}".padStart(2, '0'),
                        fontFamily = ToolboxTheme.mono,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ToolboxTheme.activePalette.primary,
                        modifier = Modifier.padding(end = 10.dp, top = 2.dp)
                    )
                    Text(
                        text = step,
                        fontSize = 14.sp,
                        color = ToolboxTheme.inkSoft,
                        lineHeight = 20.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        actions()
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun IngredientLines(ingredients: List<RecipeIngredient>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ToolboxTheme.corner(12.dp))
            .background(ToolboxTheme.bgSubtle)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        ingredients.forEachIndexed { index, ing ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "•",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ToolboxTheme.inkMute,
                        modifier = Modifier.width(18.dp)
                    )
                    Text(
                        text = ing.name,
                        fontSize = 14.sp,
                        color = ToolboxTheme.ink
                    )
                }
                Text(
                    text = ing.qty,
                    fontFamily = ToolboxTheme.mono,
                    fontSize = 12.sp,
                    color = ToolboxTheme.inkMute,
                    letterSpacing = ToolboxTheme.tracking(0.5.sp)
                )
            }
            if (index != ingredients.lastIndex) {
                Rule()
            }
        }
    }
}

/** Labelled jars, three to a shelf. Jars on a shelf grow together to fit the longest label. */
@Composable
private fun JarShelves(ingredients: List<RecipeIngredient>) {
    val wood = if (LocalDarkMode.current) Color(0xFF7A5E3E) else Color(0xFF8A6A45)
    val glass = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 12.dp, bottomEnd = 12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ingredients.chunked(3).forEach { shelf ->
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    shelf.forEach { ingredient ->
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {},
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(modifier = Modifier.fillMaxWidth(0.8f).height(9.dp).background(wood, RoundedCornerShape(3.dp)))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .heightIn(min = 76.dp)
                                    .background(ToolboxTheme.bg, glass)
                                    .border(1.5.dp, ToolboxTheme.outline, glass)
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = ingredient.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ToolboxTheme.ink,
                                    textAlign = TextAlign.Center
                                )
                                if (ingredient.qty.isNotEmpty()) {
                                    Text(text = ingredient.qty, fontSize = 12.sp, color = ToolboxTheme.inkMute, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                    repeat(3 - shelf.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
                Box(modifier = Modifier.fillMaxWidth().height(6.dp).background(wood))
            }
        }
    }
}

@Composable
private fun RecipeActions(
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSendToShoppingList: () -> Unit,
    onAddToMealPlan: (date: String, slot: String) -> Unit
) {
    var planning by remember { mutableStateOf(false) }

    Column {
        if (planning) {
            AddToPlanPanel(onAddToMealPlan = onAddToMealPlan, onCancel = { planning = false })
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ChunkyButton(onClick = onSendToShoppingList, text = "Add to list", modifier = Modifier.weight(1f))
                ChunkyButton(onClick = { planning = true }, text = "Plan", variant = "outline", modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                ChunkyButton(onClick = onEdit, text = "Edit", variant = "ghost")
                ChunkyButton(onClick = onDelete, text = "Delete", variant = "danger")
            }
        }
    }
}

// Compact "plan this recipe onto a day + slot" picker shown inside the recipe detail.
@Composable
fun AddToPlanPanel(onAddToMealPlan: (date: String, slot: String) -> Unit, onCancel: () -> Unit) {
    val days = remember { (0 until 7).map { it to DateUtils.getTodayPlusDays(it) } }
    var selectedDate by remember { mutableStateOf(days.first().second) }
    var selectedSlot by remember { mutableStateOf(MEAL_SLOTS.last().first) } // default dinner

    Kicker(text = "Add to meal plan", color = ToolboxTheme.inkMute)
    Spacer(modifier = Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            days.forEach { (index, date) ->
                val label = when (index) {
                    0 -> "Today"
                    1 -> "Tomorrow"
                    else -> weekdayShort(date)
                }
                FilterChip(
                    active = selectedDate == date,
                    onClick = { selectedDate = date },
                    text = label
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MEAL_SLOTS.forEach { (slotId, slotLabel) ->
                FilterChip(
                    active = selectedSlot == slotId,
                    onClick = { selectedSlot = slotId },
                    text = slotLabel
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ChunkyButton(onClick = onCancel, text = "Cancel", variant = "outline", modifier = Modifier.weight(1f))
            ChunkyButton(
                onClick = { onAddToMealPlan(selectedDate, selectedSlot) },
                text = "Add to plan",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Whether the form differs from what is saved. Empty rows do not count. */
fun recipeChanged(initial: Recipe?, name: String, ingredients: List<RecipeIngredient>, steps: List<String>) =
    name != (initial?.name ?: "") ||
        ingredients.filter { it.name.isNotBlank() || it.qty.isNotBlank() } != (initial?.ingredients ?: emptyList<RecipeIngredient>()) ||
        steps.filter { it.isNotBlank() } != (initial?.steps ?: emptyList<String>())

@Composable
fun RecipeForm(
    initial: Recipe?,
    onSave: (name: String, ingredients: List<RecipeIngredient>, steps: List<String>) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    val ingredients = remember(initial) {
        mutableStateListOf<RecipeIngredient>().apply {
            if (initial != null) {
                addAll(initial.ingredients)
            } else {
                add(RecipeIngredient("", ""))
            }
        }
    }
    val steps = remember(initial) {
        mutableStateListOf<String>().apply {
            if (initial != null) {
                addAll(initial.steps)
            } else {
                add("")
            }
        }
    }

    // The row that was just added, so typing can carry on there
    var newIngredient by remember { mutableStateOf(-1) }
    var newStep by remember { mutableStateOf(-1) }
    val focus = LocalFocusManager.current
    fun addIngredient() {
        ingredients.add(RecipeIngredient("", ""))
        newIngredient = ingredients.lastIndex
    }
    fun addStep() {
        steps.add("")
        newStep = steps.lastIndex
    }
    val next = KeyboardOptions(imeAction = ImeAction.Next)

    val sheet = LocalSheetGuard.current
    val changed = recipeChanged(initial, name, ingredients, steps) // read here, not in SideEffect, so edits are tracked
    SideEffect { sheet.changed = changed }

    val canSave = name.trim().isNotEmpty() && ingredients.any { it.name.trim().isNotEmpty() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            Field(label = "Name") {
                TextInput(
                    value = name,
                    onChange = { name = it },
                    placeholder = "Garlic pasta",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    autoFocus = true
                )
            }

            Field(label = "Ingredients") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ingredients.forEachIndexed { index, ingredient ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextInput(
                                value = ingredient.name,
                                onChange = { ingredients[index] = ingredient.copy(name = it) },
                                placeholder = "Spaghetti",
                                keyboardOptions = next,
                                autoFocus = index == newIngredient,
                                modifier = Modifier.weight(1.6f)
                            )
                            TextInput(
                                value = ingredient.qty,
                                onChange = { ingredients[index] = ingredient.copy(qty = it) },
                                placeholder = "200 g",
                                keyboardOptions = next,
                                keyboardActions = KeyboardActions(onNext = {
                                    // An empty last row means done: move on to the steps
                                    if (index == ingredients.lastIndex && ingredient.name.isNotBlank()) addIngredient()
                                    else focus.moveFocus(FocusDirection.Next)
                                }),
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable(onClickLabel = "Remove") {
                                        if (ingredients.size > 1) {
                                            ingredients.removeAt(index)
                                        } else {
                                            ingredients[0] = RecipeIngredient("", "")
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✕", fontSize = 14.sp, color = ToolboxTheme.inkMute)
                            }
                        }
                    }
                    ChunkyButton(
                        onClick = { addIngredient() },
                        text = "+ Ingredient",
                        variant = "ghost",
                        size = "sm"
                    )
                }
            }

            Field(label = "Steps") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.forEachIndexed { index, step ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${index + 1}".padStart(2, '0'),
                                fontFamily = ToolboxTheme.mono,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = ToolboxTheme.activePalette.primary
                            )
                            TextInput(
                                value = step,
                                onChange = { steps[index] = it },
                                placeholder = "Boil the pasta",
                                singleLine = false,
                                keyboardOptions = next,
                                keyboardActions = KeyboardActions(onNext = {
                                    if (index != steps.lastIndex) focus.moveFocus(FocusDirection.Next)
                                    else if (step.isNotBlank()) addStep()
                                    else focus.clearFocus()
                                }),
                                autoFocus = index == newStep,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable(onClickLabel = "Remove") {
                                        if (steps.size > 1) steps.removeAt(index) else steps[0] = ""
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✕", fontSize = 14.sp, color = ToolboxTheme.inkMute)
                            }
                        }
                    }
                    ChunkyButton(
                        onClick = { addStep() },
                        text = "+ Step",
                        variant = "ghost",
                        size = "sm"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ChunkyButton(onClick = { sheet.close() }, text = "Cancel", variant = "outline", modifier = Modifier.weight(1f))
            ChunkyButton(
                onClick = {
                    val cleanIngredients = ingredients
                        .filter { it.name.trim().isNotEmpty() }
                        .map { RecipeIngredient(it.name.trim(), it.qty.trim()) }
                    val cleanSteps = steps.map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(name.trim(), cleanIngredients, cleanSteps)
                },
                text = "Save",
                modifier = Modifier.weight(1f),
                enabled = canSave
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
