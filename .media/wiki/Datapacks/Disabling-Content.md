# Disabling Quests, Pools and Assignments

A datapack can turn off quests, quest pools and assignments from another mod or datapack. There are two ways:

- Overwrite the file with your own version at the same path.
- Hide the file with a `filter` in your `pack.mcmeta`.

Your pack has to load after the pack you want to change. Check the order with `/datapack list` (the last one wins) and use `/datapack enable <pack> last` if needed. Then run `/reload`.

## Overview

| What | File in your datapack | Content |
|---|---|---|
| One quest | `data/<namespace>/quest/<path>.json` | `{}` |
| A quest pool | `data/<namespace>/tags/quests/<path>.json` | `{ "values": [] }` |
| An entity assignment | `data/<namespace>/entity_quest_assignment/<name>.json` | `{}`, or the assignment with `"quest_pool": []` or `"quest_chance": 0` |
| A block assignment | `data/<namespace>/block_quest_assignment/<name>.json` | `{}`, or the assignment with `"quest_pool": []` |

`<namespace>` and the path are those of the original file, not your own.

## One quest

To remove `mymod:villager/kill_zombies`, create `data/mymod/quest/villager/kill_zombies.json`:

```json
{}
```

The quest disappears from every pool that lists it. You don't have to edit the pool.

To remove a quest from one pool only, overwrite the pool and leave the quest out of `values`.

## A quest pool

To empty the pool `mymod:villager`, create `data/mymod/tags/quests/villager.json`:

```json
{ "values": [] }
```

Quest pools are not merged like vanilla tags. The last file replaces the whole list, and `replace` has no effect. To remove a few quests, write down all the quests you want to keep.

If only the pool is empty, its entities still count as quest givers without quests, and right-clicking them does nothing. To turn off a giver completely, disable its assignment.

## An entity assignment

To stop an assignment, create a file with the same path, for example `data/mymod/entity_quest_assignment/farmer.json`:

```json
{}
```

An empty list (`"quest_pool": []`) in the full assignment does the same.

The entity can still get quests from other assignments that match it. For villagers, a less specific assignment takes over.

To keep a villager without quests even if a less specific assignment matches, keep the assignment and set `quest_chance` to `0`:

```json
{
  "entity_id": "minecraft:villager",
  "quest_pool": "mymod:farmer",
  "quest_chance": 0,
  "villager_data": { "profession": "farmer" }
}
```

## A block assignment

Works the same with `{}` or `"quest_pool": []` under `data/<namespace>/block_quest_assignment/<name>.json`. Blocks have no `quest_chance`. Blocks that get their pool from the `quest_api:quest_pool` item component are not affected, empty the pool for those.

## Hiding files with a filter

A filter hides files from all packs that load before yours. It can cover many files at once. `namespace` and `path` are regular expressions, and `path` starts below `data/<namespace>/`:

```json
{
  "pack": {
    "pack_format": 48,
    "description": "Turns off some quests"
  },
  "filter": {
    "block": [
      { "namespace": "mymod", "path": "quest/villager/kill_zombies\\.json" },
      { "namespace": "mymod", "path": "entity_quest_assignment/.*" }
    ]
  }
}
```

This removes one quest and every entity assignment of `mymod`. Hide the assignments together with a pool: an assignment that points to a missing pool writes a warning.

## Existing worlds

- Entities and placed quest blocks remember their pool. If you disable an assignment, givers that already have quests keep them. Empty the pool or disable the quests to change those too.
- An entity that was checked while its assignment was off can stay without quests, even after you remove your datapack.
- A disabled quest that a player already accepted no longer makes progress. It's best to disable quests before players accept them.
