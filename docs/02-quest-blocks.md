# Quest Blocks

Blocks can give quests too, not just entities. Extend `com.qeapi.block.QuestBlock` the same way
you'd implement `QuestEntity` for a custom entity - it's a normal `Block` you register in your own
mod, and right-clicking it opens the exact same quest GUI and reuses the exact same marker/shadow
rendering as an entity quest giver.

A placed `QuestBlock` gets its quest pool one of two ways:

1. **Per-instance, via the `quest_api:quest_pool` item component**, set on the block's item before
   it's placed - e.g. `/give @s mymod:notice_board[quest_api:quest_pool="mymod:notice_board_quests"]`,
   or set programmatically on the `ItemStack` before it hits the ground. This always wins.
2. **Per block type, via `data/<namespace>/block_quest_assignment/<name>.json`** - same idea as
   `entity_quest_assignment`, just simpler: no chance roll (a block giver is always assigned, never
   randomly skipped) and no chunk-restriction/villager-matcher, since those exist to stop every nearby
   mob from rolling the same thing, which doesn't apply to a block sitting in one fixed spot.

```json
{
  "block_id": "mymod:notice_board",
  "quest_pool": ["mymod:notice_board_quests"]
}
```

| Field | Required | Notes |
|---|---|---|
| `block_id` | **yes** | The block's registry id |
| `quest_pool` | **yes** | A tag reference, or a list of them (one picked at random per placed instance) |
| `accept_quest_sound_override` | no | Sound id on accept, for every instance of this block |
| `finish_quest_sound_override` | no | Sound id on claiming rewards, for every instance of this block |
| `quest_marker_texture_override` | no | World marker texture override for every instance of this block - see [Marker texture overrides](08-text-icons-and-overworld.md#marker-texture-overrides) |

If several assignments target the same `block_id`, one is picked at random per placed instance.
Assignment only happens once, right when the block is placed (`QuestBlock.setPlacedBy`) - breaking
and re-placing the block rerolls it.

**Known limitation:** quest lines (`quest_api:quest_line_choice`) and the floating deliver-item icon
aren't wired up for block givers yet - stick to plain quest pools for a `QuestBlock`'s tag. The
exclamation-mark marker also only starts showing once a player has opened that block's GUI at least
once this session (it reuses the same client-side cache entities populate on interaction); a
proactive proximity sync like entities get is a follow-up, not yet implemented.
