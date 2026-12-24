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
| `tier_gating` | no (`order`) | How higher tiers unlock: `order`, `free` or `full_tier`. See [Pool behavior](#pool-behavior) |
| `selection` | no (`one_per_tier`) | What the giver offers: `one_per_tier`, `all`, `random_n` or `rotating` |
| `count` | for `random_n`/`rotating` | How many quests are offered, 1 to 64 |
| `refresh_days` | no (`1`) | `rotating` only. In-game days until a new set is rolled |

## Pool behavior

By default an entity offers one quest per tier, and a tier only opens once you finished a quest from every tier below it. With `tier_gating` and `selection` you can change that per assignment, so the same pool can work differently on a villager and on a notice board. [Quest blocks](Quest-Blocks) have other defaults: `free` and `all`.

`tier_gating`:

- `order`: one finished quest from every lower tier unlocks the next one.
- `free`: no tier locks at all.
- `full_tier`: every quest of every lower tier has to be finished. Quests from another quest group or quest line don't count here, since the player can't get them anyway.

`selection`:

- `one_per_tier`: one quest per tier, picked once by weight.
- `all`: every quest the player can currently see.
- `random_n`: `count` quests from the whole pool, picked by weight for each giver. When you finish one, the next open quest moves up.
- `rotating`: `count` quests that stay the same for `refresh_days` in-game days, like a bounty board. Finished quests stay on the board until the next set is rolled.

With `random_n` and `rotating`, locked quests never take a slot. A quest you already accepted always stays and takes one of the slots. Finished quests that aren't due again only fill up slots that are still free.

A quest's own `follow_quest_order` still wins. `false` unlocks it no matter what the giver says, `true` keeps it locked even on a `free` giver. That way a pool can be free to pick from and still keep its last tier as a final step.

```json
{
  "entity_id": "minecraft:villager",
  "quest_pool": "mymod:farmer",
  "villager_data": { "profession": "farmer" },
  "tier_gating": "free",
  "selection": "rotating",
  "count": 4,
  "refresh_days": 3
}
```

The behavior is stored on the entity when it gets its quests. If you change the assignment later, entities that already have quests keep their old behavior.

## Which assignment wins

If several assignments match one entity, the most specific one wins. Biome and profession beats either one, and either beats neither. Then `quest_chance` is rolled.

Villagers are checked again when their profession changes. Existing progress is kept.

To turn off an assignment from another mod or datapack, see [Disabling Content](Disabling-Content).

## Sound priority

Three places can set the accept and claim sound. The lowest priority is applied first:

1. The `accept_quest_sound` and `finish_quest_sound` config defaults.
2. This assignment's override.
3. The quest's own `accept_quest_sound_override` and `finish_quest_sound_override`. See [Quests](Quests).

Whichever is set at the highest level wins.
