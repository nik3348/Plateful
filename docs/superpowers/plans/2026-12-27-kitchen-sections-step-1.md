# Kitchen Sections, Step 1: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Turn the Fridge tab into a Kitchen with the user's own sections, a "Running low" mark and a "Put away" step for bought items.

**Architecture:** `PlatefulState` gains a list of sections and a map of remembered places. `FridgeItem.location` already holds `fridge`, `freezer` or `pantry`; it becomes a section id, so saved items need no conversion. All rules live in `sharedLogic`; the Android screens, connector commands and iPhone app call them.

**Tech Stack:** Kotlin Multiplatform, Jetpack Compose, SwiftUI, Python standard library. No new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-27-kitchen-sections-design.md` (step 1 only; recipes checking what is at home is step 2)

## Global Constraints

- Starting sections, as id and name: `fridge` Fridge, `freezer` Freezer, `pantry` Pantry, `spices` Spice rack.
- Section names are trimmed, not blank, and unique ignoring capitals. At least one section always remains.
- An item pointing to a missing section shows in the first one.
- Quantity is optional for kitchen items. Shopping items keep defaulting to `1`.
- The tab id stays `fridge`, as do the names `FridgeItem`, `state.fridge` and the connector type `fridge`. Only visible words change to "Kitchen".
- Android UI uses `PlatefulTheme.*` and `Glyph` icons, with touch targets of at least 48 dp.
- Every user action is one repository call that sets `state` once, so Undo restores all of it.
- Work on a branch, not `main`. Never commit `connector.properties`.

Commands, run from the repo root with `ANDROID_HOME=~/Android/Sdk`:

- Shared tests: `./gradlew :sharedLogic:testAndroidHostTest`
- Android tests: `./gradlew :androidApp:testDebugUnitTest`
- Build: `./gradlew :androidApp:assembleDebug`
- Connector tests: `python3 -m unittest discover connector`

## Review Focus

- State saved by the current app version: loads with every item in its place and the four sections (Task 1).
- Fridge renamed to "Garage", then a new section called "Fridge": a command naming "Fridge" means the new one, not the old id (Task 3).
- Section deleted by the connector while an item's form is open: saving keeps the item visible (Task 1).
- Shopping item deleted or unticked by the connector while the Put away sheet is open: it is skipped and the rest are saved (Task 2).
- Buying again an item with no quantity: the list shows `1`, not a blank (Task 2).

---

### Task 1: Sections and remembered places

**Files:**
- Create: `sharedLogic/src/commonMain/kotlin/com/eightbitstack/plateful/Kitchen.kt`
- Modify: `Models.kt`, `PlatefulRepository.kt` in the same folder
- Test: create `sharedLogic/src/commonTest/kotlin/com/eightbitstack/plateful/KitchenTest.kt`; extend `androidApp/src/test/kotlin/com/eightbitstack/plateful/SaveFormsTest.kt`

**Interfaces, produced:**

```kotlin
// Models.kt
data class KitchenSection(val id: String, val name: String)
// FridgeItem gains, last:   val low: Boolean = false
// PlatefulState gains, last: val sections: List<KitchenSection> = DEFAULT_SECTIONS,
//                           val places: Map<String, String> = emptyMap()  // nameKey to section id

// Kitchen.kt
val DEFAULT_SECTIONS: List<KitchenSection>
fun nameKey(name: String): String
fun PlatefulState.sectionOf(item: FridgeItem): KitchenSection   // first section if missing
fun PlatefulState.sectionFor(name: String): KitchenSection      // remembered place, else first
fun PlatefulState.itemsIn(sectionId: String): List<FridgeItem>  // uses sectionOf; dated first, soonest on top, then name

// PlatefulRepository
fun addSection(name: String): Boolean
fun renameSection(id: String, name: String): Boolean
fun moveSection(id: String, index: Int)                        // zero-based, clamped
fun deleteSection(id: String, moveTo: String?): Boolean
```

The three Boolean functions return false and change nothing when a rule is broken.

- [ ] **Step 1: Write failing tests in `KitchenTest`** (use the existing `MockStorage`)

`nameKey` is fixed by this table:

```kotlin
@Test fun namesMatchIgnoringCapitalsSpacesAndPlurals() {
    listOf("Green onions" to "green  onion", "Berries" to "berry", "Tomatoes" to " tomato",
        "Radishes" to "radish", "Peas" to "pea", "Pies" to "pie", "Hummus" to "hummus")
        .forEach { (a, b) -> assertEquals(nameKey(a), nameKey(b)) }
    assertNotEquals(nameKey("Salmon"), nameKey("Salmon fillets"))
    assertEquals("watercress", nameKey("Watercress"))
}
```

The rest, with these assertions:

  - `oldSavedDataLoads`: save this under `toolbox-state-v1`, then load. The item is in Pantry with `low == false`, `sections == DEFAULT_SECTIONS` and `places` is empty.
    ```
    QUIETHOURS=true
    [FRIDGE]
    f1|Rice|1 bag||pantry
    ```
  - `sectionsSurviveReload`: add `Tea | coffee [top]`, move it to index 0, add an item named `[odd]` to it. After reload, sections, order, items and places equal the state before.
  - `sectionNamesMustBeUniqueAndNotBlank`: adding `" "` and `"FRIDGE"`, and renaming Pantry to `"freezer"`, return false and leave state equal. Renaming Fridge to `"FRIDGE"` returns true. A name with outer spaces is saved trimmed.
  - `deletingASectionMovesItsItems`: with an item in Pantry, `deleteSection("pantry", null)` and `deleteSection("pantry", "pantry")` return false. `deleteSection("pantry", "spices")` moves the item, and `sectionFor` its name is `spices`, even after `consumeFridge`.
  - `deletingAnEmptySectionForgetsItsPlaces`: add an item to Pantry, use it up, delete Pantry with null. `sectionFor` its name is the first section.
  - `theLastSectionStays`: deleting the only remaining section returns false.
  - `itemsInAMissingSectionShowInTheFirst`: `addFridge("Tea", "", "", "gone")` stores the first section's id. State loaded with location `gone` lists the item in `itemsIn` of the first section.
  - `placesFollowTheLatestSave`: add Cumin to Pantry, then `updateFridge` it to `spices`. `sectionFor("cumins")` is Spice rack.

- [ ] **Step 2: Add `kitchenFormSurvivesASectionDeletedMeanwhile` to `SaveFormsTest`**

Open an item in Pantry, call `deleteSection("pantry", "freezer")`, then save the form with only the quantity changed: the item is in Freezer. Save a second form as new with location `pantry`: it is in the first section.

- [ ] **Step 3: Run both test suites.** Expected: compilation fails on the missing names.

- [ ] **Step 4: Implement**

`nameKey`: lowercase, split on whitespace, make the last word singular, join with one space. Singular, first match wins:

| Last word | Change |
|---|---|
| 3 letters or fewer, or ends in `ss` | none |
| ends in `ies` and is longer than 4 | `ies` becomes `y` |
| ends in `ches`, `shes`, `sses`, `xes`, `oes` | drop `es` |
| ends in `s` | drop `s` |

Saving: append `|low` to each `[FRIDGE]` line. Add `[SECTIONS]` (`id|name`) and `[PLACES]` (`sectionId|key`) blocks, with text escaped as elsewhere. A missing or empty `[SECTIONS]` block loads the defaults. A missing `low` is false.

`addFridge`, `updateFridge`, `purchaseShoppingItem` and `purchaseCheckedShoppingItems` replace an unknown location with the first section's id, and record the place, in the same `state` assignment. New section ids are `"sec_" + getUniqueId()`.

- [ ] **Step 5: Run both suites.** Expected: all pass.
- [ ] **Step 6: Commit** `Add kitchen sections and remembered places`

### Task 2: Running low and putting away

**Files:** Modify `PlatefulRepository.kt`. Test: `KitchenTest.kt`.

**Interfaces, produced:**

```kotlin
fun setLow(id: String, low: Boolean)
fun putAway(sections: Map<String, String>)   // shopping item id to section id
```

- [ ] **Step 1: Write failing tests**
  - `runningLowAddsToTheListOnce`: `setLow(id, true)` on Paprika with no quantity keeps it on the shelf with `low == true` and adds an unticked Paprika with quantity `1`. Doing it again adds nothing. If `paprikas` is already on the list, ticked or not, nothing is added. `setLow(id, false)` clears the mark and leaves the list equal.
  - `lowSurvivesReloadAndEdits`: true after reload and after `updateFridge`.
  - `putAwayUsesEachPickedSection`: ticked Soy sauce (`3 Tbsp`) to `pantry` and Milk to `fridge` become items with blank quantity and date. Both leave the list, their places are remembered, and an unticked item stays.
  - `putAwayRefreshesALowItem`: low Paprika with quantity `1 jar`, a date and section `pantry`, put away to `spices`, stays one item with the same id: `low == false`, quantity and date blank, section `spices`.
  - `putAwayAddsBesideAnItemThatIsNotLow`: Milk is on the shelf and not low, so there are two Milks and the first is unchanged.
  - `putAwaySkipsItemsThatChangedMeanwhile`: a map holding a deleted id, an unticked id and a ticked id moves only the ticked one. A ticked item missing from the map stays.
  - `buyAgainWithoutAQuantityListsOne`: `restockFridgeItem` on an item with a blank quantity lists quantity `1`.
- [ ] **Step 2: Run shared tests.** Expected: compilation fails on `setLow`.
- [ ] **Step 3: Implement.** Use one private helper for stocking an item (refresh the first low item with the same `nameKey`, otherwise add). `putAway` and both `purchase…` functions share it. The `purchase…` functions keep passing their quantity and date, so the iPhone behaves as now.
- [ ] **Step 4: Run shared tests.** Expected: all pass.
- [ ] **Step 5: Commit** `Add running low and put away`

### Task 3: Connector commands

**Files:** Modify `androidApp/src/main/kotlin/com/eightbitstack/plateful/Commands.kt`, the usage text in `connector/connector.py`, and `CLAUDE.md`. Test: `CommandsTest.kt`.

**Consumes:** the repository functions from Tasks 1 and 2.

- [ ] **Step 1: Write failing tests**
  - `fridgeTakesASectionByNameOrId`: `"location":"spice RACK"` and `"location":"spices"` both store `spices`. No location stores the first section.
  - `aSectionNameWinsOverAnId`: rename `fridge` to Garage, add section Fridge, then add an item with `"location":"fridge"`. It lands in the new section.
  - `fridgeTakesLow`: `"low":true` works on add and edit, and puts the item on the shopping list.
  - `addsEditsDeletesSections`:
    ```json
    {"do":"add","type":"section","name":"Dry cupboard"}
    {"do":"edit","type":"section","match":"dry cupboard","name":"Cupboard","position":1}
    {"do":"delete","type":"section","match":"Cupboard"}
    ```
    After the edit, Cupboard is first. After the delete, sections equal the starting ones.
  - `deletingAFullSectionNeedsMoveTo`: refused without `moveTo`, and the message contains `moveTo`. Accepted with `"moveTo":"Freezer"`.
  - Add to the existing list of refused commands: section add with name `fridge`, edit with position `0` and position `99`, edit with nothing to change, delete with `moveTo` naming itself, and fridge `"low":"yes"`. The existing `"location":"shed"` case stays refused.
  - `snapshotHasEverything`: keys now include `sections`, whose first entry is `{"id":"fridge","name":"Fridge"}`. The fridge item's `location` is `Fridge` and its `low` is false.
- [ ] **Step 2: Run Android tests.** Expected: the new tests fail.
- [ ] **Step 3: Implement.** Resolve sections by name first, then id. Check every field before the first repository call, so a refused command changes nothing. An unknown section's message lists the section names.
- [ ] **Step 4: Update the docs.** Add `sections` to the `show` usage in `connector.py`. In `CLAUDE.md`, update the `fridge` row, add a `section` row with `name`, `position` (edit only) and `moveTo` (delete only), add `Kitchen.kt` to the architecture notes, and mention sections in the list of things `./plateful` manages.
- [ ] **Step 5: Run Android and connector tests.** Expected: all pass.
- [ ] **Step 6: Commit** `Let the connector manage kitchen sections`

### Task 4: Kitchen screen

**Files:**
- Create: `EditSections.kt` in the androidApp package
- Modify: `FridgeScreen.kt`, `App.kt`, `HomeScreen.kt`, `MeScreen.kt`, `Search.kt`, `SearchScreen.kt`, `Icons.kt`
- Test: `SearchTest.kt`, `HomeWidgetsTest.kt` if it checks the word "Fridge"

**Consumes:** `itemsIn`, `sectionOf`, `sectionFor`, `setLow` and the section functions.

**Produces:**

```kotlin
@Composable
fun EditSections(
    state: PlatefulState,
    onAdd: (String) -> Boolean,
    onRename: (id: String, name: String) -> Boolean,
    onMove: (id: String, index: Int) -> Unit,
    onDelete: (id: String, moveTo: String?) -> Unit
)
// FridgeScreen gains: onSetLow: (id: String, low: Boolean) -> Unit, plus the four above
```

- [ ] **Step 1: Write failing search tests**
  - `kitchenItemsShowTheirSection`: an item in Spice rack with no quantity or date has the detail `Spice rack`. With quantity `1 jar` it is `1 jar · Spice rack`.
  - `aSectionNameFindsItsItems`: searching `spice` returns the items in Spice rack.
  - `Feature.FRIDGE` has the label `Kitchen`, and searching `kitchen` finds `NEW_FRIDGE`, now labelled "Add to kitchen".
- [ ] **Step 2: Run Android tests, see them fail, implement in `Search.kt`, and run again.** Expected: all pass.
- [ ] **Step 3: Build the Kitchen screen**
  - Title "Kitchen", with an "Edit sections" button opening a `Sheet` that holds `EditSections`.
  - A horizontally scrolling row of `FilterChip`s: All, then each section. If the chosen section is deleted, fall back to All.
  - All shows a heading (`Kicker`) with a count above each non-empty section's card. A chosen section shows only its card, or "Nothing in Spice rack yet." using its own name.
  - When the whole kitchen is empty: "Nothing here. Tick things off your shopping list, then tap Put away."
  - A row shows "Running low" and the best-before text joined by ` · `. It no longer shows the section, and hides a blank quantity.
  - An open row has Used, Buy again, Running low (or "Not low") and Edit, wrapping when narrow.
  - The form's "Where" chips come from `state.sections` and wrap. A new item starts in the chosen section, or the first one under All. A blank quantity stays blank.
- [ ] **Step 4: Build `EditSections`**
  - Each row has the name and icon buttons for up, down, rename and delete, with spoken labels such as "Move Pantry up". Add `UP("M5 15L12 8L19 15")` to `Glyph`. Up is disabled on the first row, down on the last, and delete when one section remains.
  - Rename turns the row into a text field with Save. Below the list, a text field with Add.
  - When add or rename returns false, show "Use a name you don't have yet."
  - Deleting an empty section happens at once. Otherwise show "Move 3 items to" with a chip for each other section. After either, close the sheet so the Undo message is visible.
- [ ] **Step 5: Wire it up**
  - In `App.kt`, wrap delete section ("Section deleted") and `setLow(…, true)` ("Added to shopping list", or "Marked as running low" when it was already listed) in `undoable`.
  - Search's quick add uses `sectionFor(name)` with a blank quantity, and says "Added to" that section's name. Its button says "to kitchen".
  - `useFridgeItem` says "Removed from kitchen".
  - The tab, home widget and swipe settings title say "Kitchen". Swipe options gain `"low" to "Running low"`, which toggles the mark using `Glyph.DOWN`.
  - Run `grep -rniE '"[^"]*fridge' androidApp/src/main` and change any remaining visible wording that means the whole kitchen.
- [ ] **Step 6: Run Android tests and the build.** Expected: both pass.
- [ ] **Step 7: Commit** `Turn the fridge into a kitchen with sections`

### Task 5: Put away sheet

**Files:** Modify `ShoppingListScreen.kt`, `App.kt`, `Search.kt`. Test: `SearchTest.kt`.

**Consumes:** `putAway(Map<String, String>)`, `sectionFor`.

**Produces:** `ShoppingListScreen` replaces `onCheckedToFridge` with `putAwayOpen: Boolean`, `onPutAwayOpen: (Boolean) -> Unit` and `onPutAway: (Map<String, String>) -> Unit`. `ActionId.TICKED_TO_FRIDGE` becomes `PUT_AWAY`.

- [ ] **Step 1: Update the search test.** With a ticked item, `PUT_AWAY` is offered, labelled "Put away ticked items". Without one, it is not. Run it and see it fail.
- [ ] **Step 2: Build the sheet.** The button says "Put away" and opens a sheet with that title. Each ticked item shows its name above wrapping section chips, with `sectionFor(name)` picked. The picks belong to the open sheet and are keyed by item id. If the picked section disappears, use the first. Items ticked while the sheet is open appear. If none remain, close it. One Save button.
- [ ] **Step 3: Wire it up.** Hold `putAwayOpen` in `App.kt`. The search action goes to the shopping tab and sets it, and changing tab or going back clears it. Saving is `undoable("Put away")`. Remove `checkedToFridge`.
- [ ] **Step 4: Run Android tests and the build.** Expected: both pass.
- [ ] **Step 5: Commit** `Put shopping away into its own sections`

### Task 6: iPhone

**Files:** Modify `iosApp/iosApp/ContentView.swift`.

**Consumes:** `state.sections`. Find an item's section by looking its `location` up there, falling back to the first.

- [ ] **Step 1:** Remove `fridgeLocations`. `FridgeFormView` and `SendToFridgeView` take `sections: [KitchenSection]`, show them as chips in a horizontal `ScrollView`, and start on the first section. An edited item starts on its own section.
- [ ] **Step 2:** `fridgeCard` shows the section's name, and leaves out a blank quantity. `FridgeFormView` saves a blank quantity as blank. The tab, screen title and home tile say "Kitchen".
- [ ] **Step 3:** Check by reading that no reference to `fridgeLocations` remains and every call passes `sections`. This machine cannot compile Swift: report it as not built, and give the user the `xcodebuild` command from `CLAUDE.md`.
- [ ] **Step 4: Commit** `Show kitchen sections on the iPhone`

### Final check

- [ ] Run all three test suites and the Android build once more.
- [ ] Run `adb devices`. If a device is connected, install the debug build over the existing app (never uninstall it, that erases the user's data) and check in light and dark: sections, a long section name, eight sections, running low, put away and Undo. If none is connected, say the screens were not checked on a device.
