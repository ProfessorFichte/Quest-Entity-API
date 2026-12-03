# Reward Types

Granted on completion. All take an optional `texture_override_id`.

| Type | Fields |
|---|---|
| `quest_api:experience` | `amount` |
| `quest_api:item` | `item_id`, `amount` (1), optional `functions` (see below), optional `components` (a raw data component patch applied directly - legacy, prefer `functions` for new content) |
| `quest_api:status_effect` | `effect_id`, `duration` (seconds), `amplifier` (0 = level 1) |
| `quest_api:loot_table` | `loot_table_id` - rolled into the player's inventory |
| `quest_api:command` | `command`, optional `display_name`. Supports `{player}`/`{uuid}`/`{x}`/`{y}`/`{z}`, runs at permission level 2 |
| `quest_api:advancement` | `advancement_id` - grants it directly |
| `quest_api:map_to_structure` | `structure_id`, optional `max_distance_range` (10000) |
| `quest_api:teleport` | `target` - see [Teleport rewards](#teleport-rewards) |
| `quest_api:set_quest_group` | `group`, optional `texture_override_id` - see [Quest paths](06-quest-paths-and-lines.md#quest-paths) |
| `puffish_skills:skill_experience` | (Pufferfish's Skills) `skill_tree_id`, `amount` |
| `puffish_skills:skill_level` | (Pufferfish's Skills) `skill_tree_id`, `levels` |
| `levelz:levelz_skill_level` | (LevelZ) `skill_id`, `levels` |
| `spell_engine:spell_scroll` | (Spell Engine) optional `spell_id`, `pool`, `tier_min`/`tier_max`, `excluded_spells`, `amount` |

## Teleport rewards

`quest_api:teleport`'s `target` sub-object picks the destination via `teleport_type`:

| `teleport_type` | Fields |
|---|---|
| `structure` | `structure_id`, optional `max_distance_range` (10000) - teleports to a safe spot near the nearest instance |
| `coordinates` | `x`, `y`, `z`, optional `dimension` - teleports to fixed coordinates |
| `biome` | `biome_id`, optional `max_distance_range` (10000) - teleports to a surface spot in the nearest instance |

```json
{
  "reward": "quest_api:teleport",
  "target": {
    "teleport_type": "structure",
    "structure_id": "minecraft:village_plains",
    "max_distance_range": 5000
  }
}
```

## Target-item rewards

These apply to an item the player already owns instead of granting a new one. On claim the GUI
shows a slot to pick which item they apply to: main inventory, hotbar, worn armor or offhand. A
single fitting item is picked automatically.

| Type | Fields |
|---|---|
| `quest_api:enchant_randomly` | `level_cap` (1) - random valid enchantment not already present |
| `quest_api:enchant_specific` | `enchantment_id`, `level` (1) |
| `quest_api:repair_item` | none - fully repairs durability |
| `spell_engine:spell_bind` | (Spell Engine) one of `spell_id`/`spell_pool`; optional `clear_existing` (false), `restriction_item_tag`, `max_spell_cap` - see [Spell bind](#spell-bind) |
| `dungeon_difficulty:increase_power_level` | (Dungeon Difficulty) `amount` (1), `cap` (uncapped) |
| `enchant_limiter:increase_enchant_slots` | (Enchant Limiter) `amount` (1), `cap` (uncapped) |
| `quest_api:enhance_item` | `operations` - bundles any of the six above onto **one** picked item; optional `restriction_item_tag` |
| `quest_api:enhance_equipment` | `operations`, optional `slots`/`restriction_item_tag` - applies to worn/held gear, only a spell bind asks for a pick, see [Equipment rewards](#equipment-rewards) |

`enhance_item` example:

```json
{
  "reward": "quest_api:enhance_item",
  "restriction_item_tag": "minecraft:swords",
  "operations": [
    { "type": "quest_api:repair_item" },
    { "type": "quest_api:enchant_specific", "enchantment_id": "minecraft:sharpness", "level": 3 }
  ]
}
```

Each operation uses its standalone reward's fields (with `type` instead of `reward`). An operation
that doesn't fit the chosen item is skipped with a warning. Target-item rewards work only as a
plain entry in a quest's `rewards` list, not as an option inside a choice pool. `restriction_item_tag` further
narrows the item picker to only stacks in that tag, on top of whatever each operation would
otherwise accept - e.g. the example above only offers swords even though `repair_item` alone would
accept any damageable item.

### Spell bind

`spell_engine:spell_bind` puts a spell on the picked item. Use `spell_id` for one fixed spell, or
`spell_pool` (a spell tag) to roll a random one from that tag. A spell the item already has is never
bound a second time, and the roll only picks from spells the item doesn't have yet.

```json
{
  "reward": "spell_engine:spell_bind",
  "spell_pool": "wizards:spell_book/fire",
  "restriction_item_tag": "rpg_series:weapon_type/damage_staff",
  "max_spell_cap": 3
}
```

- `restriction_item_tag` - only items in this tag show up in the picker.
- `max_spell_cap` - items that already have this many spells aren't offered anymore.
- `clear_existing` - wipes the item's spells first, so only the new one is left.

An item with nothing left to bind (it's at the cap, or already has every spell of the pool) isn't
offered in the picker.

## Equipment rewards

`quest_api:enhance_equipment` applies its operations to what the player wears or holds when the
rewards are claimed. It also works as an option inside a choice pool.

| Field | Meaning |
|---|---|
| `operations` | Required. Same operation list as `enhance_item` |
| `slots` | Optional list of `head`, `chest`, `legs`, `feet`, `mainhand`, `offhand`. Default is all six; `body` is rejected |
| `restriction_item_tag` | Optional. Only items in this tag are touched |
| `texture_override_id` | Optional icon override |

```json
{
  "reward": "quest_api:enhance_equipment",
  "slots": ["head", "chest", "legs", "feet"],
  "operations": [
    { "type": "quest_api:repair_item" },
    { "type": "quest_api:enchant_randomly", "level_cap": 2 }
  ]
}
```

Each slot is checked in the order listed; empty slots and items an operation doesn't fit are
skipped. A `spell_engine:spell_bind` operation is applied to only one item per reward. As a plain
`rewards` entry the player picks it from the fitting items in `slots`; as a choice-pool option the
first valid one in slot order gets it. If nothing fits, the player gets a chat message and nothing happens.

## Item reward functions (`quest_api:item`'s `functions`)

| Type | Fields |
|---|---|
| `quest_api:set_enchantments` | `enchantments` (`[{"id","level"}]`), `add` (true = merge) |
| `quest_api:set_count` | `count` |
| `quest_api:set_name` | `name` (text component) |
| `quest_api:set_lore` | `lore` (list of text components) |
| `quest_api:set_components` | `components` - raw component patch, loot-table format |
| `quest_api:set_power_level` | (Dungeon Difficulty) `level` |

## Reward choice pools

A quest's `rewards` list can mix two kinds of entry: a plain reward (granted unconditionally on
claim) and a choice pool (the player must pick `pick` of its `options` before claiming). Both live
in the same list - there's nothing else to configure to make an entry a choice pool other than
giving it `options`/`pick` instead of a `reward` type:

```json
{
  "rewards": [
    { "reward": "quest_api:experience", "amount": 120 },
    {
      "pick": 1,
      "options": [
        { "reward": { "reward": "quest_api:item", "item_id": "minecraft:diamond", "amount": 2 } },
        { "reward": { "reward": "quest_api:item", "item_id": "minecraft:emerald", "amount": 6 }, "required_mod": "some_mod" }
      ]
    }
  ]
}
```

Each option is a wrapper so it can carry its own `required_mod` (hidden unless that mod is loaded).
`pick` defaults to 1. With `pick: 1` the options behave like radio buttons; with more, you deselect
one before picking another. A quest can have any number of plain rewards and choice pools mixed
together in `rewards`, in any order - every plain reward is always granted, and every choice pool
adds its own separate pick.
