# Tags and Pools

Quests are grouped into pools with tags. A tag is a list of quest IDs under `data/<namespace>/tags/quests/<name>.json`. It is the only way to group quests into a pool.

```json
{ "values": [ "mymod:villager/gather_wheat", "mymod:villager/kill_zombies" ] }
```

An entry with `#` includes another pool, for example `"#mymod:farmer"`.

Unlike vanilla tags, files with the same ID from several datapacks are not merged. The last one replaces the whole list, and `replace` has no effect. To add quests to a pool from another mod, repeat its quests in your file, or make your own pool and [assignment](Entity-Assignments). To empty a pool, see [Disabling Content](Disabling-Content).

## Tiers

- A pool can have any number of tiers. There is no cap.
- The tag resolves to every quest it references, grouped by each quest's `tier`.
- By default a giver offers only one quest per tier. It is picked once, weighted-random, and seeded by that entity's UUID. The pick stays the same for that entity. Accepting or turning in a quest doesn't reroll the choice for the higher tiers. An assignment can change this with `selection`, see [Entity Assignments](Entity-Assignments#pool-behavior).

## Order of tiers

By default, you must finish the tiers of a pool in order to unlock the next tier. The assignment's `tier_gating` can turn this off (`free`) or make it stricter (`full_tier`). A quest's own `follow_quest_order` beats that: `false` lets players take it in any order, `true` keeps it locked.
