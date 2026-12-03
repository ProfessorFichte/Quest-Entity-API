# Conditional Drops

`quest_api:conditional_drop` grants an item on a matching mob kill and/or a matching chest-loot roll.
Both targeting blocks are optional and independent; a task with neither never grants anything.
Progress is capped at `amount`, and self-heals against loss: if the player no longer holds as many
matching items as they were credited for (discarded it, died without it, it got burned, etc.), that
credit is forgotten so the next matching kill/loot roll can grant a replacement instead of the task
being stuck forever below `amount`.

- **Mob-drop targeting**, nested under `mob_drop_filters` - at least one of `entity_ids`/
  `entity_tags`, plus optional `damage_types`, `in_structure`, `in_biome`/`in_biome_tag`,
  `in_dimension`, `entity_predicate`, `villager_filter_data` (both as in
  [Target filters](03-tasks.md#target-filters)), and `drop_chance` (1.0). The item spawns at the
  kill.
- **Chest-loot targeting**, nested under `chest_loot_filters` - `loot_table_ids` (exact table ids)
  and/or `chest_in_structures` (structure ids, OR logic - matches any chest physically inside one),
  plus `drop_chance` (1.0).

```json
{
  "task": "quest_api:conditional_drop",
  "quest_item": { ... },
  "amount": 1,
  "chest_loot_filters": { "loot_table_ids": ["minecraft:blocks/stone"], "drop_chance": 0.5 }
}
```

Use `loot_table_ids` when a structure's loot is one table; use `chest_in_structures` to cover a
whole structure that splits loot across several tables (Bastion, Ancient City, Trial Chambers,
Villages). Setting both is an AND. See `bastion_treasure_hunt` and `nether_fortress_relic` in
`ExampleQuestProvider`.
