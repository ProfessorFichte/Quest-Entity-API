# Commands and Configuration

## Commands

All commands need permission level 2. `<entity>` accepts any entity selector.

| Command | What it does |
|---|---|
| `/quest_api give_tag <entity> <tag>` | Assigns a quest tag directly. Useful for testing. Tags are suggested |
| `/quest_api spawn <entity_type> <tag>` | Summons an entity and gives it a tag in one step. Tags and entity types are suggested |
| `/quest_api spawn_quest <entity_type> <quest_id>` | Summons a giver that only offers that quest. It skips prerequisites, tier locks and the target check when offering. Quest IDs are suggested. Villagers become nitwits, so right-clicking one opens the quest window directly. The giver survives a reload. Delivery quests still need a target within 64 blocks when accepted, unless they spawn one. The root quest of a quest line can't be used |
| `/quest_api reset <entity> [player]` | Forgets everything the player did with that entity. Defaults to you |
| `/quest_api track <entity> <quest_id> [player]` | Tracks an active quest of that player on the HUD. Defaults to you |
| `/quest_api untrack [player]` | Stops tracking. Defaults to you |
| `/quest_api reset_all_data [player]` | Wipes the player's whole quest data: active quests, the full completed history and favorites. Defaults to you. Givers forget the player too (completed quests, hit cooldown, group). Loaded givers are updated at once, others as soon as the player comes near them. A hit cooldown on a giver that isn't loaded lasts until it runs out |
| `/quest_api force_complete <entity> <quest_id> [player]` | Grants a quest's rewards directly, skipping progress. Reward choice pools and target-item rewards are left unfulfilled |
| `/quest_api force_complete_all [player]` | Completes all accepted quests at once and grants their rewards. Choice rewards and item choices are skipped, as with `force_complete`. Quests of givers that aren't loaded stay open, and the message counts them |
| `/quest_api place_structure <structure_id> [distance] [max_pieces]` | Builds a structure or template about `distance` blocks from you (default 150). Follows the same rules as [`place_structure`](Structures-Spawning-and-Delivery#placing-a-structure). Tells you the position when it's done |

## Configuration

You can change the settings in-game with Cloth Config, or edit the files directly. The settings are split into two files under `config/quest_api/`:

- `functional-server.json5` for gameplay logic on the server. Edit it directly.
- `visual-client.json5` for rendering and display on the client. Dedicated servers don't create this file.

Mod Menu's config button (on Fabric) and the mod list in NeoForge open a choice between "Client settings" and "Server settings". Server settings apply to single player and self-hosted worlds only. On someone else's server, that server's `functional-server.json5` counts.

### functional-server.json5

| Option | Default | What it does |
|---|---|---|
| `villager_trade_xp_enabled` | `true` | Villagers gain trading XP when a player claims rewards |
| `villager_trade_xp_per_tier` | `5` | Trading XP per tier (`tier * this`) |
| `hit_cooldown_enabled` | `true` | Hitting a giver cancels your quest and puts the giver on cooldown |
| `hit_cooldown_minutes` | `5` | How long a hit giver refuses interaction |
| `hit_witnesses_enabled` | `true` | Quest villagers and wandering traders that can see you hit someone refuse you new quests for the same time as the hit cooldown. Quests you already accepted from them stay |
| `hit_witness_radius` | `16.0` | How close, in blocks, a witness has to be to see a hit |
| `show_quest_coordinates` | `false` | Shows giver coordinates in the Journal. Always shown in creative mode |
| `teleport_to_quest_entity_enabled` | `false` | Lets players teleport to a giver from the Journal once the quest's tasks and requirements are met. Always on in a dev workspace, which also skips the completion check. Creative mode skips only the completion check |
| `finish_quest_fireworks_enabled` | `true` | Firework burst when rewards are claimed |
| `accept_quest_sound` | `minecraft:block.note_block.chime` | Default sound on accept. Lowest priority, see [Entity Assignments](Entity-Assignments#sound-priority) |
| `finish_quest_sound` | `minecraft:entity.player.levelup` | Default sound on claim. Lowest priority |
| `show_all_quests` | `true` | Shows all tiers at once, with locked ones marked. When off, only the tier you reached is shown |
| `entity_sync_radius` | `32.0` | How close a player has to be, in blocks, before a giver's marker, overworld text and quest state sync to that player |
| `interaction_range` | `8.0` | How close a player has to be, in blocks, to open a giver's menu or accept, claim or dismiss quests. Quest blocks are measured from their center. Independent of `entity_sync_radius` |
| `journal_max_completed_entries` | `250` | How many finished quests the Quest Journal lists, newest first. Favorites are always listed |
| `journal_max_favorites` | `0` | How many quests a player can favorite in the Quest Journal. 0 means no limit. Quests that are gone from the journal do not count |
| `max_quest_mobs_per_player` | `24` | Most quest mobs from `spawn_while_active` that can be alive for one player at once, across all quests and mob categories, on top of the vanilla limit per category. `0` means only the vanilla limit applies |

### visual-client.json5

| Option | Default | What it does |
|---|---|---|
| `text_typewriter_enabled` | `true` | Reveals quest text one character at a time the first time it's shown |
| `text_typewriter_speed_ms` | `30` | Milliseconds per character |
| `quest_marker_height_offset` | `0.6` | Extra height of the marker above the entity's hitbox top |
| `quest_marker_scale` | `0.4` | Render scale of the marker |
| `delivery_item_height_offset` | `0.6` | Extra height of the floating delivery icon above the hitbox top |
| `name_tag_icon_gap` | `0.35` | When a mob's name tag is visible, the quest marker and bring-item icon move up so they sit at least this far above it |
| `delivery_item_scale` | `0.5` | Render scale of the delivery icon |
| `quest_marker_shadow_enabled` | `true` | Draws a drop shadow behind the marker |
| `quest_marker_shadow_opacity` | `0.3` | Shadow opacity, from `0` (invisible) to `1` (solid black) |
| `quest_marker_shadow_offset` | `0.05` | How far the shadow sits down and right of the marker |
| `overworld_text_enabled` | `true` | Shows a giver's overworld text below its marker. Client setting only. When it's off, no overworld text is shown, whatever `render_message` says |
| `overworld_text_marker_gap` | `0.15` | Gap between the marker and the overworld text |
| `overworld_text_fade_ms` | `1000` | How long the overworld text takes to fade out. `0` hides it instantly |
| `overworld_text_shadow_enabled` | `true` | Draws a shadow behind the overworld text, so it stays readable over any background |
| `overworld_text_shadow_offset` | `0.6` | Offset of that shadow, down and to the right. Keep it small, values above about 1 detach it from the text |
| `overworld_text_shadow_opacity` | `0.5` | Opacity of that shadow, from `0` (invisible) to `1` (solid black) |
| `show_quest_tracker` | `true` | Shows the tracked quest as a panel on the HUD |
| `kill_marker_enabled` | `true` | Draws a kill marker over mobs that count for an open entity kill task. Range follows `entity_sync_radius` |
