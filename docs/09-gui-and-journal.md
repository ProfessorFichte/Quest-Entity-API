# GUI, Quest Journal & HUD Messages

## GUI

Right-click a quest entity to open the quest screen (villagers/wandering traders get a button on
their trade screen instead). The exclamation mark above a giver is red and bobbing when quests are
available, grey while one's in progress, and green when a completed quest is ready to claim. Press J
(rebindable) to open the **Quest Journal** - see below.

Regular players only see the quests the giver currently offers them. Operators (permission level 2)
see every quest of the giver's pools, including ones locked by tier, line, `required_mod` or
cooldown - accepting those is still refused by the server.

A quest name too long for its box scrolls back and forth while you hover over it. A completed
repeatable quest's detail pane shows "Refreshes in X minute(s)" (real-world minutes, assuming
normal tick speed) until `repeat_after_days` is up.

## Quest Journal

An overview of every quest you have in progress or have ever completed, across every quest-giver -
press J (rebindable) to open it. Each row shows a checkmark (white = in progress, green =
completed) and the quest's name; click a row to see its giver, tasks, rewards, and requirements in
the detail pane on the right (click it again to close the detail pane). A completed quest's
tasks/rewards are shown fully done rather than with live progress, since none is tracked once a
quest is complete (see below).

The detail pane is icon-only, not full text: tasks, requirements, and rewards each render as a row
of icons (wrapping to a new row once it runs out of width) with a completion checkmark badge on
finished tasks - hover any icon for its full description as a tooltip. The quest's own description
works the same way: hover "Show Description" instead of reading a wall of text inline. A quest with
no requirements skips that section entirely.

A row's checkbox works the same as the entity quest GUI's: click an already-selected **active**
quest's checkbox again to raise the same confirm/cancel dialog as dismissing it from its own GUI
(a completed entry's checkbox does nothing on a second click - there's nothing left to undo).
Confirming doesn't require the giver to be loaded (or even alive) at all - `PlayerQuestData` is the
player-side source of truth for "do I have this quest active," so cancelling always works; the
giver's own state only gets cleaned up too when it happens to be reachable. Quest **block** givers
never get that cleanup this way (they're not resolvable by UUID), but the cancel itself still goes
through regardless.

The giver preview reflects a villager's actual profession/outfit (not just the generic unemployed
look), same as its display name showing the profession (e.g. "Farmer") instead of "Villager" once
it has one. Both are a snapshot refreshed opportunistically whenever you're back in the giver's
sync range with the quest still active (see `entity_sync_radius`) - so if a villager's profession
changes while you're not nearby, expect the Journal to catch up the next time you visit it, not
instantly.

Next to the giver preview sits a row of small icon buttons - deliberately an open, "intelligent"
list rather than a fixed set, so a future add-on (reputation, lore, etc.) can register more here
without this screen needing to know about them in advance. A button that doesn't apply right now
(feature disabled, coordinates hidden, teleport not yet unlocked) is skipped entirely rather than
shown greyed out, so the row never has gaps. Currently registered, in order:

- **Favorite** - always shown, always first. Click to pin this quest to the top of the list (only
  one quest can be favorited at a time; favoriting a different one un-favorites the last). Icon
  swaps between `quest_favorite_enabled.png`/`quest_favorite_disabled.png`.
- **Coordinates** - shown only when coordinates are visible for this entry (`show_quest_coordinates`
  config, same as everywhere else). Hover for the actual coordinates and dimension. Not clickable.
- **Teleport** - shown only once `teleport_to_quest_entity_enabled` is on (or you're in a dev
  workspace, which forces every button in this row on regardless of its config, for testing) *and*
  the quest is ACTIVE with every task and requirement already met - this exists to get you back to
  the giver to turn in, not to skip travel-based tasks early. Dev workspace or creative mode also
  skips the completion check itself. Resolves the giver by UUID + dimension like the checkbox-cancel
  above, with the same "must be loaded server-side" limitation.

The search bar at the top filters the list. Plain text matches quest names (case-insensitive,
substring). For anything more specific, use `key:[value,value];key:[value]` segments, ANDed
together (a quest must match every key you give; values within one key are OR'd):

```
mod_id:[quest_api,test];tier:[1,2,3];status:[completed,accepted];entity_id:[minecraft:villager,testmod:knight];quest_id:[quest_api:fishing]
```

| Key | Matches against |
|---|---|
| `mod_id` | The quest id's namespace |
| `tier` | The quest's tier |
| `status` | `accepted` (in progress) or `completed` |
| `entity_id` | The giver's entity type (defaults to `minecraft:` if no namespace is given) |
| `quest_id` | The quest's full id |

`quest_pool` isn't supported - which pool a quest came from isn't tracked once it's accepted or
completed, only which entity assignment is currently live on a loaded entity.

**How completion history works:** unlike in-progress quests (tracked live per entity), a completed
quest is recorded once, keyed by quest id, in the player's own save data - completing the same
repeatable quest again just updates that one entry's timestamp rather than adding a new row, so the
Journal doesn't fill up with duplicates from a quest you've farmed a hundred times. This is capped
at 2000 distinct completed quests as a backstop, oldest-touched evicted first.

## HUD messages

Some quest events show a short, translatable toast centered above the hotbar (like vanilla's own
action bar) instead of a chat message - toggle with `hud_messages_enabled`. At most one is ever
visible: a new one immediately replaces whatever's currently showing. Full opacity for 3 seconds,
then fades out over 1 second.

- All of a quest's tasks completed - tells the player which entity to return to for rewards.
- Hitting a quest giver, the moment its interaction cooldown is applied (not on every repeat hit
  while already on cooldown - see [Configuration](10-commands-and-configuration.md#configuration)'s `hit_cooldown_*` options).
