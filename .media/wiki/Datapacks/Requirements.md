# Requirements

Requirements are checked when the player tries to accept a quest. All of them must be met. Every requirement takes an optional `texture_override_id`.

| Type | Fields |
|---|---|
| `quest_api:has_advancement` | `advancement_id` |
| `quest_api:has_level` | `experience_level` |
| `quest_api:has_item` | `item_id`, `amount` (1). Checks inventory, armor and offhand. Does not consume the item |
| `quest_api:completed_pools` | `pools` (list of pool ids, at least one). See below |
| `levelz:has_levelz_skill` | (LevelZ) `skill_id`, `level` |

## completed_pools

Use it for a giver that should only offer a quest after the player has finished other pools, for example a village elder after the farmer, weaponsmith and librarian.

```json
{
  "requirement": "quest_api:completed_pools",
  "pools": [
    "villager_quests:minecraft/farmer",
    "villager_quests:minecraft/weaponsmith",
    "villager_quests:minecraft/librarian"
  ]
}
```

A pool counts as completed once the player has claimed any quest of its highest tier. The count is global per player, no matter which villager gave the quest. A missing or empty pool never counts as completed.

See [Quests](Quests) for where `requirements` goes, and [Compatibility](Compatibility) for LevelZ.
