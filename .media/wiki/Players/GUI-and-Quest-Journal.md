# GUI and Quest Journal

## Quest screen

Right-click a quest giver to open its quest screen. If the giver has more than one quest you see the **quest list** first, a click on a row opens the quest. With a single quest it opens right away.

The row shows the state of a quest:

- No icon: open, you can accept it.
- White checkmark: accepted.
- Green checkmark: completed.
- Red cross: failed, you can't take it again.
- Lock: you can't accept it yet.

An open quest shows its description, requirements, conditions and tasks at the top and the rewards below. Conditions are rules to keep, breaking one fails the quest. Hover a condition about certain entities, items, blocks, effects or spells to see them as icons. **Accept** turns into **Abandon** once you have the quest, abandoning asks you to confirm. **Claim Rewards** lights up when every task is done and all rewards are chosen. **Quest List** or Escape takes you back to the list.

Some rewards let you pick:

- Rewards in a framed slot are a choice. The number in front shows how many you picked and how many you can pick, for example 1/2. You can choose as soon as you have accepted the quest. Right-click takes a choice back.
- Some rewards need an item from your inventory, for example the armor that gets an enchantment. A window with all fitting items opens, choose one there. Quests that ask for items work the same way.
- If the rewards don't fit, scroll with the mouse wheel or use the arrows.

If you move farther than `interaction_range` + 1 block from the giver while its quest window is open, the window closes by itself and you see "You're too far away." The Journal stays open.

A quest name that is too long for its box scrolls back and forth while you hover over it. A completed repeatable quest shows "Refreshes in X minute(s)" in its text until `repeat_after_days` is up. These are real-world minutes, assuming normal tick speed.

### Trading and quests

Villagers and wandering traders with quests have two tabs above the window, one for trading and one for quests. The bright one is the window you are in, click the other one to switch.

## Quest Journal

Press J (rebindable) to open the **Quest Journal**. It lists every quest you have in progress or have ever completed, across all quest givers.

- A checkmark shows the state: white for in progress, green for completed. Favorites show a star instead.
- Click a row to open the quest with its giver, tasks, requirements and rewards. **Quest List** or Escape takes you back, J closes the Journal.
- Hover an icon for its full text. A quest with no requirements skips that section.
- A completed quest shows its tasks and rewards as done. Progress is not tracked once a quest is complete.
- An active quest with more than one stage shows "Stage X/Y" above its tasks.
- The coordinates and dimension of the giver are part of the text when `show_quest_coordinates` is on or you are in creative mode.
- Rewards are only shown here. Choose and claim them at the giver.

**Dismiss** cancels an active quest after you confirm. This works even when the giver isn't loaded.

Below the picture of the giver is a row of small buttons:

- **Favorite**: always shown and always first. You can favorite as many quests as you like, unless the server sets `journal_max_favorites`. Favorites are listed at the top, sorted by name. A favorite disappears once its quest is no longer in your journal, for example after you cancel it.
- **Track**: only shown for quests in progress, right next to the favorite button. A click puts the quest on your HUD, another click takes it off. Only one quest is tracked at a time, tracking another one replaces it.
- **Teleport**: only shown when `teleport_to_quest_entity_enabled` is on. It is available once the quest is active and all its tasks and requirements are met. It takes you back to the giver to turn in the quest.

Buttons that don't apply right now are left out, so the row never has gaps.

### Quest tracker

The tracked quest is shown as a panel on the right side of the screen. It lists up to three open tasks, the one you made progress on last comes first and its icon is shown in the frame on the left. A `+N` tells you how many more tasks are open, finished tasks disappear from the list. A quest with a time limit also shows how much time is left.

The bar at the bottom shows the progress of the whole quest and the box next to it counts the finished tasks. A quest with only one task shows its own count there, for example 3/8. Names that are too long scroll sideways.

When every task is done a bookmark appears below the icon and the panel tells you which giver to return to. It disappears when you claim the rewards, cancel the quest or discard it.

A quest is only tracked once you click the button yourself, accepting one does not track it. Position and size of the panel are set in the More RPG Library HUD config (Mod Menu, category Tracker). `show_quest_tracker` in `visual-client.json5` hides the panel for good.

### Filtering and sorting

The Filter button in the Journal and in the quest screen opens a list of options.

- **Status**: show only quests with the chosen states. Several can be on at once.
- **Favorites** (Journal only): show only favorites. Works together with the status options.
- **Ascending** and **Descending**: sort by quest name. Click the active one again to go back to the normal order. In the Journal, favorites stay at the top.

### Searching

The search bar above both lists matches quest names as plain text, case-insensitive. For more specific searches, use `key:[value,value];key:[value]` segments. Segments are combined with AND. Values inside one key are combined with OR.

```
mod_id:[quest_api,test];tier:[1,2,3];status:[completed,accepted];entity_id:[minecraft:villager,testmod:knight];quest_id:[quest_api:fishing]
```

| Key | Matches against |
|---|---|
| `mod_id` | The namespace of the quest id |
| `tier` | The quest's tier |
| `status` | `accepted` (in progress), `completed` or `failed`. The quest screen also knows `open` and `locked` |
| `entity_id` | The giver's entity type. Journal only. Defaults to `minecraft:` if no namespace is given |
| `quest_id` | The full quest id |

`quest_pool` is not supported. The pool a quest came from is not tracked once it is accepted or completed.

### Completion history

Completed quests are stored once per quest id in the player's save data. Completing a repeatable quest again updates that entry's timestamp, so it doesn't add a new row. The history is capped at 2000 distinct completed quests. The oldest-touched entries are removed first.

## Kill markers

Mobs that count for an open entity kill task get a kill marker above their head. The task's filters for mob type, dimension, biome, structure and attributes are checked. The marker does not check the weapon, spells, distance or status effects.

- Only the 64 nearest matching mobs get a marker.
- A marker can take up to 1 second to appear.
- Markers are not drawn through walls.
- The range is `entity_sync_radius`.
- `kill_marker_enabled` in `visual-client.json5` turns them off.

## HUD messages

Some quest events show a short text on the shared HUD of More RPG Library instead of a chat message. It fades in, stays for about 3 seconds and fades out again.
You can move it and change its size in the HUD layout (press K for the RPG Hub, then Move HUD), or turn it off there under "Quest messages". Quest API has no setting for this anymore. More RPG Library turns this source off by itself, listed as `quest_api:messages` under `disabled_text_sources` in its HUD config.
If several messages come in at once, they wait their turn. The warning about an angry quest giver goes first.

HUD messages are shown when:

- All of a quest's tasks are completed. The message tells you which giver to return to.
- You hit a quest giver and its interaction cooldown starts. Repeated hits during the cooldown don't show it again. See [Commands and Configuration](Commands-and-Configuration).
