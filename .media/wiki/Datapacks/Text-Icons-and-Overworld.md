# Text, Icons and Overworld

## Text placeholders

In `quest_name` and `quest_description`:

- `{entity_name}` is replaced with the quest giver's name.
- `{amount}`, `{amount_0}`, `{amount_1}` and so on are replaced with each task's target amount, in task order. A task can add its own placeholders. For example, `entity_kill` has `{min_range}`, `{max_range}` and `{min_power_level}`.
- `{player_name}` is replaced with the name of the nearby or accepting player. It is also supported in overworld text.

## Icon overrides

Every task, requirement and reward accepts `texture_override_id`. It replaces the icon in the GUI with a custom 16x16 texture.

```json
{ "task": "quest_api:entity_kill", "entity_id": "minecraft:zombie", "amount": 3, "texture_override_id": "mymod:textures/gui/undead_bounty.png" }
```

## Overworld text

When `overworld_text_enabled` is on, a quest giver speaks a line of text below its marker. The available message shows while it has a quest you can accept. The finished message shows once a quest is ready to claim.

- The text is typed out the first time you approach that giver in a client session. This is `text_typewriter_enabled`. Approaching is measured with `entity_sync_radius`, which decides when the server syncs the giver to you.
- Once fully typed, the text stays for about 15 seconds. Then it fades out over `overworld_text_fade_ms` and is hidden.
- Long lines wrap onto a new line at a sentence or comma. They don't break in the middle of a word.
- The text stays above the giver's body and below its marker. If there isn't room for both, the marker lifts higher while the text is shown.
- If several givers are within a few blocks of each other, only one shows its text at a time. The others wait their turn.

```json
{
  "entity_id": "minecraft:villager",
  "quest_pool": "quest_api:harvest_test",
  "overworld_message": {
    "render_message": true,
    "override_quest_available_text": "rendered_text.quest_api.quest_available_villager_message_override",
    "override_quest_finished_text": "rendered_text.quest_api.quest_finished_villager_message_override"
  }
}
```

| Field | Required | Notes |
|---|---|---|
| `render_message` | no | `false` hides the overworld text for entities with this assignment. `true` is the default and doesn't turn on text that the global config has turned off |
| `override_quest_available_text` | no | Translation key, shown instead of the default available message |
| `override_quest_finished_text` | no | Translation key, shown instead of the default finished message |

**Priority.** The lowest priority is applied first:

1. The `rendered_text.quest_api.quest_available_default_message` and `quest_finished_default_message` lang keys.
2. The `overworld_message` of the assignment.
3. The quest's own `overworld_available_text_override` and `overworld_finished_text_override`. See [Quests](Quests).

`render_message` only exists on assignments. It can hide the text, but it can't show text while `overworld_text_enabled` is off. That client setting always wins.

## Marker texture overrides

The marker has five states:

| State | Shown when | Default look |
|---|---|---|
| `available` | Quests are available to accept | Red |
| `active` | A quest is in progress | Grey |
| `ready` | A quest is done and can be claimed | Green |
| `done` | Nothing is left to accept | Checkmark |
| `enraged` | During the hit cooldown | Hit-cooldown marker |

Any state can be swapped for a custom 16x16 texture. This works on a quest, on an assignment or on both.

```json
{
  "entity_id": "minecraft:villager",
  "quest_pool": "quest_api:harvest_test",
  "quest_marker_texture_override": {
    "available": "mymod:textures/gui/marker/harvest_available.png",
    "ready": "mymod:textures/gui/marker/harvest_ready.png"
  }
}
```

| Field | Required | Notes |
|---|---|---|
| `available` | no | Shown while quests are available |
| `active` | no | Shown while a quest is in progress |
| `ready` | no | Shown once a quest is done and claimable |
| `done` | no | Shown once nothing is left to accept |
| `enraged` | no | Shown during the hit cooldown |

**Priority.** The default texture for that state is the lowest. Then the assignment's override, then the quest's own override. The quest wins. A quest's override only applies to `available`, `active` and `ready`. `done` and `enraged` aren't tied to one quest, so only an assignment can set them. See [Quests](Quests).
