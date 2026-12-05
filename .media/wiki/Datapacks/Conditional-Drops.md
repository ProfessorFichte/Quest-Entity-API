# Conditional Drops

`quest_api:conditional_drop` grants an item on a matching mob kill, a matching chest loot roll, or both. Both targeting blocks are optional and independent. A task with neither never grants anything.

Progress is capped at `amount`. It also corrects itself. If the player no longer holds as many matching items as they were credited for (they dropped it, died without it, or it burned), that credit is forgotten. The next matching kill or loot roll can then grant a replacement, so the task can't get stuck below `amount`.

## Mob drops: `mob_drop_filters`

- At least one of `entity_ids` or `entity_tags`.
- Optional: `damage_types`, `in_structure`, `in_biome` or `in_biome_tag`, `in_dimension`, `entity_predicate`, `villager_filter_data`. The last two are described in [Task Filters and Quest Items](Task-Filters-and-Quest-Items).
- `drop_chance` (1.0).

The item spawns at the kill.

## Chest loot: `chest_loot_filters`

- `loot_table_ids`: exact loot table IDs.
- `chest_in_structures`: structure IDs. Any chest physically inside one of them matches (OR logic).
- `drop_chance` (1.0).

```json
{
  "task": "quest_api:conditional_drop",
  "quest_item": { ... },
  "amount": 1,
  "chest_loot_filters": { "loot_table_ids": ["minecraft:blocks/stone"], "drop_chance": 0.5 }
}
```

Use `loot_table_ids` when a structure's loot comes from one table. Use `chest_in_structures` for a whole structure that splits its loot over several tables, like a Bastion, an Ancient City, Trial Chambers or a Village. If you set both blocks, they combine with AND.

Fishing: `minecraft:gameplay/fishing` rolls on every catch and then rolls one of `fishing/fish` (about 85 %), `fishing/junk` (about 10 %) or `fishing/treasure` (about 5 %, and only in open water). `drop_chance` applies to each matching table that rolls. With only `fishing/treasure`, a 0.2 chance works out to about 1 % per catch. Use `minecraft:gameplay/fishing` to get the full chance on every catch.

The structure ID of the Nether Fortress is `minecraft:fortress`.

See the `treasure_hunter_trials` pool in `ExampleQuestProvider` for examples.
