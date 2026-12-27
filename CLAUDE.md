# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
# Build Android debug APK
./gradlew :androidApp:assembleDebug

# Run all Android host tests
./gradlew :sharedLogic:testAndroidHostTest

# Run a single test class
./gradlew :sharedLogic:testAndroidHostTest --tests "com.eightbitstack.toolbox.ToolboxRepositoryTest"

# Run iOS simulator tests (requires macOS + Xcode)
./gradlew :sharedLogic:iosSimulatorArm64Test

# Build the iOS app (compiles the SharedLogic framework via Gradle)
cd iosApp && xcodebuild -project iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator -destination 'platform=iOS Simulator,name=iPhone 17' build
```

## Adding items for the user

When the user asks to add a shopping item or reminder to their app, run `./toolbox-add` (see `--help`), once per item. It needs their phone connected over adb with the debug build installed.

## Architecture

This is a Kotlin Multiplatform (KMP) project with two modules:

- **`androidApp`** — Android-only UI. All screens are Jetpack Compose. No ViewModel layer; state flows directly from `ToolboxRepository` via a listener callback (`onStateChanged`).
- **`sharedLogic`** — KMP library shared between Android and iOS. Contains models, business logic, storage abstraction, and date utilities.

There is also **`iosApp/`** (an Xcode project, not a Gradle module): a SwiftUI app whose screens live in `ContentView.swift`. It consumes the `SharedLogic` framework directly; `ToolboxObservableState` wraps `ToolboxRepository` as an `ObservableObject` and mirrors the Android listener pattern.

### State management

`ToolboxRepository` (`sharedLogic`) owns the single source of truth (`ToolboxState`). It follows a reducer-like pattern: every mutation goes through an action method that replaces `state` via `copy()`, which triggers `saveState()` and notifies all registered `Listener` instances.

`App.kt` registers a listener via `DisposableEffect` and drives the whole UI from a single `appState` variable. Screens receive slices of state as parameters and report actions back via lambdas — screens have no direct repository access.

### Persistence

State is serialized to a custom pipe-delimited text format (not JSON/protobuf) and stored under a single key (`toolbox-state-v1`). The `StorageProvider` interface has `expect/actual` implementations:
- Android: `SharedPreferences` via `KeyValueStorage` in `sharedLogic/src/androidMain`
- iOS: implementation lives in `sharedLogic/src/iosMain`

If the stored string is missing or fails to parse, `getSeedState()` provides realistic seed data.

### Theming

`Theme.kt` (androidApp) defines a bespoke design system — **not** Material3 theming:
- `Skin` / `Skins` — five whole looks (Modern is the default), each with light and dark colors, fonts, corners, borders and label case. To add one, describe it and list it in `Skins`
- Saved skin ids differ from the labels on purpose: `kraft` is Paper, `classic` is 8bitstack, and an old saved `paper` falls back to Modern. Don't rename them
- `ToolboxTheme` — singleton object whose `@Composable` tokens (colors, fonts, corners, strokes, labels) read from `LocalSkin` and `LocalDarkMode`
- `BrandPalette` / `BrandPalettes` — four accent themes (indigo, forest, cyber, sunset), only selectable in the 8bitstack skin
- `LocalSkin`, `LocalBrandPalette`, `LocalDarkMode` — `CompositionLocal` values set in `App.kt` and consumed anywhere in the tree

Use `ToolboxTheme.*` (e.g. `ToolboxTheme.surface`, `ToolboxTheme.corner(...)`) rather than hardcoded colors or shapes so every skin, dark mode and accent keeps working.

### Navigation

There is no navigation library. `App.kt` holds an `activeTab` string and renders the active screen with a `when` expression. The bottom tab bar is also rendered inside `App.kt`.
