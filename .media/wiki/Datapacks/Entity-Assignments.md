# Entity Assignments

An assignment attaches a quest pool to entities you didn't write code for, for example vanilla villagers. The file goes under `data/<namespace>/entity_quest_assignment/<name>.json`.

```json
{
  "entity_id": "minecraft:villager",
  "quest_pool": ["mymod:villager"],
  "quest_chance": 0.5,
  "villager_data": { "biome_type": "plains", "profession": "farmer" }
}
```

| Field | Required | Notes |
|---|---|---|
| `entity_id` | **yes** | Vanilla or modded entity type |
| `quest_pool` | **yes** | A tag reference, or a list of them. One is picked at random per entity |
| `quest_chance` | no (`1.0`) | Chance that this assignment triggers for a matching entity |
| `chunk_restriction_radius` | no | Only one entity within this many chunks holds this assignment at a time (`0` is the same chunk). It is freed when that entity dies |
| `villager_data` | no | Villagers only. `biome_type` (`plains`, `desert`, `jungle`, `savanna`, `snow`, `swamp`, `taiga`) and/or `profession` (`farmer`, or a full ID like `wizards:wizard_merchant`) |
| `accept_quest_sound_override` | no | Sound ID on accept, for every entity with this assignment |
| `finish_quest_sound_override` | no | Sound ID on claim, for every entity with this assignment |
| `overworld_message` | no | Overworld text for every entity with this assignment. See [Text, Icons and Overworld](Text-Icons-and-Overworld#overworld-text) |
| `quest_marker_texture_override` | no | Marker texture for every entity with this assignment. See [Text, Icons and Overworld](Text-Icons-and-Overworld#marker-texture-overrides) |

## Which assignment wins

If several assignments match one entity, the most specific one wins. Biome and profession beats either one, and either beats neither. Then `quest_chance` is rolled.

Villagers are checked again when their profession changes. Existing progress is kept.

## Sound priority

Three places can set the accept and claim sound. The lowest priority is applied first:

1. The `accept_quest_sound` and `finish_quest_sound` config defaults.
2. This assignment's override.
3. The quest's own `accept_quest_sound_override` and `finish_quest_sound_override`. See [Quests](Quests).

Whichever is set at the highest level wins.
