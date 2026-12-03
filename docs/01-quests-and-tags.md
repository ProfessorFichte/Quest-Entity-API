# Quests, Tags & Assignments

## Quests (`data/<namespace>/quest/<path>.json`)
One file can only define one quest, a quest can contain multiple tasks, requirements & rewards.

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

| Field | Required | Notes |
|---|---|---|
| `id` | no | Defaults to the file's own location |
| `tier` | **yes** | 1 or higher, no cap |
| `quest_name` / `quest_description` | no | A text component; `{entity_name}` supported. Falls back to `quest.<namespace>.<path>.name` / `.desc` |
| `follow_quest_order` | no (`true`) | If true, requires one quest from every lower tier in the pool to be done first |
| `type` | no (`"all"`) | How this quest's own `tasks` are judged complete - `"all"`, `"order"`, or `"decision"` - see [Task completion modes](#task-completion-modes) |
| `decision_count` | no (`1`) | Only used with `type: "decision"` - how many of the tasks must be completed |
| `task_choice_groups` | no (`[]`) | Explicit, more flexible alternative/complement to `type: "decision"` - see [Task completion modes](#task-completion-modes) |
| `required_mod` | no | Quest is only offered if this mod ID is loaded |
| `requirements` | no (`[]`) | Must all be met to accept - see [Requirement types](04-requirements.md) |
| `tasks` | **yes** | What the player must do - see [Task types](03-tasks.md) |
| `rewards` | **yes** | What they get on completion - see [Reward types](05-rewards.md) |
| `weight` | no (`100`) | Relative pick weight vs. other quests in the same tier |
| `repeat_after_days` | no | If set, the quest becomes acceptable again this many in-game days after completion. Otherwise it's done for good |
| `shuffle_refreshing_quests` | no (`false`) | Only meaningful with `repeat_after_days` set. Once due to refresh, offer a different weighted-random repeatable quest from the same tier instead of always re-offering this one - see below |
| `quest_group` | no | Only offered once the player picks this group for the pool - see [Quest paths](06-quest-paths-and-lines.md#quest-paths) |
| `quest_line` | no | Marks this quest as one step of a named quest line - see [Quest lines](06-quest-paths-and-lines.md#quest-lines) |
| `accept_quest_sound_override` | no | Sound id on accept, highest priority of the three - see the Assignments section for the full priority chain. Any id works, including resource-pack-only ones |
| `finish_quest_sound_override` | no | Sound id on claiming rewards, highest priority of the three |
| `overworld_available_text_override` | no | Translation key for this quest's overworld text while it's available to accept, highest priority of the three - see [Overworld text](08-text-icons-and-overworld.md#overworld-text) |
| `overworld_finished_text_override` | no | Translation key for this quest's overworld text once it's ready to claim, highest priority of the three |
| `quest_marker_texture_override` | no | Overrides the world marker texture for one or more states, highest priority - see [Marker texture overrides](08-text-icons-and-overworld.md#marker-texture-overrides) |

The `follow_quest_order` defines if you have to do the tiered *quests* in a pool in order to unlock the higher tiered quests.

**Shuffling refreshing quests.** Say a tier has 5 repeatable quests, each 3 days apart, and one of
them has `shuffle_refreshing_quests: true`. The first time a player finishes one, its own 3-day
timer starts as usual; once due, instead of offering that same quest again, one of the other 4
repeatable quests in the tier is picked (weighted by `weight`, same as a fresh pick). Only the
quest whose cycle is expiring needs the flag - it decides what happens to *its own* refresh, not
the whole tier's. The picked quest stays offered until the player actually completes it, so
reopening the quest GUI doesn't re-roll a new one each time.

## Task completion modes

The `type` how multiple *tasks within one quest* can accrue progress, or how they combine into overall completion.
It picks how a quest's own `tasks` list combines into "quest complete":

- **`"all"`** (default) - every task mandatory, any order.
- **`"order"`** - tasks unlock one at a time. Each task type has an optional `task_order` field
  (an integer); a task only accepts progress once every task with a strictly *smaller* `task_order`
  is complete. Omit it and a task falls back to its plain position in the `tasks` list, so you only
  need to set it explicitly if you want the enforced order to differ from list order:
  ```json
  { "task": "quest_api:mine_block", "task_order": 0, "block_id": "minecraft:oak_log", "amount": 3 }
  ```
  A locked task renders dimmed with a "(Locked)" suffix in the quest GUI and simply doesn't
  progress from matching events - including `bring_item`, whose live inventory-to-progress sync
  also reads 0 while locked, so having the item already in your inventory can't complete it out of
  order.
- **`"decision"`** - the entire `tasks` list becomes one "pick `decision_count` of them" group, a
  shorthand equivalent to giving every task the same `choice_group` label. Whenever the whole task
  list is exactly one choice group this way (via `"decision"`, or a single `choice_group` label
  spanning every task), the GUI replaces the "Tasks:" header with "Choose Tasks: (X/Y)" (required
  count / total tasks) instead of a per-task "(OR)" hint.

For anything more specific than "the whole quest is one choice" - partial groups, multiple separate
groups, or a group mixed with mandatory tasks - tag the tasks directly instead (works alongside
`type: "order"`/`"all"`, since it's independent of `type`). Every task type has an optional
`choice_group` field (a string label); tasks sharing the same label form one "OR" group, and any
task without one is still mandatory as usual:

```json
{
  "tasks": [
    { "task": "quest_api:bring_item", "item_id": "minecraft:iron_ingot", "choice_group": "ingot" },
    { "task": "quest_api:bring_item", "item_id": "minecraft:gold_ingot", "choice_group": "ingot" }
  ]
}
```

That's the whole setup for a plain "pick 1 of these" group - the label is right there on each task,
so there's nothing to cross-reference. A group defaults to `required_count: 1`; to raise it, add an
override entry to `task_choice_groups` matching the label by `group_id`:

```json
{ "task_choice_groups": [ { "group_id": "ingot", "required_count": 2 } ] }
```

In datagen, tag each alternative via that task type's own `.choiceGroup("id")` builder call before
adding it:

```java
.task(BringItemTask.builder().item(Items.IRON_INGOT).amount(1).choiceGroup("ingot").build())
.task(BringItemTask.builder().item(Items.GOLD_INGOT).amount(1).choiceGroup("ingot").build())
```

Grouped tasks still each show their own literal completion in the GUI (a non-last member of a
*partial* group - one that doesn't cover every task in the quest - gets an "(OR)" hint appended;
see above for the "whole quest is one group" case, which uses the header instead); only overall
quest completion - and the claim button - respects the group. On claim, only the group's actual
satisfying member(s) are consumed/required - the first
`required_count` (in list order) that are individually complete - so if the player happens to have
both alternatives (e.g. both an iron and a gold ingot), only the one that satisfied the group is
taken; the other is left untouched. See `quest_api:task_choice_group_test`.

`type: "order"` and `choice_group` aren't aware of each other: under `"order"`, a later task is
locked until *every* earlier task is complete regardless of grouping, so combining the two on tasks
that share a group can effectively cancel the "OR" out - avoid pairing them on the same quest unless
you've worked through the interaction.

## Tags (`data/<namespace>/tags/quests/<name>.json`)

Standard vanilla tag format - the only way to group quests into a pool.

```json
{ "replace": false, "values": [ "mymod:villager/gather_wheat", "mymod:villager/kill_zombies" ] }
```

## Assignments (`data/<namespace>/entity_quest_assignment/<name>.json`)

Attaches a tag to entities you didn't write code for (e.g. vanilla villagers).

```json
{
  "entity_id": "minecraft:villager",
  "quest_pool": ["mymod:villager"],
  "quest_chance": 0.5,
  "villager_data": { "biome_type": "plains", "profession": "farmer" }
}
```

| Field | Required | Notes |
|---|---|---|
| `entity_id` | **yes** | Vanilla or modded entity type |
| `quest_pool` | **yes** | A tag reference, or a list of them (one picked at random per entity) |
| `quest_chance` | no (`1.0`) | Chance this assignment triggers for a matching entity |
| `chunk_restriction_radius` | no | Only one entity within this many chunks holds this assignment at a time (`0` = same chunk). Freed when that entity dies |
| `villager_data` | no | Villager-only. `biome_type` (`plains`/`desert`/`jungle`/`savanna`/`snow`/`swamp`/`taiga`) and/or `profession` (`farmer`, or a full id like `wizards:wizard_merchant`) |
| `accept_quest_sound_override` | no | Sound id on accept, for every entity carrying this assignment |
| `finish_quest_sound_override` | no | Sound id on claiming rewards, for every entity carrying this assignment |
| `overworld_message` | no | Overworld text override for every entity carrying this assignment - see [Overworld text](08-text-icons-and-overworld.md#overworld-text) |
| `quest_marker_texture_override` | no | World marker texture override for every entity carrying this assignment - see [Marker texture overrides](08-text-icons-and-overworld.md#marker-texture-overrides) |

If several assignments match one entity, the most specific wins (biome+profession > either > neither),
then `quest_chance` is rolled. Villagers re-check on profession change; existing progress is kept.

**Accept/finish sound priority.** Three places can set the accept/finish sound, lowest priority
first: the `accept_quest_sound`/`finish_quest_sound` [config](10-commands-and-configuration.md#configuration) default, this
assignment's own override (above), and the accepted/claimed quest's own
`accept_quest_sound_override`/`finish_quest_sound_override` (see the Quests field table above).
Whichever is set at the highest tier wins.
