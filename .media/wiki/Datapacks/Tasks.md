# Tasks

Every task takes these optional fields:

- `texture_override_id`: a custom icon, see [Text, Icons and Overworld](Text-Icons-and-Overworld#icon-overrides)
- `task_order`: see [Task Completion Modes](Task-Completion-Modes)
- `choice_group`: see [Task Completion Modes](Task-Completion-Modes#choice-groups)

Some task types put their narrowing fields inside a `filters` object, or in `mob_drop_filters` and `chest_loot_filters` for `conditional_drop`. The core fields are "what to do" and "how much". The filters are the conditions.

Fields that can match more than one value (`entity_ids`, `entity_tags`, spell IDs, pools and schools, `effect_ids`) accept a single value or a JSON array:

```json
"entity_ids": "minecraft:zombie"
```
```json
"entity_ids": ["minecraft:zombie", "minecraft:husk"]
```

## Task types

| Type | Fields |
|---|---|
| `quest_api:entity_kill` | Core: `amount`, at least one of `entity_ids` or `entity_tags`, `provides_map`, optional `spawn_while_active` (see [Structures, Spawning and Delivery](Structures-Spawning-and-Delivery#spawning-mobs-while-the-quest-is-active)). In `filters`: `damage_types`, `in_structure`, `in_biome` or `in_biome_tag`, `in_dimension`, `min_range` and `max_range`, `required_item_id` or `required_item_tag`, `required_effect_on_killed` or `required_effect_on_killer`, `required_attribute_id` with `min_attribute_value` or `max_attribute_value`, `entity_predicate`, `villager_filter_data` (see [Task Filters and Quest Items](Task-Filters-and-Quest-Items)). Spell Engine: `in_spell_ids`, `in_spell_pools`, `in_spell_schools`. Dungeon Difficulty: `min_power_level` |
| `quest_api:find_structure` | Core: `structure_id`, `provides_map`, optional `place_structure` (see [Structures, Spawning and Delivery](Structures-Spawning-and-Delivery#placing-a-structure)). In `filters`: `max_distance` (default 10000), `min_power_level`. Counts anywhere inside a piece of the structure, not only near its start. `max_distance` only applies if the structure can generate in the quest giver's dimension. If it can only generate in another dimension (e.g. a fortress for an Overworld villager), the quest is offered without a distance check |
| `quest_api:bring_item` | One of `item_id`, `quest_item` or `item_tag` (item tag without `#`, any member counts, e.g. `minecraft:wool`). `amount` (1). Optional `has_component`, `item_predicate`, see [Task Filters and Quest Items](Task-Filters-and-Quest-Items). The item is consumed when rewards are claimed. The quest screen lets the player choose which stacks to hand in |
| `quest_api:deliver_item` | One of `item_id` or `quest_item`. `amount` (1). Optional `target_count` (1), `has_component`, `item_predicate`, `villager_filter_data`, `entity_predicate`, `spawn_entity`, `on_target_lost`. At least one of `target_entity_ids` or `target_entity_tags`. Delivered by right-clicking the target, the items are used up on delivery, see [Structures, Spawning and Delivery](Structures-Spawning-and-Delivery#delivering-items) |
| `quest_api:blocks_traveled` | `distance` |
| `quest_api:item_used` | `item_id`, `amount` (1). Counts right-click uses, like eating, shooting a bow, using bone meal on a crop or planting a carrot. Clicks that do nothing don't count |
| `quest_api:brew_potion` | `potion_id`, `amount` (1). Credited to any player within 8 blocks of the brewing stand |
| `quest_api:mine_block` | `amount` (1). One of `block_id` or `block_tag` |
| `quest_api:harvest_crops` | `amount` (1). Optional `crop_id` or `crop_tag` (default `#minecraft:crops`). Only fully grown crops count. Optional `in_biome` or `in_biome_tag` |
| `quest_api:plant_crops` | `amount` (1). Optional `crop_id` or `crop_tag` (default `#minecraft:crops`), both are block ids, so wheat seeds are `minecraft:wheat`. Counts every crop the player plants, also on a spot that was harvested before. Optional `in_biome` or `in_biome_tag` |
| `quest_api:trade_with_villager` | `amount` (1). Optional `villager_filter_data` with a list of `profession_ids`, biomes or a minimum `trading_level`, see [Task Filters and Quest Items](Task-Filters-and-Quest-Items). Every single trade counts, so buying five times in one go is five trades. Wandering traders don't count |
| `quest_api:fishing` | `amount` (1). Optional `fish_id` or `fish_tag` (default `#minecraft:fishes`). Optional `in_biome` or `in_biome_tag`, checked at the bobber's position |
| `quest_api:anvil_repair` | `amount` (1). Optional `result_item_id` or `result_item_tag`. Only counts an anvil use that actually repaired damage |
| `quest_api:smithing` | `amount` (1). Optional `result_item_id` or `result_item_tag` |
| `quest_api:crafting` | `amount` (1). Optional `result_item_id` or `result_item_tag`. Any craft method |
| `quest_api:enchanting` | `amount` (1). Optional `enchantment_id`. Enchanting Table only |
| `quest_api:apply_status_effect` | Core: `amount` (1), optional `effect_ids`. In `filters`: `min_amplifier`, `target` (`self`, `others` or `either`) |
| `quest_api:deal_damage_amount` | Core: `amount` (total damage, not hits). In `filters`: `entity_ids` or `entity_tags`, `damage_types`, Spell Engine `in_spell_ids`, `in_spell_pools`, `in_spell_schools` |
| `quest_api:do_healing_amount` | Core: `amount` (total healing). In `filters`: `entity_ids` or `entity_tags`, Spell Engine `in_spell_ids`, `in_spell_pools`, `in_spell_schools`, `heal_target` (`self`, `others` or `either`). Self-healing always counts. Healing others needs Spell Engine |
| `quest_api:visit_biome` | `amount` (distinct biomes, 1). Optional `biome_id`, `biome_tag`, `biome_ids`, `min_power_level`. A `biome_tag` like `minecraft:is_nether` with amount 1 works as "enter the Nether" |
| `quest_api:raid_complete` | `amount` (1). Optional `min_raid_level`. Credited to players within 32 blocks of the raid center |
| `quest_api:trial_spawner_complete` | `amount` (1). Optional `ominous` (omit for either). Credited to players within 32 blocks |
| `quest_api:conditional_drop` | Core: one of `item_id` or `quest_item`, `amount` (1). Two optional blocks, `mob_drop_filters` and `chest_loot_filters`. See [Conditional Drops](Conditional-Drops) |
| `spell_engine:spell_cast` | Spell Engine. `amount` (1). Optional `spell_ids`, `spell_pools`, `spell_schools`. Only actively cast spells count; passive procs (triggers) do not, but their damage and kills still count for spell filters |
| `spell_engine:spell_bind` | Spell Engine. `amount` (1). Optional `spell_pool` and `spell_ids`. Counts each spell bound at the Spell Binding Table. If both are set, the spell has to match both |
| `spell_engine:spell_pool_complete` | Spell Engine. `amount` (1). Optional `spell_pool`. Counts a spellbook being fully bound for a pool |
| `quest_api:quest_line_choice` | `line_options`, see [Quest Paths and Quest Lines](Quest-Paths-and-Lines#quest-lines) |

## Provides a map

`provides_map` is on `find_structure`, and on `entity_kill` with `in_structure`. On accept, the player gets a treasure map to the nearest instance of that structure. It is given once per quest and task, even after a decline and re-accept. If no instance is in range, the quest still starts, just without a map.

## Credit for teammates

`entity_kill` also credits other players on your scoreboard team within 32 blocks who have the same quest active. `raid_complete` and `trial_spawner_complete` credit every nearby player with the quest active, since there is no single killer. All other tasks credit only the acting player.
