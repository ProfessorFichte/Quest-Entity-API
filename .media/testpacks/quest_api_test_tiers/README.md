# Quest API test pack: tiers, rotating, marker, spawn_while_active

Copy this folder into `<world>/datapacks/`, then `/reload` and `/datapack list` (should show `quest_api_test_tiers`).
Assignments are stored on the entity when it first gets its quests, so summon the test mobs after the reload.
Use `/summon <type> ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}` and right-click the mob (or stand near it) to open the quest GUI.
The test quests are part of this pack and use the namespace `quest_api`. They are not in the mod jar.
It also holds `reward_overflow_test`, `treasure_hunter_trials` and `filter_showcase` for GUI and tracker tests, start them with `/quest_api spawn_quest minecraft:villager <quest_id>`.

## tier_gating

Reset a mob between runs with `/quest_api reset @e[type=<type>,limit=1,sort=nearest]`.
Finish a quest with `/quest_api force_complete @e[type=<type>,limit=1,sort=nearest] <quest_id>`.

1. `order` (default, control): `/summon minecraft:chicken ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}`.
   Expected: only "Locked Test - Step 1" is open, steps 2 and 3 are locked.
   Run `force_complete ... quest_api:locked_tier_test/step_one`, reopen: step 2 opens, step 3 stays locked.
2. `free`: `/summon minecraft:cow ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}`.
   Expected: steps 1, 2 and 3 are all open from the start, nothing is locked.
3. `full_tier` + `all`: `/summon minecraft:sheep ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}`.
   Expected: all three tier 1 quests (dirt, cobblestone, sand) are listed, tier 2 (oak logs, coal) is locked.
   Complete only `quest_api:pool_behavior_test/dirt`: tier 2 must stay locked (with `order` it would open now).
   Complete `.../cobblestone` and `.../sand` too: tier 2 opens. Tier 3 (iron) stays locked until both tier 2 quests are done.

## rotating

`/summon minecraft:pig ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}` (`count` 2, `refresh_days` 1, `tier_gating` free).
Expected: exactly 2 quests are offered. Close and reopen: the same 2. The iron quest never shows up, it is locked by its own `follow_quest_order`.
Then `/time add 24000` and reopen: a new set of 2 can be rolled (same quests are possible by chance, repeat a few days).
A quest you accepted stays on the board when the set rolls, and takes one of the 2 slots.

## Marker override

`/summon minecraft:rabbit ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}` and compare with the chicken from above.
Expected: the marker above the rabbit is the grey one while a quest is available, the chicken's is the normal red one.
The quest's own override wins over the assignment, which is why this uses `locked_tier_test`, which has none.

## spawn_while_active

Quests: pool `quest_api:spawn_while_active_test`. Needs no assignment, spawn a giver directly:

`/quest_api spawn minecraft:villager quest_api:spawn_while_active_test`

1. Biome quest (`biome`): accept it, stand in a forest.
   Expected: up to 2 spiders appear around you, one every 3 seconds (`frequency_ticks` 60, `capped_amount` 2). Leaving the forest stops new spawns.
2. Structure quest (`structure`): accept it, go to a desert pyramid (`/locate structure minecraft:desert_pyramid`, then `/tp`).
   Expected: within 24 blocks of it, up to 4 husks named "Tomb Guardian" (40 health, diamond sword, golden helmet) appear inside the pyramid, one every 4 seconds.
   Complete or abandon the quest: the spawned mobs vanish.
3. Config cap: `max_quest_mobs_per_player` in `config/quest_api/functional-server` (default 24, 0 means only the vanilla cap). Set it to 1, repeat step 1, expect only 1 spider at a time.
