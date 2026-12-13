# Structures, Spawning and Delivery

## Placing a structure

`place_structure` on `quest_api:find_structure` makes sure there is something to find. If no instance of the structure is within `place_structure_block_distance` of the quest giver, one is built about that far away, a few seconds after the quest is accepted. With it set, the quest is offered even when the structure doesn't exist nearby.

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
| `place_structure_block_distance` | `500` | How far from the giver it is built (48 to 10000). If that spot doesn't work, nearby distances are tried |
| `max_pieces` | `1` | Structures with more pieces than this are refused. Raise it for small multi-piece structures, at your own risk |

### What can be placed

- A single-piece structure, like a ruined portal, desert pyramid, jungle temple, swamp hut or shipwreck. Big jigsaw structures like villages, bastions and ancient cities are refused.
- A plain template file without any structure JSON. If `structure_id` isn't a registered structure, the file `data/<namespace>/structure/<path>.nbt` is used. For example `minecraft:igloo/top` or `mymod:quest_ruin`. A template can be up to 48 blocks wide. Its bottom layer replaces the top ground block.

### Where it goes

- The structure is placed in a biome where it can normally generate. Templates avoid oceans, rivers and steep ground.
- Never on top of another structure, and never in chunks where players have spent time, so not in someone's base.
- The same placed structure is reused for other players and for repeats of the quest, so the world doesn't fill with copies.

With `provides_map`, the map points to the placed structure, and it arrives once the structure is built. If no spot can be found, the quest falls back to a natural structure within `max_distance`. If there is none either, the quest is cancelled with a message.

Test it with `/quest_api place_structure <structure_id> [distance] [max_pieces]`.

## Spawning mobs while the quest is active

`spawn_while_active` on `quest_api:entity_kill` spawns the task's own mobs while the player is in the right place. A quest like "kill 5 husks in a desert pyramid" then always has something to kill. It needs `in_structure`, `in_biome` or `in_biome_tag` in `filters`.

Across all of a player's quests, at most `max_quest_mobs_per_player` of these mobs are alive at once (default 24, `0` means only the vanilla limit per mob category applies). See [Commands and Configuration](Commands-and-Configuration).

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
| `capped_amount` | `3` | How many of this task's mobs can be alive at once (1 to 32) |
| `near_distance` | `16` | With `in_structure`, the player has to be inside the structure or within this many blocks of it |
| `entity_template` | none | Look and stats of the spawned mobs. See [Entity template](#entity-template) |

- With `in_structure`, the mobs appear inside the structure. With only a biome filter, they appear 11 to 32 blocks around the player, as long as the player is in that biome. Light level and the mob's own spawn rules don't matter, the mob only needs enough free space, so even spiders show up in daylight.
- The type is picked at random from `entity_ids`, or from the first `entity_tags` entry.
- Spawning stops when the task is done. Leftover mobs are removed then, and also when the quest ends, is cancelled, the player logs out or the server restarts.
- They despawn like normal mobs when nobody is around. Nothing spawns on Peaceful.
- On top of `capped_amount`, one player never has more quest mobs alive than vanilla allows for that mob type around a player (70 for monsters).
- The spawned mobs must still pass the task's other filters. Otherwise their kills don't count.

## Entity template

`entity_template` describes how a spawned entity looks. It works in `spawn_while_active` and in the `spawn_entity` of `deliver_item`.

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
| `attributes` | Base value per attribute ID. `max_health` also heals the entity to full |
| `player_head_texture` | Puts a player head with this texture value on the entity's head |
| `nbt` | Extra entity NBT, merged in first. For anything the other fields don't cover |

## Delivering items

`quest_api:deliver_item` is "bring this to that NPC over there". Compare `bring_item`, which is "bring it back to me".

On accept, the nearest entity that matches the selector within 64 blocks of the giver is locked in as the delivery target, and it can't despawn while the quest runs. The target shows a floating item icon above its head. Right-click it while carrying enough of the item to complete the task. Each delivery uses up `amount` items, taken from your hand first and then from your inventory, also in Creative mode. Delivery happens before the quest window opens. Rewards are still claimed at the quest giver.

### target_count

How many different entities need a delivery, for example "bring a hay bale to 5 cows". The nearest matches are locked in on accept, and each one counts once. If not all of them can be found or spawned, the quest is refused. Each delivery costs `amount` items, so 3 targets with `amount` 1 need 3 items. Without `spawn_entity`, the quest is only offered when enough matching entities are around.

### spawn_entity

If no matching target is near the giver on accept, one is spawned. With it set, the quest is also offered when nothing is around. The entity appears on accept instead. Spawned targets drop no loot and no XP, so they can't be farmed.

```json
"spawn_entity": {
  "spawn_entity_near_quest": true,
  "spawn_entity_block_distance": 120,
  "spawn_at_y_level": -10
}
```

- `spawn_entity_block_distance` (default 100) is the radius around the giver. A safe surface spot is picked inside it.
- `spawn_at_y_level` is optional. With it set, the nearest safe block to that height is used instead of the surface.
- The type is picked at random from `target_entity_ids`, or from a random member of the first `target_entity_tags` entry.
- The spawned entity can't despawn while the quest runs. Once it got its delivery or the quest is over, it despawns like any other mob.
- With `target_count` above 1, each missing target gets its own random type and its own spot.
- An optional `entity_template` inside `spawn_entity` sets its name, gear or stats. See [Entity template](#entity-template).
- A spawned villager gets its profession and trade level from `villager_filter_data`.
- A chosen villager target stays valid when it changes profession or biome.

### on_target_lost

What happens if a committed delivery target dies or leaves without dying (removed by a command, turned into another mob, gone through a portal).

- `resolve_next` (default): picks the nearest match from the giver again (from the lost target's last spot while the giver is unloaded), or spawns a replacement if `spawn_entity` is set. The quest is only cancelled if neither is possible.
- `fail`: cancels the quest right away.

A replacement is never an entity that already got its delivery.
