# Quest Blocks

Blocks can give quests too, not only entities. A quest block is a normal block from your mod. Right-clicking it opens the same quest screen as an entity giver and uses the same marker rendering. For the Java side, see [Mod Author API](Mod-Author-API).

A placed quest block gets its quest pool in one of two ways:

1. **Per instance, with the `quest_api:quest_pool` item component.** Set it on the block's item before it's placed, for example `/give @s mymod:notice_board[quest_api:quest_pool="mymod:notice_board_quests"]`. You can also set it on the `ItemStack` in code. This always wins.
2. **Per block type, with `data/<namespace>/block_quest_assignment/<name>.json`.** This works like [Entity Assignments](Entity-Assignments), but simpler. A block giver is always assigned and never skipped by a chance roll. There is no chunk restriction or villager matcher, because a block sits in one fixed spot.

```json
{
  "block_id": "mymod:notice_board",
  "quest_pool": ["mymod:notice_board_quests"]
}
```

| Field | Required | Notes |
|---|---|---|
| `block_id` | **yes** | The block's registry ID |
| `quest_pool` | **yes** | A tag reference, or a list of them. One is picked at random per placed instance |
| `accept_quest_sound_override` | no | Sound ID on accept, for every instance of this block |
| `finish_quest_sound_override` | no | Sound ID on claim, for every instance of this block |
| `quest_marker_texture_override` | no | Marker texture for every instance of this block |
| `tier_gating` | no (`free`) | How higher tiers unlock: `order`, `free` or `full_tier`. See [Pool behavior](Entity-Assignments#pool-behavior) |
| `selection` | no (`all`) | What the giver offers: `one_per_tier`, `all`, `random_n` or `rotating` |
| `count` | for `random_n`/`rotating` | How many quests are offered, 1 to 64 |
| `refresh_days` | no (`1`) | `rotating` only. In-game days until a new set is rolled |

A quest block is a notice board by default: every quest of its pool is available right away, without tier locks. If a pool should unlock tier by tier, set `tier_gating` to `order` or `full_tier` in the assignment. To lock only some quests of a pool, set `follow_quest_order` to `true` on them. Blocks that get their pool from the item component always use the default.

If several assignments target the same `block_id`, one is picked at random for each placed instance. The assignment happens once, when the block is placed. Breaking and placing the block again rolls it again.

Breaking a quest block ends an open quest from it with a message. Completed quests stay in the history. Discarding that quest in the Journal also frees the block again.

## Known limitations

- The floating delivery icon isn't shown for block givers yet.
- The exclamation mark marker only shows after a player has opened that block's quest screen once in the current session. Proximity sync like entities get is not implemented yet.
