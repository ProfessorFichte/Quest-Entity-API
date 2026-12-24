# Target Item Rewards

Target-item rewards change an item the player already owns, instead of giving a new one. On claim, the quest screen shows a slot where the player picks which item to apply it to. The picker offers the main inventory, the hotbar, worn armor and the offhand. If only one item fits, it is picked automatically.

| Type | Fields |
|---|---|
| `quest_api:enchant_randomly` | `level_cap` (1). A random valid enchantment that isn't already on the item |
| `quest_api:enchant_specific` | `enchantment_id`, `level` (1) |
| `quest_api:upgrade_enchantment` | `enchantment_id`, `amount` (1), `cap` (the enchantment's normal maximum). Raises an enchantment the item already has. See [Upgrade enchantment](#upgrade-enchantment) |
| `quest_api:repair_item` | None. Fully repairs durability |
| `spell_engine:spell_bind` | (Spell Engine) one of `spell_id` or `spell_pool`. Optional `clear_existing` (false), `restriction_item_tag`, `max_spell_cap`. See [Spell bind](#spell-bind) |
| `dungeon_difficulty:increase_power_level` | (Dungeon Difficulty) `amount` (1), `cap` (uncapped). Items at or above `cap` are skipped and never lowered |
| `enchant_limiter:increase_enchant_slots` | (Enchant Limiter) `amount` (1), `cap` (uncapped). Items at or above `cap` are skipped and never lowered |
| `quest_api:enhance_item` | `operations`. Bundles any of the seven above onto one picked item. Optional `restriction_item_tag` |
| `quest_api:enhance_equipment` | `operations`, optional `slots` and `restriction_item_tag`. Applies to worn and held gear. Only a spell bind asks for a pick. See [Equipment rewards](#equipment-rewards) |

## enhance_item

```json
{
  "reward": "quest_api:enhance_item",
  "restriction_item_tag": "minecraft:swords",
  "operations": [
    { "type": "quest_api:repair_item" },
    { "type": "quest_api:enchant_specific", "enchantment_id": "minecraft:sharpness", "level": 3 }
  ]
}
```

- Each operation uses the fields of its standalone reward, with `type` in place of `reward`.
- An operation that doesn't fit the chosen item is skipped with a warning.
- `restriction_item_tag` limits the picker to stacks in that tag, on top of what each operation accepts. The example above only offers swords, even though `repair_item` alone would accept any damageable item.

## Upgrade enchantment

`quest_api:upgrade_enchantment` raises an enchantment that is already on the item. Only items that have it and are below `cap` are offered.

```json
{ "reward": "quest_api:upgrade_enchantment", "enchantment_id": "minecraft:protection", "amount": 1, "cap": 5 }
```

- Without `cap` the enchantment stops at its normal maximum. A higher `cap` goes past it, the example turns Protection IV into Protection V.
- `cap` can be at most 255.
- Enchanted books are not offered, only items that carry the enchantment themselves.

## Spell bind

`spell_engine:spell_bind` puts a spell on the picked item. Use `spell_id` for one fixed spell, or `spell_pool` (a spell tag) to roll a random one from that tag. A spell the item already has is never bound again, and the roll only picks spells the item doesn't have yet.

```json
{
  "reward": "spell_engine:spell_bind",
  "spell_pool": "wizards:spell_book/fire",
  "restriction_item_tag": "rpg_series:weapon_type/damage_staff",
  "max_spell_cap": 3
}
```

- `restriction_item_tag`: only items in this tag show up in the picker.
- `max_spell_cap`: items that already have this many spells aren't offered.
- `clear_existing`: removes the item's spells first, so only the new one is left.

An item with nothing left to bind, because it is at the cap or has every spell of the pool, isn't offered in the picker.

## Equipment rewards

`quest_api:enhance_equipment` applies its operations to what the player wears or holds when the rewards are claimed. It also works as an option inside a choice pool.

| Field | Meaning |
|---|---|
| `operations` | Required. The same operation list as `enhance_item` |
| `slots` | Optional list of `head`, `chest`, `legs`, `feet`, `mainhand`, `offhand`. Default is all six. `body` is rejected |
| `restriction_item_tag` | Optional. Only items in this tag are touched |
| `texture_override_id` | Optional icon override |

```json
{
  "reward": "quest_api:enhance_equipment",
  "slots": ["head", "chest", "legs", "feet"],
  "operations": [
    { "type": "quest_api:repair_item" },
    { "type": "quest_api:enchant_randomly", "level_cap": 2 }
  ]
}
```

- Slots are checked in the order listed. Empty slots and items an operation doesn't fit are skipped.
- A `spell_engine:spell_bind` operation is applied to one item per reward only. As a plain entry in `rewards`, the quest screen shows a picker with the fitting items from the listed `slots`. The player has to pick when more than one fits. This works the same way when the reward is a choice-pool option.
- If nothing fits, the player gets a chat message and nothing happens. Undamaged gear under `quest_api:repair_item` counts as fine and causes no message.

## Item reward functions

These go in the `functions` list of `quest_api:item`.

| Type | Fields |
|---|---|
| `quest_api:set_enchantments` | `enchantments` (`[{"id", "level"}]`), `add` (true merges). On `minecraft:book` the reward becomes an enchanted book that works at the anvil |
| `quest_api:random_enchantment` | `level_cap` (1), `treasure` (false). Adds one random enchantment an enchanting table could give (no curses, treasure like Mending only with `treasure: true`). On `minecraft:book` the reward becomes an enchanted book. The preview shows a plain enchanted book, the enchantment is rolled on claim |
| `quest_api:set_count` | `count` |
| `quest_api:set_name` | `name` (text component) |
| `quest_api:set_lore` | `lore` (list of text components) |
| `quest_api:set_components` | `components`. A raw component patch in loot table format |
| `quest_api:set_power_level` | (Dungeon Difficulty) `level` |
