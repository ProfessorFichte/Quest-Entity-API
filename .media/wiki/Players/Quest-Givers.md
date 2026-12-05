# Quest Givers

Quest givers are the entities or blocks that offer quests. A villager can be one, once a datapack assigns it a quest pool. Mods can add their own, see [Mod Author API](Mod-Author-API).

## Finding and talking to a giver

- Right-click a quest giver to open its quest screen. Villagers and wandering traders get a button on their trade screen instead.
- You have to be within 8 blocks to open the menu, accept, claim or dismiss quests. This is `interaction_range` in the config.
- Only the quests the giver offers you are shown. Operators see every quest of the giver's pools, but accepting a locked quest is still refused by the server.

## Markers

The exclamation mark above a giver shows its state:

- Red and bobbing: quests are available to accept.
- Grey: a quest is in progress.
- Green: a completed quest is ready to claim.

Each state can use a custom texture, see [Text, Icons and Overworld](Text-Icons-and-Overworld).

## Progress

- Every player has their own progress with each giver.
- A player can have one active quest per giver at a time.
- If the quest giver dies, the active quest's progress is cleared.
- Accepting a quest flags the giver so it can't despawn. This only applies to mobs.

## Hitting a giver

With `hit_cooldown_enabled` on (the default), hitting a giver cancels your active quest and puts the giver on cooldown for `hit_cooldown_minutes` (5 by default). While on cooldown, the giver refuses interaction.

## Overworld text

If `overworld_text_enabled` is on, a giver can speak a short line above its marker when you approach it. See [Text, Icons and Overworld](Text-Icons-and-Overworld).
