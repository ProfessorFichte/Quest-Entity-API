# Quest Paths & Quest Lines

## Quest paths

Branches a pool invisibly. A quest with a `quest_group` is only offered to players who've chosen
that group for the pool; a quest without one is offered to everyone. The player chooses via the
`quest_api:set_quest_group` reward, usually as one option in a reward choice pool:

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

Once "fire" is picked, only `quest_group: "fire"` quests come up for that player in this pool. The
choice is per-entity. `/quest_api reset` clears it. Add a `texture_override_id` to a `set_quest_group`
option to give it an icon. See the `wizard_paths` pool in `ExampleQuestProvider` for a full example.

## Quest lines

The visible version of quest paths: a menu the player clicks through to pick one of several
mutually-exclusive stories, then works through its steps. A quest line is two ordinary quests wired
together:

- **The root** - a normal quest whose only task is `quest_api:quest_line_choice`. Accept it, then its
  task row becomes a row of clickable line icons. Clicking one picks that line.
- **The steps** - normal quests tagged `quest_line: "<line_id>"`, at higher tiers in the *same pool*
  as the root, each authored with `follow_quest_order: false`. A step is offered only while its line
  is the player's active one, and only once every lower-tier step in the same line is done.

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

Each `line_options` entry needs `id`, `display_name`, and a 16x16 `icon_texture_id`; `description`
and `required_mod` are optional. The root's own reward becomes claimable only once every line it
offers has a completed step-chain. A player can have one line active per giver at a time; clicking
the active line's icon (or the root's checkbox) opens a confirm-dismiss dialog to cancel it. Steps
need `follow_quest_order: false` so they don't deadlock against the root. See the
`epic_monster_story` pool in `ExampleQuestProvider` for a worked example.
