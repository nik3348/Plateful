# Connector: tell an AI agent to change the app

Status: built and working on the phone. Changes queued with the app closed arrived in one
sync after about 13 minutes. Turning Tailscale off and on has not been tried.

## Why

Typing recipes on a phone is slow. The user tells an agent on their always-on machine
"add this recipe" or "plan the curry for Tuesday", and the app updates whenever the
phone is on Tailscale.

**Goals:** read everything in the app; add, edit and delete recipes, planned meals,
shopping, fridge items and reminders; change the main settings.

**Not included:** iPhone, public hosting, a separate MCP server, the Claude phone app,
swipe settings, "Reset app data" (phone only).

**It fails if:** a change is applied twice or half applied, the wrong item is deleted, or
app data leaves the user's own devices.

## Approaches

1. **App fetches changes over Tailscale (planned).** A small service on the machine holds
   changes; the app collects them. No Wireless debugging. Changes wait if the phone is away.
   Costs: a service to run, and the app gains internet permission.
2. **Push over adb, extending `plateful-add` (picked first, then dropped).** Nothing to host,
   but on 2026-12-27 adb over Tailscale connected about once in a dozen tries, then dropped,
   while Tailscale itself stayed up.
3. **Public mailbox plus a real MCP connector.** Works from any Claude app, but puts data
   online and needs a login. Not needed.

## How it behaves

- `./plateful '<json>'` queues one change, or a list of them, and returns at once.
  `./plateful status` shows the phone's answers. `./plateful show` prints the app's contents as last
  sent, with their age.
- The app syncs when opened, every 10 seconds while open, and about every 15 minutes in the
  background (Android may delay this). A reminder due sooner than that needs the app opened.
- It syncs only while a VPN is active, so nothing is sent to a stranger's network when
  Tailscale is off.
- Each change is checked in full, then applied whole or refused with a reason. It is never
  applied twice.
- Items are found by id or exact name, ignoring case. No match or several: refused, listing
  candidates with ids.
- Deleting returns the full deleted item so it can be put back. The agent confirms first
  unless the user clearly named the item.
- The service listens only on the machine's Tailscale address and requires a token. Address
  and token live in a git-ignored file read at build time: this repo is public. A build
  without that file has the connector off.
- `plateful-add` and its receiver are removed.

## Commands

Omitted fields on `edit` stay as they are. `match` is an id or exact name.

| `do` | Fields |
|---|---|
| `add` | `type` plus the fields below |
| `edit` | `type`, `match`, any fields below |
| `delete` | `type`, `match` |
| `plan` | `recipe` (id or name), `date`, `slot` |
| `unplan` | `date`, `slot` |
| `to-list` | `recipe`, or `days` (1 to 31) for all planned meals |
| `settings` | any of `skin`, `darkMode`, `accent`, `pattern`, `quietHours`, `expiryNotifications` |

| `type` | Fields (first is required on add) |
|---|---|
| `recipe` | `name`, `ingredients` [{`name`, `qty`}], `steps` [text] |
| `shopping` | `name`, `qty`, `checked` (edit only) |
| `fridge` | `name`, `qty`, `expiry` (date or empty), `location`: fridge (default), freezer, pantry |
| `reminder` | `name`, `time` (required on add), `repeat`: empty, daily, weekdays, weekly, monthly; `day`: mon to sun for weekly, 1 to 31 for monthly, otherwise the day it is applied; `mode`: banner (default), badge, buzz, silent; `on`, `done` (edit only) |

Dates are real `YYYY-MM-DD` dates, times `HH:MM`, slots breakfast, lunch or dinner.
Skins: modern, kraft, cookbook, jars, classic. Accents: indigo, forest, cyber, sunset.
Patterns: grid, plain, dots. Adding a recipe whose name exists is refused.
