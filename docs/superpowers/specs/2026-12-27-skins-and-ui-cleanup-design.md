# Skins and UI cleanup

Status: all four stages are built. Paper, Cookbook and Jars have not been checked on a
real screen yet.

## Why

The app is a recipe book that feeds a shopping list. It should be quick to use,
never lose typing, and look plain by default, with other looks one tap away.

**Goals:** fix the 12 UI problems found on 2026-12-27; make skins easy to swap
and easy to add; make a plain list the default.

**Not included:** new iPhone screens, a skin editor, downloadable skins,
adding up quantities when two recipes share an ingredient.

**It fails if:** a skin makes text hard to read, changes where buttons are, or
an update loses saved data.

## Skins

| Skin | Look | Corners | Type | Lists |
|---|---|---|---|---|
| Modern (default; first called Paper) | Off-white, black ink, no shadows or pattern | 4 dp | Plain sans, normal case | Ruled lines, no cards |
| Paper | Cream slips on brown wrapping paper, dark ink | 2 dp | Handwritten titles, plain text | Slips of paper |
| Cookbook | Cream page, brown ink, brick red accent | 6 dp | Serif, italic headings | Dotted lines, framed title |
| Jars | Pale sage, deep green, wooden shelf | Rounded, round buttons | Plain sans, normal case | Soft cards; ingredients as labelled jars on a shelf |
| 8bitstack (first called Classic) | Today's look, unchanged | As now | As now | As now |

Decisions:

- Every skin has a light and a dark version. The Dark mode switch stays.
- Settings gets a "Skin" picker with a small preview of each. It applies at once.
- Accent colour and background pattern only show for 8bitstack. The
  other skins bring their own.
- Existing installs move to Modern on update. 8bitstack keeps their old accent.
- Saved ids differ from the labels on purpose: `kraft` is Paper and `classic` is
  8bitstack. An old saved `paper` falls back to Modern, which had that name first.
- Skins change looks only. Buttons, wording and layout order stay the same. The
  one exception is how a recipe's ingredients are drawn (lines or jars).
- Long or many ingredients: jars wrap three to a shelf, and the jars on a shelf grow
  together so no name is cut off.
- Phone's built-in fonts only.

## Approaches

1. **One skin description per look, read by the shared components (picked).** A
   `Skin` holds colours, fonts, corners, borders, shadow, label case, pattern and
   list style. Adding a colour-and-shape skin means adding one entry.
2. **Only swap colours.** Cheapest, but Modern would still have chunky shadowed
   buttons and capitals everywhere, so it would not look plain.
3. **Separate screens per skin.** Total freedom, but every fix must be made five
   times.

## How it fits the code

- `Models.kt`: `AppSettings.skin = "modern"`, added last so positional callers hold.
- `PlatefulRepository.kt`: `setSkin`, plus a `SKIN=` line when saving and loading.
  A missing or unknown value means Modern.
- `Theme.kt`: `Skin`, the five entries and `LocalSkin`. `PlatefulTheme.*` keeps its
  names and reads from the skin, so screens do not all change at once. Text on the
  main button becomes a token instead of fixed white.
- `Components.kt`: `Card`, `ChunkyButton`, `FilterChip`, `Tag`, `Kicker`,
  `TextInput`, `Sheet` read shape, border, shadow and case from the skin.
- Screens: about 40 fixed corner sizes and the direct borders move to skin values.
- `App.kt`: background pattern comes from the skin.
- iPhone: stores the setting through shared code but keeps its current look.

## Work, in order

Each stage ends with all tests passing and a build on the phone to try.

### Stage 1: Safe forms and a faster recipe book

1. Closing a form with unsaved typing asks "Discard changes?" (tap outside, drag,
   back, Cancel). Unchanged forms close straight away.
2. "Reset app data" asks first and says what will be lost.
3. "To list" says "4 ingredients added" with Undo, or "Already on your list".
   Same in the planner.
4. Recipe form: Next goes name, quantity, then the next row, adding one at the end.
5. Steps wrap over several lines.
6. Recipe page order: ingredients, steps, then "Add to list" and "Plan" at the
   bottom. Plan opens the day and meal picker.
7. Wording: "1 ingredient", no empty Steps heading, "Tomorrow" in full.
8. Check that the keyboard never hides the field being typed in or Save. Fix if so.

### Stage 2: Skins, with Modern as default

1. Save and load the skin.
2. Move the shared components and screens onto skin values with 8bitstack only.
   Compare before and after screenshots: 8bitstack must look the same.
3. Add Modern, make it the default, add the picker to Settings.

### Stage 3: The recipe book on top

Everything flows one way: **recipe book, meal plan, shopping list, fridge**.

1. Home is the recipe book: title, recipes (five, then "Show all"), Add.
2. Under it, smaller live widgets in the same order: Meal plan, Shopping list,
   Fridge. Then today's reminders, which can still be ticked off there.
3. Bottom bar in the same order: Recipes, Plan, List, Fridge. Reminders open from
   their widget and from notifications.
4. Links downwards: a recipe has "Add to list" and "Plan"; a planned meal opens its
   recipe, with Change and Clear; ticked shopping items have "To fridge".
5. The fridge is a plain list of what you have. A date is optional, nothing alerts,
   and recipes never look at it. "Buy again" puts an item back on the list.
6. Gone: the greeting, tool tiles, "Online" light and the flourishes switch, which
   only changed the old Home header.
7. Panels are as tall as their content. Touch areas are at least 48 dp, text at least
   12 sp, Delete is red.

The iPhone app keeps its own Home.

### Stage 4: Paper, Cookbook and Jars

1. Paper.
2. Cookbook.
3. Jars, including the shelf of ingredients.

## Checks

- Shared tests first: skin saves and reloads, old data without a skin loads as
  Modern with everything else intact, unknown skin falls back to Modern, adding a
  recipe reports how many ingredients were added.
- A test over every skin, light and dark: main text and button text reach a
  contrast of 4.5 to 1.
- On the phone, for each skin in light and dark: Home, Shopping, Recipes, a recipe,
  its form, Planner, Reminders, Settings. Also with large system text.
- The iPhone app needs a Mac to build, so only its shared code is checked here.
