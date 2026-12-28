# Connector Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An agent on the user's machine can read and change everything in the Android app whenever the phone is on Tailscale.

**Architecture:** `./plateful` writes commands to a SQLite file. A small HTTP service on the machine's Tailscale address hands them to the app, which applies them through `PlatefulRepository` and sends back results and a snapshot.

**Tech Stack:** Python 3 standard library, systemd user service; Kotlin, `HttpURLConnection`, `JobScheduler`, Android's `org.json`.

**Spec:** `docs/superpowers/specs/2026-12-27-connector-design.md`

## Global Constraints

- No new runtime dependencies. `org.json:json` is allowed for `androidApp` unit tests only.
- The repo is public: never commit an address, device name or token.
- All `PlatefulRepository` access is on the main thread and through `sharedRepository`.
- Set `AndroidContext.applicationContext` before first touching `sharedRepository`; otherwise it loads seed data and can overwrite the user's.
- Never uninstall the app or clear its data on the user's phone.
- Command names, fields and allowed values are exactly those in the spec's tables.

## Review Focus

1. The reply to the phone is lost after it applied a change: the resend must not apply it again (Task 3).
2. Recipe text with `\n`, `\p` or `|` typed literally: must survive a restart (Task 1).
3. Tailscale off, or a server that hangs: the app stays quick and shows no error (Task 4).
4. Two items share a name: refused with both ids, neither changed (Task 2).
5. The phone and machine are in different time zones: "today" comes from the phone's snapshot (Task 2).

---

### Task 1: Saved text survives backslashes

`unescape` replaces in sequence, so a saved `C:\new` loads as `C:\`, a line break, then `ew`.

**Files:** Modify `sharedLogic/src/commonMain/kotlin/com/eightbitstack/plateful/PlatefulRepository.kt`; Test `sharedLogic/src/commonTest/kotlin/com/eightbitstack/plateful/PlatefulRepositoryTest.kt`

- [ ] **Step 1: Write the failing test**

```kotlin
@Test
fun testBackslashesSurviveReload() {
    val storage = MockStorage()
    val steps = listOf("a\\nb", "a\\pb", "a|b", "a\nb", "ends \\")
    PlatefulRepository(storage).addRecipe("Odd \\new", emptyList(), steps)
    val loaded = PlatefulRepository(storage).state.recipes.last()
    assertEquals("Odd \\new", loaded.name)
    assertEquals(steps, loaded.steps)
}
```

- [ ] **Step 2:** Run `./gradlew :sharedLogic:testAndroidHostTest --tests "*PlatefulRepositoryTest"`. Expected: this test FAILS.
- [ ] **Step 3:** Rewrite `unescape(s: String): String` as one left-to-right pass: `\n` is a line break, `\p` is `|`, `\\` is `\`; any other character after a backslash is kept with it. Leave `escape` and the saved format alone.
- [ ] **Step 4:** Rerun. Expected: PASS, whole class.
- [ ] **Step 5:** Commit: `Keep backslashes in saved text`.

### Task 2: Apply commands and describe the app

**Files:** Create `androidApp/src/main/kotlin/com/eightbitstack/plateful/Commands.kt`; Modify `androidApp/build.gradle.kts`, `gradle/libs.versions.toml` (test-only `org.json:json`); Test `androidApp/src/test/kotlin/com/eightbitstack/plateful/CommandsTest.kt`

**Interfaces — Produces:**
- `internal fun applyCommand(repo: PlatefulRepository, command: JSONObject): String` returns text starting `ok: ` or `error: `
- `internal fun snapshot(state: PlatefulState, today: String): JSONObject` with keys `today`, `recipes`, `plan`, `shopping`, `fridge`, `reminders`, `settings`. Items carry `id` and the spec's field names; a plan entry has `date`, `slot`, `recipe` (name), `recipeId`; reminders include `done`.

- [ ] **Step 1: Write the failing tests.** Use an in-memory `StorageProvider`, as `AddReceiverTest` does, and a helper `run(json: String) = applyCommand(repo, JSONObject(json))`.

| Test | Asserts |
|---|---|
| `addsRecipe` | name, ingredients with quantities, and steps all stored, in order |
| `refusesExistingRecipeName` | adding `"CREAMY TOMATO PASTA"` returns an error; recipe count unchanged |
| `editKeepsOmittedFields` | editing only `steps` leaves name and ingredients equal to before |
| `addsEditsDeletesEachType` | for shopping, fridge and reminder: add, edit one field, delete; state matches after each |
| `deleteReturnsItem` | deleting recipe `rc1` returns text containing its ingredients, its steps and the planned meal removed with it |
| `ambiguousNameChangesNothing` | with two fridge items "Milk", delete by name is an error containing both ids; delete by one id removes only that one |
| `unknownNameSuggests` | deleting recipe `"pasta"` is an error containing `Creamy tomato pasta`; nothing removed |
| `plansAndUnplans` | `plan` sets the slot, replacing its old recipe; `unplan` empties it |
| `sendsToList` | `to-list` for `rc1` returns `ok: 4 ingredients added`; a second time `ok: Already on your list` |
| `changesSettings` | every settings key is stored; the others stay unchanged |
| `snapshotHasEverything` | all keys present; `today` equals the value passed in |

`refusesBadInput` compares `repo.state` before and after, and expects an error for each of these: unknown `do`; unknown `type`; an unknown field name; blank name; ingredient with a blank name; `steps` given as text; `time` `93:0`; `repeat` `yearly`; `date` `2026-02-30`; `days` 0; `skin` `paper`; and `settings` with a valid `darkMode` beside an invalid `accent`.

- [ ] **Step 2:** Run `./gradlew :androidApp:testDebugUnitTest --tests "*CommandsTest"`. Expected: FAIL, `applyCommand` unresolved.
- [ ] **Step 3:** Implement both functions. Validate every field before the first repository call. Reuse `addedToListMessage`, `Skins` and `BrandPalettes` rather than repeating values. Check key presence with `has`, because Android's `optString` turns null into `"null"`.
- [ ] **Step 4:** Rerun. Expected: PASS.
- [ ] **Step 5:** Commit: `Add commands that read and change the app`.

### Task 3: The service and the `./plateful` command

**Files:** Create `connector/connector.py`, `connector/test_connector.py`, `connector/plateful-connector.service`, `plateful` (executable, calls `connector.main()`); Modify `.gitignore` (add `connector.properties`)

**Interfaces — Produces:**
- `POST /sync`, header `Authorization: Bearer <token>`. Request: `{"snapshot": {...}, "results": [{"id": 1, "message": "ok: ..."}]}`. Response: `{"commands": [{"id": 1, "command": {...}}]}`, oldest first, only those without a result.
- `connector.properties` in the repo root: `url=http://<tailscale ip>:8787` and `token=<random>`.
- `Store(path)`: `add(command: dict) -> int`, `pending() -> list`, `cancel(id: int) -> bool`, `sync(snapshot: dict, results: list) -> list`, `result(id: int) -> str | None`, `snapshot() -> tuple[dict, float] | None`.

- [ ] **Step 1: Write the failing `unittest` tests**

| Test | Asserts |
|---|---|
| `test_resends_until_result` | a command is returned by two syncs in a row, then not after its result arrives |
| `test_ids_always_rise` | ids rise across adds, and in a new empty database exceed those from the old one (`max(now in ms, last + 1)`) |
| `test_cancel` | cancelling a pending command returns True and it is never sent; False once it has a result |
| `test_http_auth` | missing or wrong token gives 401 and stores nothing; right token gives 200 |
| `test_http_bad_body` | invalid JSON gives 400, over 5 MB gives 413, and the next good request works |
| `test_cli_waiting` | with no phone and the wait set to 0, output says the change is waiting and shows its id; exit code 0 |
| `test_cli_refused` | an `error:` result is printed; exit code 1 |
| `test_show_age` | `show` prints the snapshot and how old it is; with none, says the phone has not synced yet |

- [ ] **Step 2:** Run `python3 -m unittest discover connector`. Expected: FAIL, no module `connector`.
- [ ] **Step 3:** Implement. Data goes in `~/.local/share/plateful-connector/connector.db`, folder mode 700. Compare tokens with `hmac.compare_digest`. CLI forms: `./plateful '<json>'` (or `-` for standard input), `show [section]`, `status` (pending and last 10 results), `cancel <id>`, `serve`, and `setup`, which writes `connector.properties` (mode 600, never replacing an existing token) using `tailscale ip -4`, then installs and starts the user service. The service binds only to the address in `url`, with `Restart=always` and `RestartSec=5` because Tailscale may start later.
- [ ] **Step 4:** Rerun. Expected: PASS.
- [ ] **Step 5:** Run `./plateful setup`, then `systemctl --user is-active plateful-connector`. Expected: `active`; `ss -ltn` shows port 8787 on the Tailscale address only.
- [ ] **Step 6:** Commit: `Add the connector service and command`. Check that `git status` does not list `connector.properties`.

### Task 4: The app syncs

**Files:** Create `androidApp/src/main/kotlin/com/eightbitstack/plateful/Connector.kt`, `ConnectorJob.kt` beside it; Modify `androidApp/build.gradle.kts`, `androidApp/src/main/AndroidManifest.xml`, `App.kt`, `MainActivity.kt`; Test `androidApp/src/test/kotlin/com/eightbitstack/plateful/ConnectorTest.kt`

**Interfaces**
- Consumes: `applyCommand`, `snapshot` (Task 2); `/sync` and `connector.properties` (Task 3).
- Produces: `class AppliedLog(storage: StorageProvider)` with `val lastId: Long`, `fun record(id: Long, message: String)`, `fun unsent(): JSONArray`, `fun clearSent(sent: JSONArray)`; `internal fun applyAll(repo: PlatefulRepository, commands: JSONArray, log: AppliedLog): Int`; `object Connector { suspend fun sync(context: Context): Boolean }`.

- [ ] **Step 1: Write the failing tests**

| Test | Asserts |
|---|---|
| `appliesOnce` | the same command list applied twice, with a new `AppliedLog` on the same storage between, adds one shopping item; the result is still in `unsent()` |
| `appliesInOrder` | add a recipe, then plan it by name, in one list: both succeed |
| `oneBadCommandDoesNotBlockOthers` | a refused or malformed command records an `error:` and the next one still applies |
| `clearSentKeepsNewer` | a result recorded after `unsent()` was read survives `clearSent` |

- [ ] **Step 2:** Run `./gradlew :androidApp:testDebugUnitTest --tests "*ConnectorTest"`. Expected: FAIL, unresolved names.
- [ ] **Step 3:** Implement `AppliedLog` and `applyAll`, skipping any id at or below `lastId`. Rerun. Expected: PASS.
- [ ] **Step 4:** Implement `Connector.sync`:
  - Return false at once if the build has no url or the active network lacks `TRANSPORT_VPN`.
  - Hold a `Mutex`. Network work on `Dispatchers.IO` with 5-second connect and read timeouts; repository work on `Dispatchers.Main`.
  - Call `rolloverIfNeeded()`, post the snapshot and unsent results, apply what comes back, call `ReminderScheduler.sync`, and post again if anything was applied.
  - Any network or JSON failure returns false, silently.
- [ ] **Step 5:** Wire it up:
  - Gradle: `buildConfig = true`; string fields `CONNECTOR_URL` and `CONNECTOR_TOKEN` read from `connector.properties`, empty when it is missing.
  - Manifest: `INTERNET`, `ACCESS_NETWORK_STATE`, `usesCleartextTraffic="true"` (Tailscale already encrypts), and the job service with `BIND_JOB_SERVICE`.
  - `App.kt`: sync on resume, then every 10 seconds until paused.
  - `ConnectorJob`: periodic every 15 minutes, any network, persisted; scheduled from `MainActivity.onCreate` only when a url is set and it is not already scheduled. It sets `AndroidContext.applicationContext` first.
- [ ] **Step 6:** Run `./gradlew :sharedLogic:testAndroidHostTest :androidApp:testDebugUnitTest :androidApp:assembleDebug`, then repeat `assembleDebug` with `connector.properties` moved aside, and put it back. Expected: BUILD SUCCESSFUL both times.
- [ ] **Step 7:** Commit: `Sync the app with the connector over Tailscale`.

### Task 5: Replace `plateful-add` and try it on the phone

**Files:** Delete `plateful-add`, `androidApp/src/debug/AndroidManifest.xml`, `AddReceiver.kt`, `AddReceiverTest.kt`; Modify `CLAUDE.md`

- [ ] **Step 1:** Delete the four files. In `CLAUDE.md`, replace "Adding items for the user" with: run `./plateful show` first and use its ids and its `today`; the command tables from the spec; confirm a delete unless the user clearly named the item; if a change is waiting, say so and do not send it again.
- [ ] **Step 2:** Run all tests and the build as in Task 4, Step 6. Commit: `Replace plateful-add with the connector`.
- [ ] **Step 3:** Build with `connector.properties` in place and send the APK to the phone with `tailscale file cp`; the user installs it. If Android reports a conflict with the installed app, its signing key differs: STOP and ask. Do not uninstall, which would erase their data.
- [ ] **Step 4:** With the user, check:
  1. App open: `./plateful show` prints their real data, seconds old.
  2. Add "Connector test" with 2 ingredients. It appears within about 10 seconds; the command prints `ok:`.
  3. Turn Tailscale off and add a shopping item: reported as waiting. The app still opens quickly. Turn Tailscale on: the item appears once.
  4. Close the app and queue an item. It arrives without opening the app; note how long that took.
  5. Delete the test items. `show` matches the starting data.
- [ ] **Step 5:** Set the spec's status to built, with the background delay seen in check 4. Commit.
