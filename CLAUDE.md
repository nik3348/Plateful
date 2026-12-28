# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
# Build Android debug APK
./gradlew :androidApp:assembleDebug

# Run all Android host tests
./gradlew :sharedLogic:testAndroidHostTest

# Run a single test class
./gradlew :sharedLogic:testAndroidHostTest --tests "com.eightbitstack.plateful.PlatefulRepositoryTest"

# Run iOS simulator tests (requires macOS + Xcode)
./gradlew :sharedLogic:iosSimulatorArm64Test

# Build the iOS app (compiles the SharedLogic framework via Gradle)
cd iosApp && xcodebuild -project iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator -destination 'platform=iOS Simulator,name=iPhone 17' build
```

## Reading and changing the user's app

When the user asks to add, change, remove or look up anything in their app (recipes, meal plan, shopping, kitchen items and sections, reminders, settings), use `./plateful`. The app collects changes over Tailscale: about every 10 seconds while open, and roughly every 15 minutes when closed. Commands are in the tables below; `./plateful --help` lists the rest.

- Run `./plateful show` first. Use its ids, and its `today` for dates: the phone may be in another time zone. Check its age, since the phone may have changed since.
- Queue changes with `./plateful '<json>'`: one object, or a list for several, applied in order. Use `./plateful -` with the JSON on standard input when the text has quotes.
- Queue and move on: the user is happy for the phone to catch up when it next connects. Do not wait for it or send a change again.
- Confirm before deleting unless the user clearly named the item. The answer holds the deleted item, so it can be added back.
- `./plateful status` shows what is waiting and how the phone answered. Check it before queueing more, and tell the user about any new `error:`, which means that change was not applied.
- A reminder due within minutes needs the app opened to arrive in time.

Omitted fields on `edit` stay as they are. `match` is an id or exact name.

| `do` | Fields |
|---|---|
| `add` | `type` plus the fields below |
| `edit` | `type`, `match`, any fields below |
| `delete` | `type`, `match` |
| `plan` | `recipe` (id or name), `date`, `slot` |
| `unplan` | `date`, `slot` |
| `to-list` | `recipe`, or `days` (1 to 31) for all planned meals. Leaves off what is at home and says so; `all`: true adds everything. Tell the user what was left off |
| `settings` | any of `skin`, `darkMode`, `accent`, `pattern`, `quietHours`, `expiryNotifications` |

| `type` | Fields (first is required on add) |
|---|---|
| `recipe` | `name`, `ingredients` [{`name`, `qty`}], `steps` [text] |
| `shopping` | `name`, `qty`, `checked` (edit only) |
| `fridge` (anything in the kitchen) | `name`, `qty`, `expiry` (date or empty), `location`: a section's name or id, the first section by default; `low`: true when running low, which also adds it to the shopping list |
| `section` | `name`, `position` from 1 (edit only). `delete` also takes `moveTo`, a section, needed when it holds items |
| `reminder` | `name`, `time` (required on add), `repeat`: empty, daily, weekdays, weekly, monthly; `day`: mon to sun for weekly, 1 to 31 for monthly, otherwise the day it is applied; `mode`: banner (default), badge, buzz, silent; `on`, `done` (edit only) |

Dates are real `YYYY-MM-DD` dates, times `HH:MM`, slots breakfast, lunch or dinner.
Skins: modern, kraft, cookbook, jars, classic. Accents: indigo, forest, cyber, sunset.
Patterns: grid, plain, dots. Adding a recipe whose name exists is refused. Accent and pattern only show in the classic skin.

## Architecture

This is a Kotlin Multiplatform (KMP) project with two modules:

- **`androidApp`** — Android-only UI. All screens are Jetpack Compose. No ViewModel layer; state flows directly from `PlatefulRepository` via a listener callback (`onStateChanged`).
- **`sharedLogic`** — KMP library shared between Android and iOS. Contains models, business logic, storage abstraction, and date utilities.

There is also **`iosApp/`** (an Xcode project, not a Gradle module): a SwiftUI app whose screens live in `ContentView.swift`. It consumes the `SharedLogic` framework directly; `PlatefulObservableState` wraps `PlatefulRepository` as an `ObservableObject` and mirrors the Android listener pattern.

### State management

`PlatefulRepository` (`sharedLogic`) owns the single source of truth (`PlatefulState`). It follows a reducer-like pattern: every mutation goes through an action method that replaces `state` via `copy()`, which triggers `saveState()` and notifies all registered `Listener` instances.

`App.kt` registers a listener via `DisposableEffect` and drives the whole UI from a single `appState` variable. Screens receive slices of state as parameters and report actions back via lambdas — screens have no direct repository access.

### Kitchen

The Kitchen tab is still called `fridge` in code (tab id, `FridgeItem`, `state.fridge`). `FridgeItem.location` is the id of a `KitchenSection`, and `state.places` remembers where each item name last lived. `Kitchen.kt` (`sharedLogic`) holds the lookups: use `sectionOf`, `sectionFor`, `itemsIn`, `itemAtHome` and `nameKey` rather than comparing locations or names directly.

### Persistence

State is serialized to a custom pipe-delimited text format (not JSON/protobuf) and stored under a single key (`toolbox-state-v1`). The `StorageProvider` interface has `expect/actual` implementations:
- Android: `SharedPreferences` via `KeyValueStorage` in `sharedLogic/src/androidMain`
- iOS: implementation lives in `sharedLogic/src/iosMain`

If the stored string is missing or fails to parse, `getSeedState()` provides realistic seed data.

### Old names kept on purpose

The app was called Toolbox. The Android `applicationId`, the iOS bundle identifier, `toolbox_prefs`, `toolbox-state-v1` and the iOS notification prefixes keep that name: changing them would lose the user's data or reminders. Don't rename them.

### Connector

`connector/` holds the service and command line behind `./plateful` (Python, standard library only; `python3 -m unittest discover connector`). On Android, `Connector.kt` syncs with it and `Commands.kt` applies the changes through `sharedRepository`. `./plateful setup` writes the git-ignored `connector.properties` that the Android build reads; without that file the connector is off. This repo is public: never commit an address or token.

### Theming

`Theme.kt` (androidApp) defines a bespoke design system — **not** Material3 theming:
- `Skin` / `Skins` — five whole looks (Modern is the default), each with light and dark colors, fonts, corners, borders and label case. To add one, describe it and list it in `Skins`
- Saved skin ids differ from the labels on purpose: `kraft` is Paper, `classic` is 8bitstack, and an old saved `paper` falls back to Modern. Don't rename them
- `PlatefulTheme` — singleton object whose `@Composable` tokens (colors, fonts, corners, strokes, labels) read from `LocalSkin` and `LocalDarkMode`
- `BrandPalette` / `BrandPalettes` — four accent themes (indigo, forest, cyber, sunset), only selectable in the 8bitstack skin
- `LocalSkin`, `LocalBrandPalette`, `LocalDarkMode` — `CompositionLocal` values set in `App.kt` and consumed anywhere in the tree

Use `PlatefulTheme.*` (e.g. `PlatefulTheme.surface`, `PlatefulTheme.corner(...)`) rather than hardcoded colors or shapes so every skin, dark mode and accent keeps working.

Icons come only from `Glyph` in `Icons.kt`, drawn by `GlyphIcon` in a theme color. Don't use emoji or arrow characters as icons.

### Navigation

There is no navigation library. `App.kt` holds an `activeTab` string and renders the active screen with a `when` expression. The bottom tab bar is also rendered inside `App.kt`. Screens opened from another one (`goTo`) are remembered so Back returns there; the tab bar (`switchTab`) starts afresh. To open an item or a new form on a screen, use `openItem(tab, id)`.

Search is on the tab bar. The calendar and settings open from icons on the recipe book; the meal plan opens from its home widget or search. `Search.kt` decides what a query finds; add a new action to its `ActionId` and `appActions`, then handle it in `runAction` in `App.kt`. `CalendarDays.kt` decides what a day holds.
