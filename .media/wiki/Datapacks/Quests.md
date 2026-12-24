# Quests

A quest is a JSON file under `data/<namespace>/quest/<path>.json`. One file defines one quest. A quest can hold any number of tasks, requirements and rewards.

```json
{
  "tier": 1,
  "quest_name": { "translate": "quest.mymod.gather_wheat.name" },
  "quest_description": { "translate": "quest.mymod.gather_wheat.desc" },
  "requirements": [ ... ],
  "tasks": [ ... ],
  "rewards": [ ... ]
}
```

## Fields

| Field | Required | Notes |
|---|---|---|
| `id` | no | Defaults to the file's own location |
| `tier` | **yes** | 1 or higher, no cap |
| `quest_name` / `quest_description` | no | A text component. `{entity_name}` is supported. Falls back to `quest.<namespace>.<path>.name` and `.desc` |
| `follow_quest_order` | no | `true` keeps the tier lock, `false` removes it. Left out, the giver's `tier_gating` decides. See [Tags and Pools](Tags-and-Pools) |
| `type` | no (`"all"`) | How this quest's own tasks are judged complete: `"all"`, `"order"` or `"decision"`. See [Task Completion Modes](Task-Completion-Modes) |
| `decision_count` | no (`1`) | Only used with `type: "decision"`. How many tasks must be completed |
| `task_choice_groups` | no (`[]`) | Explicit alternative to `type: "decision"`. See [Task Completion Modes](Task-Completion-Modes) |
| `required_mod` | no | The quest is only offered if this mod ID is loaded. Single tasks, rewards and requirements can be optional too, see [Optional elements](#optional-elements) |
| `requirements` | no (`[]`) | All must be met to accept. See [Requirements](Requirements) |
| `conditions` | no (`[]`) | Rules to keep while the quest is active, like a time limit. Breaking one fails the quest. See [Conditions](Conditions) |
| `retry_after_fail` | no (`true`) | Set to `false` if a failed quest can't be accepted again from the same giver. See [Conditions](Conditions#one-try-only) |
| `tasks` | **yes** | What the player must do. See [Tasks](Tasks) |
| `rewards` | **yes** | What the player gets on completion. See [Rewards](Rewards) |
| `weight` | no (`100`) | Relative pick weight against other quests in the same tier |
| `repeat_after_days` | no | The quest can be accepted again this many in-game days after completion. Without it, the quest is done for good |
| `shuffle_refreshing_quests` | no (`false`) | Only has an effect together with `repeat_after_days`. See below |
| `quest_group` | no | Only offered once the player picks this group for the pool. See [Quest Paths and Quest Lines](Quest-Paths-and-Lines) |
| `quest_line` | no | Marks this quest as a step of a named quest line. See [Quest Paths and Quest Lines](Quest-Paths-and-Lines) |
| `accept_quest_sound_override` | no | Sound ID on accept. Highest of the three priorities, see [Entity Assignments](Entity-Assignments#sound-priority). Any ID works, including ones that only exist in a resource pack |
| `finish_quest_sound_override` | no | Sound ID on claim. Highest priority |
| `overworld_available_text_override` | no | Translation key for the overworld text while the quest is available. Highest priority, see [Text, Icons and Overworld](Text-Icons-and-Overworld) |
| `overworld_finished_text_override` | no | Translation key for the overworld text once the quest is ready to claim. Highest priority |
| `quest_marker_texture_override` | no | Overrides the marker texture for one or more states. Highest priority, see [Text, Icons and Overworld](Text-Icons-and-Overworld#marker-texture-overrides) |

`follow_quest_order` decides whether you have to finish the tiered quests of a pool in order before the higher tiers unlock. If you leave it out, the giver's assignment decides, and without one the tiers are in order.

## Optional elements

A single task, reward, requirement, condition or `enhance_item` / `enhance_equipment` operation can depend on a mod. When that mod is missing, only this element is left out and the rest of the quest still works.

- An element depends on a mod when its type comes from that mod (the type's namespace, e.g. `dungeon_difficulty:increase_power_level`), or when it has its own `"required_mod": "<mod id>"`. Use the field for elements whose type is from Quest API but whose content needs a mod, e.g. an item reward with a modded item.
- A left-out task stays in the list as an invisible, always complete placeholder (`quest_api:skipped`). Task indices, saved progress and `task_order` stay the same. `{amount_<n>}` of a left-out task shows 0, so descriptions should not rely on it.
- Left-out rewards, requirements, conditions, operations and choice-pool options are removed. A choice pool's `pick` shrinks to the options left; an enhance reward with no operation left is removed.
- If every task of a quest is left out, the quest is hidden, as with a quest-level `required_mod`.
- A type that is still unknown while its mod is loaded (e.g. a typo) is an error and the quest file is skipped.

```json
{
  "tasks": [
    { "task": "quest_api:bring_item", "item_id": "minecraft:oak_log", "amount": 4 },
    { "task": "quest_api:bring_item", "item_id": "mymod:ruby", "amount": 2, "required_mod": "mymod" }
  ],
  "rewards": [
    { "reward": "quest_api:experience", "amount": 50 },
    { "reward": "quest_api:enhance_item", "operations": [
      { "type": "quest_api:repair_item" },
      { "type": "dungeon_difficulty:increase_power_level", "cap": 2 }
    ] }
  ]
}
```

Without Dungeon Difficulty the second reward only repairs; without `mymod` only the oak logs are needed.

## Repeatable quests and shuffling

Say a tier has 5 repeatable quests, each 3 days apart, and one of them has `shuffle_refreshing_quests: true`.

- The first time a player finishes one of them, its own 3-day timer starts as usual.
- Once the timer is due, the quest is not offered again. Instead, one of the other 4 repeatable quests in the tier is picked, weighted by `weight`, the same as a fresh pick.
- Only the quest whose cycle is expiring needs the flag. It decides what happens to its own refresh, not the whole tier.
- The picked quest stays offered until the player completes it. Reopening the quest screen doesn't roll a new one.

## Example quests

The mod ships a small set of example quests that cover every task, reward and requirement type. No mob offers them by default, so they never show up in a normal game. Try one with `/quest_api spawn_quest minecraft:villager <quest_id>`, or a whole pool with `/quest_api spawn minecraft:villager <pool_id>`. The JSON files are in the mod jar under `data/quest_api/quest/`.

| Pool | Shows |
|---|---|
| `quest_api:example_tasks` | Gathering, crafting, exploration, raids and trial spawners, "either one" quests |
| `quest_api:example_combat` | Kill filters, damage, healing and effect tasks, enemies that spawn while a quest is active |
| `quest_api:example_delivery` | Deliveries to several targets, to a certain villager, to a spawned and named mob |
| `quest_api:example_quest_items` | Quest items that drop from mobs, chests and blocks |
| `quest_api:example_rewards` | Item functions, loot tables, commands, choice rewards, gear upgrades, maps and teleports |
| `quest_api:example_task_order` | Ordered stages and task choice groups |
| `quest_api:example_conditions` | Time limits, limited damage, forbidden items, blocks, spells and kills, and a quest that can only be tried once |
| `quest_api:example_requirements` | Every requirement type, parts that need another mod |
| `quest_api:example_daily` | Repeatable quests that change |
| `quest_api:example_quest_path` | A quest path |
| `quest_api:example_quest_line` | A quest line |
| `quest_api:example_mod_compat` | Spell Engine, Dungeon Difficulty, Pufferfish's Skills, LevelZ, Enchant Limiter |
| `quest_api:example_presentation` | Custom marker, sounds and overworld text |
