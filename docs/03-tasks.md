# Task Types

Every task takes an optional `texture_override_id` (see [Icon overrides](08-text-icons-and-overworld.md#icon-overrides)), an
optional `task_order`, and an optional `choice_group` (see [Task completion modes](01-quests-and-tags.md#task-completion-modes)).
A handful of task types also nest their narrowing/optional fields under a `filters` (or, for
`conditional_drop`, `mob_drop_filters`/`chest_loot_filters`) sub-object, keeping the core "what to
do, how much" fields separate from the conditions that gate them - noted below wherever that
applies.

Selector-style fields that can match more than one thing (`entity_ids`, `entity_tags`, spell
id/pool/school filters, `effect_ids`) accept either a bare value or a JSON array in the same field -
write one id for the common single-match case, or a list when you need several:

```json
"entity_ids": "minecraft:zombie"
```
```json
"entity_ids": ["minecraft:zombie", "minecraft:husk"]
```

| Type | Fields |
|---|---|
| `quest_api:entity_kill` | Core: `amount`; at least one of `entity_ids`/`entity_tags`; `provides_map`; optional `spawn_while_active` (see [Spawning mobs while the quest is active](#spawning-mobs-while-the-quest-is-active)). Nested under `filters`: `damage_types`, `in_structure`, `in_biome`/`in_biome_tag`, `in_dimension`, `min_range`/`max_range`, `required_item_id`/`required_item_tag`, `required_effect_on_killed`/`required_effect_on_killer`, `required_attribute_id` + `min_attribute_value`/`max_attribute_value`, `entity_predicate`, `villager_filter_data` (see [Target filters](#target-filters)); Spell Engine `in_spell_ids`/`in_spell_pools`/`in_spell_schools`; Dungeon Difficulty `min_power_level` |
| `quest_api:find_structure` | Core: `structure_id`, `provides_map`; optional `place_structure` (see [Placing a structure](#placing-a-structure)). Nested under `filters`: `max_distance` (default 10000), `min_power_level` |
| `quest_api:bring_item` | One of `item_id` or `quest_item` (see [Quest items](#quest-items)); `amount` (1); optional `has_component`, `item_predicate` (see [Target filters](#target-filters)). Item is consumed when rewards are claimed. GUI lets the player choose which stacks to turn in |
| `quest_api:deliver_item` | One of `item_id`/`quest_item`; `amount` (1); optional `target_count` (1), `has_component`, `item_predicate`, `villager_filter_data`, `entity_predicate` (see [Target filters](#target-filters)), `spawn_entity`, `on_target_lost`; at least one of `target_entity_ids`/`target_entity_tags`. Delivered by right-clicking the target entity - see [Delivering items](#delivering-items) |
| `quest_api:blocks_traveled` | `distance` |
| `quest_api:item_used` | `item_id`, `amount` (1) - counts right-click uses (eating, shooting a bow, etc.) |
| `quest_api:brew_potion` | `potion_id`, `amount` (1). Credited to any player within 8 blocks of the brewing stand |
| `quest_api:mine_block` | `amount` (1); one of `block_id`/`block_tag` |
| `quest_api:harvest_crops` | `amount` (1); optional `crop_id`/`crop_tag` (default `#minecraft:crops`) - only counts fully grown crops; optional `in_biome`/`in_biome_tag` |
| `quest_api:fishing` | `amount` (1); optional `fish_id`/`fish_tag` (default `#minecraft:fishes`); optional `in_biome`/`in_biome_tag` (checked at the bobber's position) |
| `quest_api:anvil_repair` | `amount` (1); optional `result_item_id`/`result_item_tag` - only counts an anvil use that actually repaired damage |
| `quest_api:smithing` | `amount` (1); optional `result_item_id`/`result_item_tag` |
| `quest_api:crafting` | `amount` (1); optional `result_item_id`/`result_item_tag` - any craft method |
| `quest_api:enchanting` | `amount` (1); optional `enchantment_id` - Enchanting Table only |
| `quest_api:apply_status_effect` | Core: `amount` (1); optional `effect_ids`. Nested under `filters`: `min_amplifier`, `target` (`self`/`others`/`either`) |
| `quest_api:deal_damage_amount` | Core: `amount` (total damage, not hits). Nested under `filters`: `entity_ids`/`entity_tags`, `damage_types`, Spell Engine `in_spell_ids`/`in_spell_pools`/`in_spell_schools` |
| `quest_api:do_healing_amount` | Core: `amount` (total healing). Nested under `filters`: `entity_ids`/`entity_tags`, Spell Engine `in_spell_ids`/`in_spell_pools`/`in_spell_schools`, `heal_target` (`self`/`others`/`either`). Self-healing always counts; healing others needs Spell Engine |
| `quest_api:visit_biome` | `amount` (distinct biomes, 1); optional `biome_id`/`biome_tag`/`biome_ids`, `min_power_level` |
| `quest_api:raid_complete` | `amount` (1); optional `min_raid_level`. Credited to players within 32 blocks of the raid center |
| `quest_api:trial_spawner_complete` | `amount` (1); optional `ominous` (omit = either). Credited to players within 32 blocks |
| `quest_api:conditional_drop` | Core: one of `item_id`/`quest_item`; `amount` (1). Two independent, optional nested targeting blocks - `mob_drop_filters` (also takes `entity_predicate`/`villager_filter_data`) and `chest_loot_filters` - see [Conditional drops](07-conditional-drops.md) |
| `spell_engine:spell_cast` | (Spell Engine) `amount` (1); optional `spell_ids`/`spell_pools`/`spell_schools` |
| `spell_engine:spell_bind` | (Spell Engine) `amount` (1); optional `spell_pool` and `spell_ids` - counts each spell bound at the Spell Binding Table. With both set, the spell has to match both |
| `spell_engine:spell_pool_complete` | (Spell Engine) `amount` (1); optional `spell_pool` - counts a spellbook being fully bound for a pool |
| `quest_api:quest_line_choice` | `line_options` - see [Quest lines](06-quest-paths-and-lines.md#quest-lines) |

**`provides_map`** (on `find_structure`, and `entity_kill` with `in_structure`): on accept, hands
the player a treasure map to the nearest instance of that structure. Granted only once per quest +
task, even across decline/re-accept. If none is found in range the quest still starts, just without
a map.

**Teammate credit:** `entity_kill` also credits other players on your scoreboard team within 32
blocks who have the same quest active. `raid_complete`/`trial_spawner_complete` credit every nearby
player with the quest active, since there's no single killer. Everything else is credited to the
acting player only.

## Placing a structure

`place_structure` on `quest_api:find_structure` makes sure there is something to find. If no instance
of the structure is within `place_structure_block_distance` of the quest giver, one is built about
that far away, a few seconds after the quest is accepted. With it set, the quest is offered even when
the structure doesn't exist anywhere nearby.

```json
{
  "task": "quest_api:find_structure",
  "structure_id": "minecraft:ruined_portal",
  "provides_map": true,
  "place_structure": {
    "place_structure_near_quest": true,
    "place_structure_block_distance": 500
  }
}
```

| Field | Default | Notes |
|---|---|---|
| `place_structure_near_quest` | `false` | Turns the feature on |
| `place_structure_block_distance` | `500` | How far from the giver it is built (48 to 10000). If the spot doesn't work, nearby distances are tried |
| `max_pieces` | `1` | Structures with more pieces than this are refused. Raise it for small multi-piece structures, at your own risk |

**What can be placed**

- A structure with a single piece, like a ruined portal, desert pyramid, jungle temple, swamp hut or
  shipwreck. Big jigsaw structures (villages, bastions, ancient cities) are refused.
- A plain template file without any structure json. If `structure_id` isn't a registered structure,
  the file `data/<namespace>/structure/<path>.nbt` is used, for example `minecraft:igloo/top` or
  `mymod:quest_ruin`. It can be up to 48 blocks wide, and its bottom layer replaces the top ground
  block.

**Where it goes**

- A structure is placed in a biome it can normally generate in. Templates avoid oceans and rivers and
  steep ground.
- Never on top of another structure, and never in chunks where players have spent time (so not in
  someone's base).
- The same placed structure is reused for other players and for repeats of the quest, so the world
  doesn't fill up with copies.

With `provides_map` the map points to the placed structure and arrives once it is built. If no spot
can be found at all, the quest falls back to a natural structure within `max_distance`, and is
cancelled with a message if there is none either.

Test a structure with `/quest_api place_structure <structure_id> [distance] [max_pieces]`.

## Spawning mobs while the quest is active

`spawn_while_active` on `quest_api:entity_kill` spawns the task's own mobs while the player is at
the right place, so a quest like "kill 5 husks in a desert pyramid" always has something to kill. It
needs `in_structure`, `in_biome` or `in_biome_tag` in `filters`.

```json
{
  "task": "quest_api:entity_kill",
  "amount": 5,
  "entity_ids": "minecraft:husk",
  "filters": { "in_structure": "minecraft:desert_pyramid" },
  "spawn_while_active": {
    "frequency_ticks": 80,
    "capped_amount": 4,
    "near_distance": 24,
    "entity_template": {
      "equipment": { "head": "minecraft:golden_helmet", "mainhand": "minecraft:diamond_sword" },
      "custom_name": "Tomb Guardian",
      "attributes": { "minecraft:generic.max_health": 40 }
    }
  }
}
```

| Field | Default | Notes |
|---|---|---|
| `frequency_ticks` | `100` | Time between two spawns. Checked once a second, so it is rounded up to full seconds |
| `capped_amount` | `3` | How many of this task's spawned mobs can be alive at once (1 to 32) |
| `near_distance` | `16` | With `in_structure`: the player has to be inside the structure or within this many blocks of it |
| `entity_template` | none | Optional look and stats of the spawned mobs, see [Entity template](#entity-template) |

- With `in_structure` the mobs appear inside the structure. With only a biome filter they appear 11
  to 32 blocks around the player, as long as the player is in that biome.
- The type is picked at random from `entity_ids` (or the first `entity_tags` entry).
- Spawning stops when the task is done. Mobs that are left over are removed then, and also when the
  quest ends, is cancelled, or the player logs out.
- They despawn like normal mobs when nobody is around, and nothing spawns in Peaceful.
- On top of `capped_amount`, one player never has more quest mobs alive than vanilla allows for that
  mob type around a player (70 for monsters).
- Make sure the spawned mobs still pass the task's other filters, or their kills won't count.

## Entity template

`entity_template` describes how a spawned entity looks. It works in `spawn_while_active` and in
`deliver_item`'s `spawn_entity`.

```json
"entity_template": {
  "equipment": { "head": "minecraft:diamond_helmet", "offhand": "minecraft:shield" },
  "custom_name": "Sir Reginald",
  "attributes": { "minecraft:generic.max_health": 40, "minecraft:generic.movement_speed": 0.3 },
  "player_head_texture": "<base64 texture value>",
  "nbt": "{IsBaby:1b}"
}
```

| Field | Notes |
|---|---|
| `equipment` | Item per slot: `mainhand`, `offhand`, `head`, `chest`, `legs`, `feet`. These items never drop |
| `custom_name` | Name of the entity |
| `attributes` | Base value per attribute id. `max_health` also heals the entity to full |
| `player_head_texture` | Puts a player head with this texture value on the entity's head |
| `nbt` | Extra entity NBT merged in before everything else, for anything the other fields don't cover |

## Delivering items

`quest_api:deliver_item` is "bring this to that NPC over there" (vs. `bring_item`, "bring it back to
me"). On accept, the nearest entity matching the selector within 64 blocks of the giver is locked
in as the delivery target and gets despawn protection. That entity shows a floating item icon above
its head; right-click it while carrying enough of the item to complete the task. Nothing is consumed
- delivery is just a progress signal, and rewards are still claimed back at the quest giver.

**`target_count`** - how many different entities need a delivery, for something like "bring a hay
bale to 5 cows". The nearest matches are locked in on accept and each one counts once. You need
`amount` of the item on you every time, and without `spawn_entity` the quest is only offered when
enough matching entities are around.

**`spawn_entity`** - if there's no matching target near the giver on accept, conjure one. With it
set the quest is also offered even when nothing's around (the entity appears on accept instead).

```json
"spawn_entity": {
  "spawn_entity_near_quest": true,
  "spawn_entity_block_distance": 120,
  "spawn_at_y_level": -10
}
```

`spawn_entity_block_distance` (default 100) is the radius around the giver; a safe surface spot is
picked inside it. `spawn_at_y_level` is optional - given one, the nearest safe block to that height
is used instead of the surface. The type is picked at random from `target_entity_ids` (or a random
member of the first `target_entity_tags` entry). The spawned entity is despawn-proof. With
`target_count` above 1 every missing target gets its own random type and its own spot. An optional
`entity_template` inside `spawn_entity` gives it a name, gear or other stats, see
[Entity template](#entity-template).

**`on_target_lost`** - what happens if a committed delivery target dies. `resolve_next` (default)
re-picks the nearest match from the giver, or spawns a replacement if `spawn_entity` is set, and
only cancels the quest if neither is possible. `fail` cancels the quest outright. A replacement is
never an entity that already got its delivery.

## Target filters

Three optional blocks narrow *what* a task matches, reusable across the tasks noted in the table:

**`item_predicate`** (on `bring_item`, `deliver_item`) - narrows which stacks count, on top of
`item_id`/`quest_item`:

```json
"item_predicate": {
  "has_components": ["minecraft:enchantments"],
  "any_of_tags": ["minecraft:swords"]
}
```

`has_components` - every listed data-component id must be present on the stack. `any_of_tags` - the
stack must be in at least one listed item tag (bare tag id, no `#`).

**`villager_filter_data`** (on `deliver_item`, `entity_kill`, `conditional_drop`'s
`mob_drop_filters`) - only matches villagers, and only those passing every set field:

```json
"villager_filter_data": {
  "profession_ids": ["fletcher", "mason"],
  "biome_ids": ["plains", "desert"],
  "biome_tags": ["minecraft:is_forest"],
  "trading_level": 1
}
```

A bare profession like `"mason"` resolves to `minecraft:mason`. `trading_level` is a minimum (3
also matches 4 and 5). Empty/omitted fields don't filter.

**`entity_predicate`** (on `deliver_item`, `entity_kill`'s `filters`, `conditional_drop`'s
`mob_drop_filters`) - a registry-free entity match:

```json
"entity_predicate": {
  "equipment_items": ["minecraft:diamond_helmet"],
  "equipment_tags": ["minecraft:trimmable_armor"],
  "required_effects": ["minecraft:weakness"],
  "custom_name": "Sir Reginald",
  "nbt": "{ArmorItems:[{},{},{},{id:\"minecraft:player_head\"}]}"
}
```

`equipment_items`/`equipment_tags` check every armour and hand slot - each listed item/tag must be
worn somewhere. `required_effects` - the entity must have all of them. `nbt` is the escape hatch: a
partial NBT match against the entity's serialized form (same subset rule Minecraft's own predicates
use), so it reaches anything the other fields don't - custom player-head textures, professions,
attribute overrides, and so on.

## Quest items

`bring_item`, `deliver_item`, and `conditional_drop` can target a quest-only item defined inline,
no registration needed. Give the task a `quest_item` instead of `item_id`:

```json
{
  "task": "quest_api:bring_item",
  "quest_item": {
    "texture": "mymod:item/smiths_hammer",
    "name": { "translate": "quest_item.mymod.smiths_hammer" },
    "custom_model_data": 1001,
    "rarity": "rare"
  },
  "amount": 1
}
```

| Field | Required | Notes |
|---|---|---|
| `texture` | no | Icon texture, same convention as any model's `layer0`. Omit it while prototyping - the generated model falls back to `quest_api:item/quest_item_default` (`quest_item_default.png`, not bundled) until you add real art |
| `name` | **yes** | A text component |
| `custom_model_data` | **yes** | An integer you pick, unique across **all** quest items (see below) |
| `rarity` | no (`common`) | `common`/`uncommon`/`rare`/`epic` - name color |

Every quest item shares one base item (`quest_api:quest_item`); `custom_model_data` is the model
predicate that tells them apart, so each must be unique. If generating via datagen, `questItem(...)`
builds one and `QuestItemModelProvider` generates its model (it now fails the build if two different
quest items reuse the same `custom_model_data`, so same-mod collisions are caught at datagen time).

**Cross-mod uniqueness.** No, different mod IDs do *not* separate them: the base item is always
`quest_api:quest_item`, so every mod's `custom_model_data` overrides land on that one shared item and
its `assets/quest_api/models/item/quest_item.json`. Two mods that pick the same number collide, and
datagen can't catch it (each mod builds separately). So pick a `custom_model_data` range unlikely to
clash - e.g. base it on a hash of your mod id, or reserve a per-mod block. (Spell Engine sidesteps
this entirely by giving each spell book its own *item* + model keyed by a spell tag rather than a
shared item + `custom_model_data`; a future API option could do the same, but for now the shared
base item means the number must be globally unique.)

**Recycling leftover quest items.** Right-clicking a grindstone while holding any quest item
consumes one for exactly 1 experience point. Vanilla's grindstone menu only accepts
damageable/enchanted items into its repair slots (and NeoForge's extra `canGrindstoneRepair()`
extension point isn't available on Fabric), so this is a standalone right-click-the-block
interaction rather than a slot inside that menu - see `QuestItemRecycling.tryRecycle` and the
platform `onGrindstoneInteract`/`UseBlockCallback` hooks.
