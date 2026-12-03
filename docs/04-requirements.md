# Requirement Types

Checked when the player tries to accept a quest. All take an optional `texture_override_id`.

| Type | Fields |
|---|---|
| `quest_api:has_advancement` | `advancement_id` |
| `quest_api:has_level` | `experience_level` |
| `quest_api:has_item` | `item_id`, `amount` (1) - checks inventory/armor/offhand, doesn't consume |
| `levelz:has_levelz_skill` | (LevelZ) `skill_id`, `level` |
