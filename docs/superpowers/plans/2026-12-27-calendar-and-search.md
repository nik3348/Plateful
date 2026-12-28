# Calendar and Search Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** A month calendar and a grouped search, reached from header icons.

**Architecture:** Pure functions decide what a day holds and what a query finds; two
Compose screens draw them. `App.kt` gains a short tab history and an `OpenRequest` that
tells the target screen which item to open.

**Tech Stack:** Kotlin, Jetpack Compose, `java.time` (minSdk 36). No new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-27-calendar-and-search-design.md`

## Global Constraints

- Android only. Use `PlatefulTheme.*`, never fixed colors or shapes.
- Touch targets are at least 48 dp.
- Tests: `ANDROID_HOME=~/Android/Sdk ./gradlew :androidApp:testDebugUnitTest`

## Review Focus

- Monthly reminder on the 31st: shows on the last day of a short month.
- Meal whose recipe was deleted: skipped, no crash.
- Month whose 1st is a Monday or a Sunday: grid lines up.
- Query of only spaces: behaves as empty.
- Item removed by the connector while results are open: opening it does nothing.

### Task 1: What a day holds

**Files:** Create `CalendarDays.kt`, `CalendarDaysTest.kt` in the androidApp package.

**Produces:** `monthGrid(month: YearMonth): List<LocalDate?>`;
`dayContents(state, date: LocalDate, today: LocalDate): DayContents` with
`meals: List<Pair<String, Recipe>>`, `fridge: List<FridgeItem>`, `reminders: List<Reminder>`.

- [x] Tests for the first three Review Focus lines, past days, off and one-off reminders
- [x] Implement, run, commit

### Task 2: What a query finds

**Files:** Create `Search.kt`, `SearchTest.kt`.

**Produces:** `search(state, query, today): List<SearchGroup>`;
`SearchGroup(feature: Feature, items: List<SearchItem>, actions: List<AppAction>)`.

- [x] Tests: empty and blank query, grouping order, ingredient match, accents, action
      match, actions that only apply when something is ticked
- [x] Implement, run, commit

### Task 3: Screens and navigation

**Files:** Create `CalendarScreen.kt`, `SearchScreen.kt`. Modify `App.kt`,
`Components.kt` (`HeaderIcon`), and the Recipes, Plan, List, Fridge and Reminders screens.

**Produces:** `OpenRequest(tab: String, id: String?)`, where a null id opens a new form.

- [x] Header icons, tab history, open requests, both screens
- [x] Build, run all tests, check on a rendered screen if one is available, commit
