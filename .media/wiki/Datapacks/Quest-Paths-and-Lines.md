# Quest Paths and Quest Lines

## Quest paths

A quest path branches a pool without showing it. A quest with a `quest_group` is only offered to players who chose that group for the pool. A quest without one is offered to everyone.

The player chooses with the `quest_api:set_quest_group` reward, usually as one option in a reward choice pool. See [Rewards](Rewards#reward-choice-pools).

```json
{
  "rewards": [
    { "pick": 1, "options": [
      { "reward": { "reward": "quest_api:set_quest_group", "group": "fire" } },
      { "reward": { "reward": "quest_api:set_quest_group", "group": "frost" } }
    ] }
  ]
}
```

```json
{ "tier": 2, "quest_group": "fire", "tasks": [ ... ], "rewards": [ ... ] }
{ "tier": 2, "quest_group": "frost", "tasks": [ ... ], "rewards": [ ... ] }
```

Once "fire" is picked, only the `quest_group: "fire"` quests come up for that player in this pool. The choice is kept per giver. `/quest_api reset` clears it. Add a `texture_override_id` to a `set_quest_group` option to give it an icon.

The `example_quest_path` pool in `ExampleQuestProvider` is a full example.

## Quest lines

A quest line is the visible version of a quest path. The player clicks through a menu, picks one of several separate stories, and then works through its steps. A quest line is two kinds of quests wired together.

- **The root**: a normal quest whose only task is `quest_api:quest_line_choice`. After accepting it, the task row shows a row of clickable line icons. Clicking one picks that line.
- **The steps**: normal quests with `quest_line: "<line_id>"`, at higher tiers in the same pool as the root. Each one needs `follow_quest_order: false`. A step is offered only while its line is the player's active line, and only once every lower-tier step of the same line is done.

```json
{
  "tier": 2,
  "tasks": [ {
    "task": "quest_api:quest_line_choice",
    "line_options": [
      { "id": "trial_of_fire", "display_name": { "text": "Trial of Fire" }, "icon_texture_id": "mymod:textures/gui/fire.png" },
      { "id": "trial_of_frost", "display_name": { "text": "Trial of Frost" }, "icon_texture_id": "mymod:textures/gui/frost.png", "required_mod": "some_mod" }
    ]
  } ],
  "rewards": [ { "reward": "quest_api:item", "item_id": "minecraft:netherite_ingot", "amount": 1 } ]
}
```

```json
{ "tier": 3, "quest_line": "trial_of_fire", "follow_quest_order": false, "tasks": [ ... ], "rewards": [ ... ] }
```

- Each `line_options` entry needs `id`, `display_name` and a 16x16 `icon_texture_id`. `description` and `required_mod` are optional.
- The root's own reward can only be claimed once every line it offers has a completed chain of steps.
- A player can have one line active per giver. Clicking the active line's icon, or the root's **Abandon** button, opens a dialog to cancel it.
- Steps need `follow_quest_order: false`, so they don't wait on the root.

The `example_quest_line` pool in `ExampleQuestProvider` is a full example.
