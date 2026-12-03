# Commands & Configuration

## Commands

All require permission level 2. `<entity>` accepts any entity selector.

- `/quest_api give_tag <entity> <tag>` - assign a quest tag directly (testing)
- `/quest_api open_gui <entity>` - open the quest GUI for that entity
- `/quest_api list_pools` - list every loaded quest and tag
- `/quest_api spawn <entity_type> <tag>` - summon an entity and give it a tag in one step
- `/quest_api reset <entity> [player]` - forget everything the player did with that entity (defaults to you)
- `/quest_api reset_all_data [player]` - wipe the player's entire `PlayerQuestData`: active progress on
  every entity plus the full completed-quest history (defaults to you). Doesn't touch any entity's own
  quest component, so an entity a player already completed quests on still remembers that separately
- `/quest_api force_complete <entity> <quest_id> [player]` - grant a quest's rewards directly, skipping
  progress (testing). Reward choice pools and target-item rewards are left unfulfilled
- `/quest_api place_structure <structure_id> [distance] [max_pieces]` - builds a structure or template
  about `distance` blocks (default 150) from where you stand, with the same rules as `find_structure`'s
  [`place_structure`](03-tasks.md#placing-a-structure). Tells you the position when it is done (testing)
- `/quest_api reload` - points you at vanilla's own `/reload`, which is what actually reloads quest data

## Configuration

In-game via Cloth Config (Mod Menu), or by editing the config files directly. Split into two files
under `config/quest_api/` - functional-server (server-side gameplay logic) and visual-client
(client-only rendering/display). Mod Menu's config button opens the visual-client one; the
functional-server file is meant to be edited directly, the same as any other server-side config.

**Functional-server** (`config/quest_api/functional-server.json5`)

| Option | Default | Notes |
|---|---|---|
| `villager_trade_xp_enabled` | `true` | Villagers gain trading XP when a player claims rewards |
| `villager_trade_xp_per_tier` | `5` | Trading XP per tier (`tier * this`) |
| `hit_cooldown_enabled` | `true` | Hitting a giver cancels your quest and puts them on cooldown |
| `hit_cooldown_minutes` | `5` | How long a hit giver refuses interaction |
| `show_quest_coordinates` | `false` | Show giver coordinates in the Quest Journal (always shown to players in creative mode, regardless of this setting) |
| `teleport_to_quest_entity_enabled` | `false` | Let players teleport to a quest giver from the Journal once that quest's tasks/requirements are met (always on in a dev workspace, which also skips the completion check; creative mode skips just the completion check) |
| `finish_quest_fireworks_enabled` | `true` | Firework burst on claiming rewards |
| `accept_quest_sound` | `minecraft:block.note_block.chime` | Default accept sound, lowest priority of the three - see [Quests, Tags & Assignments](01-quests-and-tags.md) |
| `finish_quest_sound` | `minecraft:entity.player.levelup` | Default claim sound, lowest priority of the three |
| `show_all_quests` | `true` | Show all quest tiers at once, with not-yet-unlocked ones marked locked. Off = only the tier you've reached is shown |
| `entity_sync_radius` | `32.0` | How close a player has to be to a quest-giving entity/block, in blocks, before its marker/overworld text/quest state syncs to that player. |
| `interaction_range` | `8.0` | How close a player has to be to a quest giver, in blocks, to open its menu or accept, claim and dismiss quests, pick line choices or use the merchant button. Quest blocks are measured from their center. Independent of `entity_sync_radius` |

**Visual-client** (`config/quest_api/visual-client.json5`)

| Option | Default | Notes |
|---|---|---|
| `text_typewriter_enabled` | `true` | Reveal quest text (the description pane, and overworld text) one character at a time the first time it's shown |
| `text_typewriter_speed_ms` | `30` | Milliseconds per character |
| `hud_messages_enabled` | `true` | Show short fading HUD messages above the hotbar for quest events instead of posting them in chat |
| `quest_marker_height_offset` | `0.6` | Extra height the quest state marker floats above the entity's own hitbox top |
| `quest_marker_scale` | `0.4` | Render scale of the quest state marker |
| `delivery_item_height_offset` | `0.6` | Extra height the floating bring-item icon sits above the entity's own hitbox top |
| `delivery_item_scale` | `0.5` | Render scale of the floating bring-item icon |
| `quest_marker_shadow_enabled` | `true` | Draw a drop shadow behind the quest state marker |
| `quest_marker_shadow_opacity` | `0.3` | Shadow opacity, `0` invisible to `1` solid black |
| `quest_marker_shadow_offset` | `0.15` | How far the shadow sits down-and-right of the marker |
| `overworld_text_enabled` | `true` | Show a quest giver's overworld text below its marker - see [Overworld text](08-text-icons-and-overworld.md#overworld-text) |
| `overworld_text_marker_gap` | `0.15` | Gap between the bottom of the marker and the top of the overworld text |
| `overworld_text_fade_ms` | `1000` | How long the overworld text takes to fade out once its visible time is up. `0` disables the fade (hides instantly) |
| `overworld_text_outline_enabled` | `true` | Draw a thin black outline around the overworld text |
| `overworld_text_outline_thickness` | `0.6` | Thickness of that outline - values above ~1 get noticeably thick |
| `overworld_text_outline_opacity` | `0.5` | Opacity of that outline, `0` invisible to `1` solid black |
