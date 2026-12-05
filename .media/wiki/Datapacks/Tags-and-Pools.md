# Tags and Pools

Quests are grouped into pools with standard vanilla tags. A tag is a list of quest IDs under `data/<namespace>/tags/quests/<name>.json`. It is the only way to group quests into a pool.

```json
{ "replace": false, "values": [ "mymod:villager/gather_wheat", "mymod:villager/kill_zombies" ] }
```

## Tiers

- A pool can have any number of tiers. There is no cap.
- The tag resolves to every quest it references, grouped by each quest's `tier`.
- A giver offers only one quest per tier. It is picked once, weighted-random, and seeded by that entity's UUID. The pick stays the same for that entity.

## Order of tiers

By default, you must finish the tiers of a pool in order to unlock the next tier. This is `follow_quest_order: true` on each quest. Set `follow_quest_order` to `false` to let players resolve the tiers in any order.
