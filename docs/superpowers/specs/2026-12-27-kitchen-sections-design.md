# Kitchen sections: design

Status: approved 2026-12-27.

## Why

The Fridge tab only knows three fixed places. The user also wants to track a spice rack and a dry cupboard, in sections they name. The larger aim is knowing what is already at home: today a recipe sends every ingredient to the shopping list, including the soy sauce in the cupboard.

## Goals

- Sections the user can add, rename, reorder and delete.
- Staples are easy to keep: no quantity needed, and "Running low" instead of "Used".
- Bought items go back to where they live.
- Recipes leave off what is at home, and say so.

## Not doing

- Comparing amounts. Quantities are free text, so the app never claims there is enough.
- Subtracting ingredients when a meal is cooked.
- Barcodes, nested sections, or section icons and colors.
- Editing sections on the iPhone.

It has failed if a needed ingredient is dropped without the user seeing it, or if keeping shelves up to date feels like a chore.

## Approaches

| Approach | Trade-off |
|---|---|
| **A list of sections, with items pointing to one (chosen)** | A rename reaches every item, order is kept and empty sections stay. More to build. |
| Free text place on each item | Quick, but spelling variants become separate sections and a rename means editing every item. |
| A longer fixed list | Simplest, but not customizable. |

## Step 1: sections

### Kitchen screen

```
Kitchen                        [Edit sections]
[All] [Fridge] [Freezer] [Pantry] [Spice rack]

FRIDGE                                    2
  Oat milk          Best before tomorrow
  Green onion
SPICE RACK                                2
  Cumin
  Paprika                    Running low
```

- The tab, home widget and search heading say "Kitchen". The internal tab id stays `fridge`, so notification links keep working.
- All groups items by section, in the user's order, and hides empty sections. Choosing a section shows only that one, even when empty.
- Under All, tapping a section's heading collapses it to that heading and its count, and tapping again opens it. This is remembered.
- Within a section, dated items come first, soonest on top, then by name, as today.
- Add starts in the chosen section, or in the first section when All is chosen.
- Quantity is optional. Left blank, it stays blank and is not shown.
- Search results show the section, and searching a section's name finds its items.

### Edit sections

- A sheet lists the sections with rename, move up, move down and delete, plus a field to add one.
- Names must not be blank or repeat another, ignoring capitals.
- Deleting a section that holds items asks which section they move to. An empty one is deleted directly. Both can be undone.
- The last section cannot be deleted.
- Everyone starts with Fridge, Freezer, Pantry and Spice rack.

### Running low

- Turning it on marks the item and adds it to the shopping list, unless it is already there. The item stays on its shelf.
- Turning it off clears the mark and leaves the shopping list alone.
- It is a button on the open item and a choice for the swipe actions. Used, Buy again and Edit work as they do now.

### Put away

- "To fridge" on the shopping list, and its search action, become "Put away".
- It opens a sheet of ticked items, each with a section already picked: where an item of that name last lived, otherwise the first section. The user changes any that are wrong and saves once. The whole move can be undone.
- Put-away items get no quantity or date. A recipe's "3 Tbsp" is what was needed, not what was bought.
- If the item is on a shelf and running low, that item is refreshed instead of duplicated: the mark, old quantity and old date are cleared, and it moves to the picked section. Otherwise a new item is added.
- The app remembers a name's section whenever an item is added, edited or put away, and keeps it after the item is used up. Deleting a section points its remembered names to the section its items moved to, or forgets them if it was empty.

## Step 2: recipes check what is at home

- This applies to one recipe and to all planned meals.
- An ingredient counts as at home when a kitchen item has the same name, that item is not running low, and it is not past its best-before date. When in doubt, it goes on the list.
- Names match ignoring capitals, extra spaces and simple plurals of the last word: "Green onions" matches "green onion". "Salmon" does not match "Salmon fillets".
- Remembered sections use the same name matching.
- Ingredients already on the list are skipped as today, and are not reported as at home.
- When something was left off, a sheet opens:

```
Added 6, you have 5
  Soy sauce        Pantry            [Add]
  Sesame seeds     Spice rack        [Add]
                                    [Done]
```

- Add puts that ingredient on the list with the recipe's quantity. When nothing was left off, the current short message appears. Undo still covers the original addition.

## `./plateful`

- `fridge` items gain `low`. Their `location` takes a section name (ignoring capitals) or id, and `show` gives the section name. The default is the first section.
- A new `section` type supports add (`name`), edit (`match`, `name`, `position` from 1) and delete (`match`, plus `moveTo` when it holds items).
- `show` lists the sections in order.
- `to-list` follows step 2 and its answer names what was left off and where it is. `"all": true` adds everything.
- Existing commands keep working. `CLAUDE.md` is updated to match.

## iPhone

It shows each item's section name and offers the user's sections when adding, editing or moving shopping. It has no section editing, Running low button or put-away sheet. Recipes follow the same at-home rule, and a message lists what was left off.

The iPhone app cannot be built on this Linux machine, so that part needs a build on a Mac before it is relied on.

## Data

- Sections have an id and a name. The first four ids are `fridge`, `freezer`, `pantry` and `spices`, so existing items need no conversion.
- Sections, remembered places and the running-low mark are saved in the existing text format. Data saved before this change loads with the four starting sections and nothing running low.
- An item pointing to a missing section is shown in the first one, never hidden.
- The rules live in `sharedLogic`, so the screens, the connector and the iPhone app agree.
- Open forms keep the existing protection from connector changes. If a form's section was deleted meanwhile, an existing item follows its section's items, and a new one goes to the first section.

## Testing

Write tests first for: loading old data, saving and reloading, section names, order and deletion, running low, put away, remembered places, name matching, the at-home rule, search and every new command. Check the screens in light and dark on the Android app if a device is available.

## Left to the builder

Exact wording, spacing, icons from the existing set, and how the code is split. Step 1 ships and works before step 2 starts.
