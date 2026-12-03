# Text, Icons & Overworld Presentation

## Description Text Mutators
- In `quest_name`/`quest_description`, `{entity_name}` is replaced with the actual quest-giver entity name.
- `{amount}` / `{amount_0}` / `{amount_1}`… is replaced with each task's target amount (in task order); and a task
- can contribute its own placeholders (e.g. `entity_kill`'s `{min_range}` / `{max_range}` / `{min_power_level}`).
- `{player_name}` is also supported (in overworld text below - see [Overworld text](#overworld-text)), replaced with the nearby/accepting player's name.

## Icon overrides

Every task, requirement, and reward accepts `texture_override_id`, replacing its GUI icon with a
custom 16x16 texture:

```json
{ "task": "quest_api:entity_kill", "entity_id": "minecraft:zombie", "amount": 3, "texture_override_id": "mymod:textures/gui/undead_bounty.png" }
```

## Overworld text

When `overworld_text_enabled` is on, a quest giver speaks a line of text in the world below its
marker: the available message while it has a quest you can accept, the finished message once one's
ready to claim. Each only ever gets typed out (see `text_typewriter_enabled`) the first time you
approach that entity in a client session (governed by `entity_sync_radius`, since that's what
controls when the server syncs the giver to you at all), stays up for about 15 seconds once fully
typed, then fades out over `overworld_text_fade_ms` before hiding. Long lines wrap onto a new line
at a sentence or comma boundary rather than mid-word. The text always stays above the entity's own
body and below the marker - if there isn't room for both, the marker lifts higher just while the
text is showing, then settles back down once it hides. If several quest givers are clustered within
a few blocks of each other, only one shows its text at a time - the rest wait their turn instead of
all talking over each other at once.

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
| `render_message` | no | Force overworld text on/off for entities carrying this assignment, regardless of the global config |
| `override_quest_available_text` | no | Translation key, shown instead of the default available message |
| `override_quest_finished_text` | no | Translation key, shown instead of the default finished message |

**Overworld text priority.** Same shape as the sound priority above, lowest first: the
`rendered_text.quest_api.quest_available_default_message`/`quest_finished_default_message` lang
keys, this assignment's `overworld_message` override, and the quest's own
`overworld_available_text_override`/`overworld_finished_text_override` (see the Quests field table
in [Quests, Tags & Assignments](01-quests-and-tags.md)). `render_message` is the odd one out - it's assignment-only, no quest-level equivalent, and
wins over the global `overworld_text_enabled` config in either direction.

## Marker texture overrides

The floating world marker has 5 states - `available` (red, quests to accept), `active` (grey, one
in progress), `ready` (green, one done and claimable), `done` (checkmark, nothing left to accept)
and `enraged` (hit-cooldown). Any of them can be swapped for a custom 16x16 texture, on a quest, an
entity/block assignment, or both:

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
| `available` | no | Texture shown while quests are available to accept |
| `active` | no | Texture shown while a quest is in progress |
| `ready` | no | Texture shown once a quest is done and claimable |
| `done` | no | Texture shown once nothing's left to accept |
| `enraged` | no | Texture shown during the hit-interaction cooldown |

**Priority**, same shape as the sound/text overrides above: the default texture for that state,
this assignment's override, and the quest's own override (see the Quests field table in
[Quests, Tags & Assignments](01-quests-and-tags.md)) - the quest wins. A quest's own override only applies to `available`/`active`/`ready`, since `done` and
`enraged` aren't tied to any one quest; those two only ever come from the assignment.
