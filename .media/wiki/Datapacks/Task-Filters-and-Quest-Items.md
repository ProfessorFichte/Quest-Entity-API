# Task Filters and Quest Items

These options narrow what a task matches. Several tasks can use them.

## item_predicate

Used on `bring_item` and `deliver_item`. It narrows which stacks count, on top of `item_id` or `quest_item`.

```json
"item_predicate": {
  "has_components": ["minecraft:enchantments"],
  "any_of_tags": ["minecraft:swords"]
}
```

- `has_components`: every listed data component must be on the stack.
- `any_of_tags`: the stack must be in at least one listed item tag. Write the bare tag ID, without `#`.

## villager_filter_data

Used on `deliver_item`, `entity_kill`, `trade_with_villager` and the `mob_drop_filters` of `conditional_drop`. It only matches villagers that pass every field that is set.

```json
"villager_filter_data": {
  "profession_ids": ["fletcher", "mason"],
  "biome_ids": ["plains", "desert"],
  "biome_tags": ["minecraft:is_forest"],
  "trading_level": 1
}
```

- A bare profession like `"mason"` resolves to `minecraft:mason`.
- `trading_level` is a minimum. A value of 3 also matches levels 4 and 5.
- Empty or missing fields don't filter.

## entity_predicate

Used on `deliver_item`, the `filters` of `entity_kill`, and the `mob_drop_filters` of `conditional_drop`. It matches an entity without needing a registry lookup.

```json
"entity_predicate": {
  "equipment_items": ["minecraft:diamond_helmet"],
  "equipment_tags": ["minecraft:trimmable_armor"],
  "required_effects": ["minecraft:weakness"],
  "custom_name": "Sir Reginald",
  "nbt": "{ArmorItems:[{},{},{},{id:\"minecraft:player_head\"}]}"
}
```

- `equipment_items` and `equipment_tags`: every armor and hand slot is checked. Each listed item or tag must be worn somewhere.
- `required_effects`: the entity must have all of them.
- `nbt`: a partial NBT match against the entity's saved form, using the same subset rule as Minecraft's own predicates. Use it for anything the other fields don't cover, like custom player-head textures, professions or attribute overrides.

## Quest items

`bring_item`, `deliver_item` and `conditional_drop` can use a quest-only item defined inline. No registration is needed. Give the task a `quest_item` instead of `item_id`.

```json
{
  "task": "quest_api:bring_item",
  "quest_item": {
    "texture": "mymod:item/smiths_hammer",
    "name": { "translate": "quest_item.mymod.smiths_hammer" },
    "custom_model_data": 1001,
    "rarity": "rare"
  },
  "amount": 1
}
```

| Field | Required | Notes |
|---|---|---|
| `texture` | no | Icon texture, the same as the `layer0` of any model. Without it, the model falls back to `quest_api:item/quest_item_default`, which is not bundled. Fine while prototyping |
| `name` | **yes** | A text component |
| `custom_model_data` | **yes** | An integer you pick. It must be unique across all quest items |
| `rarity` | no (`common`) | `common`, `uncommon`, `rare` or `epic`. Sets the name color |

All quest items share one base item, `quest_api:quest_item`. The `custom_model_data` value tells them apart. So each value must be unique, across all mods. Different mod IDs don't separate them. Two mods that pick the same number collide, and datagen can't catch that, since each mod builds on its own. Pick a range that is unlikely to clash, for example based on a hash of your mod ID.

In datagen, `questItem(...)` builds one and `QuestItemModelProvider` generates its model. Datagen fails the build if two different quest items in the same mod use the same `custom_model_data`.

Every mod ships its item models as `assets/<your mod id>/models/item/quest_item/<custom_model_data>.json`. You don't touch `quest_api:quest_item` itself. Quest API finds these models on every resource reload and shows the right one for each stack. Without a model the item keeps the default quest item texture.

## Recycling quest items

Right-clicking a grindstone while holding a quest item uses up one item and gives 1 experience point. Vanilla's grindstone menu only accepts damageable or enchanted items, so this is a plain right-click on the block.
