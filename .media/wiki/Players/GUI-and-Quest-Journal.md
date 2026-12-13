# GUI and Quest Journal

## Quest screen

Right-click a quest giver to open its quest screen. Press J (rebindable) to open the **Quest Journal**.

If you move farther than `interaction_range` + 1 block from the giver while its quest window is open, the window closes by itself and you see "You're too far away." The Journal stays open.

A quest name that is too long for its box scrolls back and forth while you hover over it. A completed repeatable quest shows "Refreshes in X minute(s)" in its detail pane until `repeat_after_days` is up. These are real-world minutes, assuming normal tick speed.

## Quest Journal

The Journal lists every quest you have in progress or have ever completed, across all quest givers.

- A checkmark shows the state: white for in progress, green for completed.
- Click a row to see its giver, tasks, rewards and requirements in the detail pane. Click again to close the pane.
- Tasks, requirements and rewards are shown as rows of icons. Hover an icon for its full text. A quest with no requirements skips that section.
- A completed quest shows its tasks and rewards as done. Progress is not tracked once a quest is complete.
- An active quest with more than one stage shows "Stage X/Y" above its tasks.

The checkbox works like the one in the giver's quest screen. Click the checkbox of an active quest, then confirm, to cancel it. Cancelling works even when the giver isn't loaded.

Next to the giver preview is a row of small buttons:

- **Favorite**: always shown and always first. You can favorite as many quests as you like, unless the server sets `journal_max_favorites`. Favorites are listed at the top, sorted by name. A favorite disappears once its quest is no longer in your journal, for example after you cancel it.
- **Coordinates**: only shown when `show_quest_coordinates` is on. Hover to see the coordinates and dimension.
- **Teleport**: only shown when `teleport_to_quest_entity_enabled` is on. It is available once the quest is active and all its tasks and requirements are met. It takes you back to the giver to turn in the quest.

Buttons that don't apply right now are left out, so the row never has gaps.

### Searching

The search bar at the top matches quest names as plain text, case-insensitive. For more specific searches, use `key:[value,value];key:[value]` segments. Segments are combined with AND. Values inside one key are combined with OR.

```
mod_id:[quest_api,test];tier:[1,2,3];status:[completed,accepted];entity_id:[minecraft:villager,testmod:knight];quest_id:[quest_api:fishing]
```

| Key | Matches against |
|---|---|
| `mod_id` | The namespace of the quest id |
| `tier` | The quest's tier |
| `status` | `accepted` (in progress) or `completed` |
| `entity_id` | The giver's entity type. Defaults to `minecraft:` if no namespace is given |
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
