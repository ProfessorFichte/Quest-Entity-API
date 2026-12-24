# Conditions

Conditions are rules the player has to keep while a quest is active, for example a time limit. If one of them is broken, the quest fails: it is removed, all progress is lost and the player gets a message with the reason. By default the player can accept it again right away, see [One try only](#one-try-only) to change that.

```json
{
  "tier": 1,
  "conditions": [
    { "condition": "quest_api:time_limit", "seconds": 600 },
    { "condition": "quest_api:no_death" }
  ],
  "tasks": [
    { "task": "quest_api:entity_kill", "entity_ids": ["minecraft:zombie"], "amount": 20 }
  ],
  "rewards": [ ... ]
}
```

| Type | Fields |
|---|---|
| `quest_api:time_limit` | `seconds` (required, 1 or higher). The quest fails when the time is up |
| `quest_api:no_death` | No own fields. The quest fails when the player dies. A totem that saves the player is fine |
| `quest_api:max_damage` | `amount` or `percent`, `damage_types`, `damage_type_tags`. Limits the damage the player takes, see [Damage and healing](#damage-and-healing) |
| `quest_api:max_healing` | `amount` or `percent`, `count_natural_regeneration` (`false`). Limits how much the player heals |
| `quest_api:min_health` | `percent` (required, 0 to 100). Damage must not bring the player below this share of their maximum health |
| `quest_api:no_item_use` | `item_ids`, `item_tags`. These items must not be used. Without a list no item may be used |
| `quest_api:no_block_place` | `block_ids`, `block_tags`, `in_structures`. These blocks must not be placed |
| `quest_api:no_block_break` | `block_ids`, `block_tags`, `in_structures`. These blocks must not be broken |
| `quest_api:no_status_effect` | `effect_ids`, `effect_tags`, `category` (`harmful`, `beneficial` or `neutral`), `only_from_mobs` (`false`). These effects must not be received |
| `quest_api:no_damage_dealt` | `entity_ids`, `entity_tags`. These entities must not be hurt. Without a list it is a pacifist quest |
| `quest_api:no_entity_kill` | `entity_ids`, `entity_tags`. These entities must not be killed |
| `quest_api:kill_only_with` | `item_ids`, `item_tags`, `spell_ids`, `spell_schools` (at least one), `entity_ids`, `entity_tags`. Kills with anything else fail the quest. The entity fields limit which kills are looked at |
| `quest_api:kill_streak` | `seconds` (required), `entity_ids`, `entity_tags`. After the first kill the next one has to follow in time, again and again |
| `quest_api:protect_entity` | `target` (`nearby`, `own_pets` or `delivery_target`), `entity_ids`, `entity_tags`, `radius` (`32`, only for `nearby`). These entities must not die, no matter how |
| `quest_api:stay_in_area` | `in_structures`, `in_biomes`, `in_dimensions`, `radius` around the quest giver (at least one), `grace_seconds` (`5`). See [Staying in an area](#staying-in-an-area) |
| `quest_api:stay_undetected` | `entity_ids`, `entity_tags`, `grace_seconds` (`0`). No mob within 48 blocks may target the player |
| `quest_api:no_container_open` | `block_ids`, `block_tags`, `in_structures`. Without a block list it is every block that stores items, like chests and barrels |
| `quest_api:max_armor` | `max_pieces` (`0`), `item_ids`, `item_tags`, `grace_seconds` (`10`). With a list only these pieces are limited |
| `quest_api:no_movement` | `movements` (required): `sprint`, `jump`, `swim`, `glide`, `ride`, `ender_pearl` |
| `quest_api:keep_item` | `item_ids`, `item_tags` (at least one), `amount` (`1`), `grace_seconds` (`3`). Counts once the player has the items, then they have to stay in the inventory |
| `quest_api:min_food` | `level` (required, 1 to 20). Counts once the player has that many food points |
| `quest_api:no_sleep`, `quest_api:no_trading` | No own fields |
| `quest_api:time_of_day` | `time` (required): `day` or `night`. Doesn't fail the quest, see [Conditions that pause](#conditions-that-pause) |
| `quest_api:solo` | No own fields. Doesn't fail the quest, see [Conditions that pause](#conditions-that-pause) |
| `quest_api:no_spell_cast` | `spell_ids`, `spell_pools`, `spell_schools`, `impact_types`. These spells must not be cast, needs Spell Engine, see [Spells](#spells) |

All lists are optional and also take a single value. If several lists are set, it is enough that one of them matches. If none is set, everything counts.

Every condition also takes these fields:

| Field | Default | Meaning |
|---|---|---|
| `start_on_accept` | `true` | Set to `false` if it should only count from the first progress on any task |
| `stop_when_tasks_done` | `true` | Set to `false` if it should count until the rewards are claimed |
| `texture_override_id` | | Your own 16x16 icon for the quest window and the journal |

In the example below the player can prepare in peace, and the three minutes start with the first killed spider:

```json
"conditions": [
  { "condition": "quest_api:time_limit", "seconds": 180, "start_on_accept": false },
  { "condition": "quest_api:no_death", "start_on_accept": false }
]
```

This is set per condition, so a quest can mix both. Tasks that are done in a single step, like `find_structure`, only make progress when they are finished, so it makes little sense for a quest with just one of them.

- Conditions are shown in the quest window before the player accepts, and in the Quest Journal. Once the quest is active, the time limit counts down there and on the quest tracker.
- The timer only runs while the player is online.
- Conditions are only checked until all tasks are done. After that the timer stands still and a death no longer fails the quest, so the way back to the giver is safe.
- With `"stop_when_tasks_done": false` on a time limit the player also has to make it back to the giver in time. It is set per condition.
- In the last ten seconds of a time limit a countdown is shown on the screen. The clock icon turns from green to red as the time runs out.
- `bring_item` tasks are only counted near the giver or in the quest window. With a time limit, the items have to be back at the giver in time.
- A condition can have a `required_mod`, see [Optional elements](Quests#optional-elements).

## Damage and healing

`max_damage` and `max_healing` work the same way. Without a number nothing is allowed at all. `amount` is a fixed number of health points (one heart is 2), `percent` is a share of the maximum health and can be above 100. The quest fails when the total goes above it, and the player can see how much is used up.

```json
"conditions": [
  { "condition": "quest_api:max_damage", "amount": 40 },
  { "condition": "quest_api:max_damage", "damage_type_tags": "minecraft:is_fire" },
  { "condition": "quest_api:max_healing", "percent": 50 },
  { "condition": "quest_api:min_health", "percent": 10 }
]
```

- Only damage that gets through counts, so armor and a shield help. Damage to absorption hearts counts too.
- With `damage_types` or `damage_type_tags` only that damage counts, everything else is ignored.
- Regeneration from food or from peaceful difficulty is not counted as healing. Set `count_natural_regeneration` to `true` to count it.
- `min_health` is checked when the player takes damage. Accepting the quest with low health doesn't fail it.

## Blocks, items and effects

No towers and no tunnels, but only inside the outpost:

```json
"conditions": [
  { "condition": "quest_api:no_block_place", "in_structures": "minecraft:pillager_outpost" },
  { "condition": "quest_api:no_block_break", "in_structures": "minecraft:pillager_outpost" },
  { "condition": "quest_api:no_item_use", "item_ids": ["minecraft:enchanted_golden_apple", "minecraft:potion"] },
  { "condition": "quest_api:no_status_effect", "category": "harmful", "only_from_mobs": true }
]
```

- Eating and drinking only counts when it is finished. Placing a block is not an item use, a bucket is.
- Effects the player already had when accepting are fine, getting them again is not. Instant damage and instant health are not effects here, they count as damage and healing.
- `only_from_mobs` ignores effects from potions, beacons and other players.
- `no_damage_dealt` and `no_entity_kill` only look at what the player does, including arrows and spells. Pets and teammates don't count.

## Staying in an area

```json
"conditions": [
  { "condition": "quest_api:stay_in_area", "in_structures": "minecraft:desert_pyramid", "grace_seconds": 5 },
  { "condition": "quest_api:stay_in_area", "radius": 64 }
]
```

- The player can take their time to get there. The condition only counts after they were inside once.
- If several fields are set in one condition, all of them have to match. Within a list one match is enough.
- A structure includes everything between its parts, like the streets of a village, and a few blocks around it.

`grace_seconds` works the same for all conditions that have it: the player is warned above the hotbar and has this many seconds to put things right before the quest fails.

## Conditions that pause

`time_of_day` and `solo` never fail a quest, so a sunrise or another player can't ruin it.

- `time_of_day`: tasks make no progress at the wrong time, the quest window shows the condition as paused. Night is from 13000 to 23000. Items for `bring_item` can be handed in at any time.
- `solo`: kills by teammates don't count, and neither do mobs that another player has hurt. Other help, like healing, is not checked.

```json
"conditions": [
  { "condition": "quest_api:time_of_day", "time": "night" },
  { "condition": "quest_api:kill_only_with", "item_tags": "minecraft:swords" },
  { "condition": "quest_api:kill_streak", "seconds": 60 }
]
```

## Spells

```json
{ "condition": "quest_api:no_spell_cast", "spell_ids": "wizards:fireball", "impact_types": ["HEAL"], "required_mod": "spell_engine" }
```

- `impact_types` forbids spells by what they do: `DAMAGE`, `HEAL`, `STATUS_EFFECT`, `FIRE`, `SPAWN`, `SUMMON`, `TELEPORT`, `COOLDOWN`, `AGGRO`, `DISRUPT`, `IMMUNITY`, `VELOCITY` or `CUSTOM`. Only the spell's own impacts are checked, not those of effects or summons it creates.
- Only spells the player casts count, passive ones that trigger by themselves don't.
- Without Spell Engine the condition can't be broken, so give it a `required_mod`.

## One try only

Set `retry_after_fail` to `false` on the quest and it can't be accepted again from this giver once it failed:

```json
{
  "tier": 1,
  "retry_after_fail": false,
  "conditions": [
    { "condition": "quest_api:time_limit", "seconds": 300, "stop_when_tasks_done": false }
  ],
  "tasks": [ ... ],
  "rewards": [ ... ]
}
```

- The quest shows up as failed in the quest window and in the Quest Journal. The player sees before accepting that there is only one try.
- This also applies to quests with `repeat_after_days`, a failed one doesn't come back.
- A failed quest gives no rewards, but it doesn't block the ones after it: the next tier and the next step of a quest line open as if it was done. A `completed_pools` requirement still needs a real completion.
- Abandoning a quest is not failing, it can be accepted again.
- `/quest_api reset <entity>` clears the failed quests of that giver, `/quest_api reset_all_data` clears all of them.

Other mods can add their own conditions, see [Custom Types](Custom-Types#custom-conditions).

Try it with `/quest_api spawn_quest minecraft:villager quest_api:example_conditions/zombie_rush`, `quest_api:example_conditions/last_chance` for the one with a single try `quest_api:example_conditions/spider_nest` for the one that starts with the first kill, or one of the others: `peaceful_harvest`, `honest_raid`, `iron_will`, `clean_blood`, `no_prayers`, `night_hunter`, `duel_of_honor`, `silent_miner`, `night_watch` and `tomb_oath`.
