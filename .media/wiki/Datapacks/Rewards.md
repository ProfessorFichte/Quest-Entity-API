# Rewards

Rewards are granted when the quest is claimed. Every reward takes an optional `texture_override_id`.

| Type | Fields |
|---|---|
| `quest_api:experience` | `amount` |
| `quest_api:item` | `item_id`, `amount` (1), optional `functions` (see below), optional `components`. `components` is a raw data component patch and is legacy. Use `functions` for new content |
| `quest_api:status_effect` | `effect_id`, `duration` (seconds), `amplifier` (0 is level 1) |
| `quest_api:loot_table` | `loot_table_id`. Rolled into the player's inventory |
| `quest_api:command` | `command`, optional `display_name`. Supports `{player}`, `{uuid}`, `{x}`, `{y}`, `{z}`. Runs at permission level 2 |
| `quest_api:advancement` | `advancement_id`. Grants it directly |
| `quest_api:map_to_structure` | Exactly one of `structure_id`, `structure_ids` (list, a random one is picked on claim) or `structure_tag` (structure tag without `#`, random member). Optional `max_distance_range` (10000). If a picked structure isn't found in range, the next candidate is tried. A random map is named after the found structure. Keep lists short (≤ 4) and the range moderate (~6000), every search runs on claim |
| `quest_api:teleport` | `target`. See [Teleport rewards](#teleport-rewards) |
| `quest_api:set_quest_group` | `group`, optional `texture_override_id`. See [Quest Paths and Quest Lines](Quest-Paths-and-Lines) |
| `puffish_skills:skill_experience` | (Pufferfish's Skills) `skill_tree_id`, `amount` |
| `puffish_skills:skill_level` | (Pufferfish's Skills) `skill_tree_id`, `levels` |
| `levelz:levelz_skill_level` | (LevelZ) `skill_id`, `levels` |
| `spell_engine:spell_scroll` | (Spell Engine) optional `spell_id`, `pool`, `tier_min` and `tier_max`, `excluded_spells`, `amount`, `from_equipped_book` (false) |

Reward lines name what you get. A fixed book or potion shows its contents, for example "1x Enchanted Book (Mending)" or "1x Potion of Healing II". Random books stay "Enchanted Book". A spell scroll reads "1x Random Spell Scroll from your Spell Book" while your equipped book still has unbound spells, otherwise "1x Random Spell Scroll".

With `from_equipped_book` set to true, the scroll holds a random spell from the spell book the player has equipped, within the tier range and without the excluded spells. Only spells the book has not bound yet are picked. If none is left, no book is equipped or none of its spells fit, a random spell is picked from `pool` (or from all spells) instead. `spell_id` still wins over everything. Random scrolls without a book only hold spells from a `spell_scroll/` spell tag, so they can be bound to a book; passives and modifiers are never picked. The reward icon shows the scroll that matches your equipped book.

Target-item rewards, which change an item the player already owns, are on the [Target Item Rewards](Target-Item-Rewards) page.

## Teleport rewards

`quest_api:teleport` has a `target` object. Its `teleport_type` picks the destination.

| `teleport_type` | Fields |
|---|---|
| `structure` | `structure_id`, optional `max_distance_range` (10000). Teleports to a safe spot near the nearest instance |
| `coordinates` | `x`, `y`, `z`, optional `dimension`. Teleports to fixed coordinates |
| `biome` | `biome_id`, optional `max_distance_range` (10000). Teleports to a surface spot in the nearest instance |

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

## Reward choice pools

A quest's `rewards` list can mix two kinds of entries.

- A plain reward is always granted on claim.
- A choice pool has `options` and `pick`. The player must pick `pick` of its options before claiming.

Both go in the same list. A pool is any entry with `options` and `pick` instead of a `reward` type.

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

- Each option is a wrapper, so it can carry its own `required_mod`. It is hidden unless that mod is loaded.
- `pick` defaults to 1. With `pick: 1` the options work like radio buttons. With more, you deselect one before picking another.
- A quest can have any number of plain rewards and choice pools, in any order. Every plain reward is granted, and every choice pool adds its own pick.
- Target-item rewards work as plain entries and as choice-pool options. Once the player chooses such an option, the quest screen asks for the item. With more than one fitting item the picker opens right away. An option with no fitting item in the inventory can't be chosen. See [Target Item Rewards](Target-Item-Rewards).
