# Task Completion Modes

The `type` field of a quest decides how its tasks combine into "quest complete". See [Quests](Quests) for where it goes.

## `"all"` (default)

Every task is mandatory, in any order.

## `"order"`

Tasks unlock one at a time. Each task can have a `task_order` integer. A task only accepts progress once every task with a smaller `task_order` is complete.

If you leave out `task_order`, the task uses its position in the `tasks` list. Set it only when the order should differ from the list order.

```json
{ "task": "quest_api:mine_block", "task_order": 0, "block_id": "minecraft:oak_log", "amount": 3 }
```

When a quest has more than one stage, the quest screen shows a "Stage X/Y" line above the task list.

A locked task is shown dimmed with a "(Locked)" suffix in the quest screen. It doesn't progress from matching events. This includes `bring_item`. Its live inventory sync also reads 0 while the task is locked. So an item you already carry can't complete a task out of order.

## `"decision"`

The whole `tasks` list becomes one "pick `decision_count` of them" group. It is a shorthand for giving every task the same `choice_group`. When the whole task list is one choice group like this, the quest screen shows "Choose Tasks: (X/Y)" in place of the "Tasks:" header.

## Choice groups

For anything more specific than "the whole quest is one choice", tag the tasks directly. Every task type accepts an optional `choice_group` label. Tasks with the same label form one "OR" group. A task without a label is still mandatory.

```json
{
  "tasks": [
    { "task": "quest_api:bring_item", "item_id": "minecraft:iron_ingot", "choice_group": "ingot" },
    { "task": "quest_api:bring_item", "item_id": "minecraft:gold_ingot", "choice_group": "ingot" }
  ]
}
```

A group's `required_count` defaults to 1. To require more, add an override to `task_choice_groups`. It matches the label by `group_id`.

```json
{ "task_choice_groups": [ { "group_id": "ingot", "required_count": 2 } ] }
```

Each task in a group still shows its own progress. A non-last member of a partial group gets an "(OR)" hint. Only the overall quest completion and the claim button respect the group.

When rewards are claimed, only the members that satisfied the group are taken. These are the first `required_count` members in list order that are complete. If the player has both an iron and a gold ingot, only one is taken.

You can mix `type: "order"` with choice groups. Tasks that share a `task_order` form one stage and run side by side. An unfinished member of a group counts as done for later stages once its group is satisfied. So a stage like "kill a blaze or a wither skeleton" unlocks the next stage after either kill.

## Datagen

In datagen, tag each alternative with that task type's `.choiceGroup("id")` builder call.

```java
.task(BringItemTask.builder().item(Items.IRON_INGOT).amount(1).choiceGroup("ingot").build())
.task(BringItemTask.builder().item(Items.GOLD_INGOT).amount(1).choiceGroup("ingot").build())
```
