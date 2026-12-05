# Commands and Configuration

## Commands

All commands need permission level 2. `<entity>` accepts any entity selector.

| Command | What it does |
|---|---|
| `/quest_api give_tag <entity> <tag>` | Assigns a quest tag directly. Useful for testing |
| `/quest_api open_gui <entity>` | Opens the quest screen of that entity |
| `/quest_api list_pools` | Lists every loaded quest and tag |
| `/quest_api spawn <entity_type> <tag>` | Summons an entity and gives it a tag in one step |
| `/quest_api reset <entity> [player]` | Forgets everything the player did with that entity. Defaults to you |
| `/quest_api reset_all_data [player]` | Wipes the player's whole quest data: active progress on every entity and the full completed history. Defaults to you. An entity keeps its own quest data, so it still remembers quests a player completed on it |
| `/quest_api force_complete <entity> <quest_id> [player]` | Grants a quest's rewards directly, skipping progress. Reward choice pools and target-item rewards are left unfulfilled |
| `/quest_api place_structure <structure_id> [distance] [max_pieces]` | Builds a structure or template about `distance` blocks from you (default 150). Follows the same rules as [`place_structure`](Structures-Spawning-and-Delivery#placing-a-structure). Tells you the position when it's done |
| `/quest_api reload` | Points you to vanilla's `/reload`, which is what reloads quest data |

## Configuration

You can change the settings in-game with Cloth Config, or edit the files directly. The settings are split into two files under `config/quest_api/`:

- `functional-server.json5` for gameplay logic on the server. Edit it directly.
- `visual-client.json5` for rendering and display on the client. Mod Menu's config button opens this one.

### functional-server.json5

| Option | Default | What it does |
|---|---|---|
| `villager_trade_xp_enabled` | `true` | Villagers gain trading XP when a player claims rewards |
| `villager_trade_xp_per_tier` | `5` | Trading XP per tier (`tier * this`) |
| `hit_cooldown_enabled` | `true` | Hitting a giver cancels your quest and puts the giver on cooldown |
| `hit_cooldown_minutes` | `5` | How long a hit giver refuses interaction |
| `show_quest_coordinates` | `false` | Shows giver coordinates in the Journal. Always shown in creative mode |
| `teleport_to_quest_entity_enabled` | `false` | Lets players teleport to a giver from the Journal once the quest's tasks and requirements are met. Always on in a dev workspace, which also skips the completion check. Creative mode skips only the completion check |
| `finish_quest_fireworks_enabled` | `true` | Firework burst when rewards are claimed |
| `accept_quest_sound` | `minecraft:block.note_block.chime` | Default sound on accept. Lowest priority, see [Entity Assignments](Entity-Assignments#sound-priority) |
| `finish_quest_sound` | `minecraft:entity.player.levelup` | Default sound on claim. Lowest priority |
| `show_all_quests` | `true` | Shows all tiers at once, with locked ones marked. When off, only the tier you reached is shown |
| `entity_sync_radius` | `32.0` | How close a player has to be, in blocks, before a giver's marker, overworld text and quest state sync to that player |
| `interaction_range` | `8.0` | How close a player has to be, in blocks, to open a giver's menu or accept, claim or dismiss quests. Quest blocks are measured from their center. Independent of `entity_sync_radius` |
| `journal_max_completed_entries` | `250` | How many finished quests the Quest Journal lists, newest first. Favorites are always listed |

### visual-client.json5

| Option | Default | What it does |
|---|---|---|
| `text_typewriter_enabled` | `true` | Reveals quest text one character at a time the first time it's shown |
| `text_typewriter_speed_ms` | `30` | Milliseconds per character |
| `hud_messages_enabled` | `true` | Shows quest events as HUD text (More RPG Library HUD, movable in the HUD layout) |
| `quest_marker_height_offset` | `0.6` | Extra height of the marker above the entity's hitbox top |
| `quest_marker_scale` | `0.4` | Render scale of the marker |
| `delivery_item_height_offset` | `0.6` | Extra height of the floating delivery icon above the hitbox top |
| `name_tag_icon_gap` | `0.35` | When a mob's name tag is visible, the quest marker and bring-item icon move up so they sit at least this far above it |
| `delivery_item_scale` | `0.5` | Render scale of the delivery icon |
| `quest_marker_shadow_enabled` | `true` | Draws a drop shadow behind the marker |
| `quest_marker_shadow_opacity` | `0.3` | Shadow opacity, from `0` (invisible) to `1` (solid black) |
| `quest_marker_shadow_offset` | `0.15` | How far the shadow sits down and right of the marker |
| `overworld_text_enabled` | `true` | Shows a giver's overworld text below its marker |
| `overworld_text_marker_gap` | `0.15` | Gap between the marker and the overworld text |
| `overworld_text_fade_ms` | `1000` | How long the overworld text takes to fade out. `0` hides it instantly |
| `overworld_text_outline_enabled` | `true` | Draws a thin black outline around the overworld text |
| `overworld_text_outline_thickness` | `0.6` | Thickness of that outline. Values above about 1 get thick |
| `overworld_text_outline_opacity` | `0.5` | Opacity of that outline, from `0` to `1` |
