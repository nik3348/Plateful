# Calendar and search

Status: approved on 2026-12-27. Android only.

## Why

Quicker ways to see and reach things without crowding the bottom bar.

**Goals:** a month view of everything that has a day; one search whose results and
actions are grouped by feature.

**Not included:** iPhone screens, planning a meal from the calendar, connector changes.

**It fails if:** the bottom bar gets busier, or a tap in search loses something
without Undo.

## Approaches

1. **Icons in the header, a month view of everything (picked).** Shows what no screen
   shows today: meals, best-before dates and reminders together.
2. **Calendar icon opens the existing meal plan.** Small, but adds nothing new.

## Where the icons go

Changed after first use: Search takes Plan's place on the bottom bar, and the recipe
book header has calendar and settings. The meal plan opens from its home widget or from
search. All icons are one drawn set in the skin's colors, not emoji.

Back returns to the screen you came from, with the search text or
chosen day still there.

## Calendar

- Month grid, weeks start on Monday, with previous, next and Today.
- Small marks under a day: meals, best-before dates, reminders.
- Tapping a day lists its items below the grid. Tapping one opens it.
- Repeating reminders show from today on, never in the past. One-off reminders have no
  date in the app, so they show today, as on the home screen. Reminders that are off do
  not show.
- Daily and weekday reminders are listed but not marked, or every day would have a mark.

## Search

- Full screen, keyboard ready. Ignores case and accents; every word must match.
- Groups, in order, only when they match: Recipes, Meal plan, Shopping, Fridge,
  Reminders, Settings. Each holds matching items, then matching actions.
- Recipes also match on ingredients and say which one ("uses Milk"). Meal plan covers
  today onwards.
- Buttons: recipe (Plan, Add to list), shopping (Tick off), fridge (Used, Buy again),
  reminder due today (Done). Tapping the row opens the item.
- A last "Add" group offers the typed text as a new shopping or fridge item.
- With nothing typed it lists the actions by feature.
- Removing or moving anything keeps the usual Undo.
