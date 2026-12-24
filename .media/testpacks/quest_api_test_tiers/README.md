# Quest API test pack

The dev runs of this repo (`runClient`, `runServer`) load every pack in `.media/testpacks` on their own, `/datapack list` shows `quest_api_dev/quest_api_test_tiers`. After editing a file, `/reload` is enough.
Outside the dev environment, copy this folder into `<world>/datapacks/` and restart.
The quests use the namespace `quest_api`, but they are not in the mod jar.

Start one quest: `/quest_api spawn_quest minecraft:villager <quest_id>`
Reset a giver: `/quest_api reset @e[type=<type>,limit=1,sort=nearest]`
Finish a quest: `/quest_api force_complete @e[type=<type>,limit=1,sort=nearest] <quest_id>`

## Conditions: `quest_api:conditions_test/...`

Accept the quest in survival mode and break one of its rules. The quest fails and can be accepted again.
Hover a condition with mobs, items, blocks, effects or spells: the tooltip shows them as icons.

| Quest | Task | What fails it |
|---|---|---|
| `health` | plant 3 crops | more than 50% damage, any fire damage, more than 10 healing (natural regeneration counts), below 25% health, hunger below 10 after it was at 10, slowness, poison, wither, any bad effect from a mob |
| `items` | plant 3 crops | killing an undead mob, enchanted golden apple or potion, breaking stone or logs, placing blocks in a desert pyramid, opening a chest, more than 2 armor pieces, fewer than 2 diamonds after having them |
| `combat` | kill 3 zombies | more than 20 seconds between two zombies, a zombie kill without a sword, a creeper kill without a fire spell (Spell Engine), placing a block, a sheep nearby or your pet dies. Kills with help from others don't count |
| `peaceful` | plant 3 crops | dealing damage, being targeted by a mob, sprinting, jumping, swimming, riding, sleeping, trading, `wizards:fireball` or a healing spell (Spell Engine). Progress only counts at night |
| `area_radius` | plant 3 crops | more than 8 blocks away from the giver for over 2 seconds |
| `area_places` | plant 3 crops | leaving the Nether, or leaving a desert pyramid for over 2 seconds. Only counts once you were inside |
| `timer` | plant 1 crop | 20 seconds. The timer stops when the crop is planted |
| `timer_late` | plant 3 crops | 30 seconds or a death, both only after the first crop. The timer runs until you claim |
| `one_try` | plant 1 crop | 15 seconds or `/kill`. Red cross at the giver, can't be accepted again until a reset |
| `after_fail` | plant 1 crop | nothing. Tier 2, opens after a tier 1 quest is done or failed for good |

## Tasks and rewards

| Quest | What it shows |
|---|---|
| `tasks_test/spawned_mobs` | `spawn_while_active`: up to 2 spiders in a forest (one every 3 seconds), up to 4 "Tomb Guardian" husks with 40 health, diamond sword and golden helmet in a desert pyramid (one every 4 seconds). A cow named Berta spawns for the delivery. All of them vanish when the quest ends |
| `tasks_test/filters_and_trading` | kill filters for biome, dimension, range and damage type, and trades with any villager or only a farmer or librarian |
| `tasks_test/quest_items` | quest items from mobs, chests, structures, blocks, fishing and crops |
| `rewards_test/many_rewards` | many fixed rewards and three choice groups, the reward row has to scroll |

`max_quest_mobs_per_player` in `config/quest_api/functional-server` (default 24) limits the spawned mobs. Set it to 1 and only 1 spider at a time appears.

## Tiers: pool `quest_api:tiers_test`

Tier 1 dirt, cobblestone and sand, tier 2 coal, tier 3 iron. Iron has its own `follow_quest_order` and stays locked even on a giver without tier locks.

## Example assignments

The files are in `data/quest_api_test/`. Together they use every field an assignment can have.
They only match mobs that don't spawn on their own (and jungle villagers, which have no village), so normal mobs in a dev world stay without quests.
An assignment is stored on the mob when it first gets its quests, so summon a new one after a change.

| File | Fields | Summon | Expected |
|---|---|---|---|
| `default` | only the required ones | `/summon minecraft:mule ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}` | one quest per tier, only tier 1 is open |
| `free_all` | `tier_gating` free, `selection` all, `render_message` false | `/summon minecraft:zombie_horse ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}` | all 5 quests, only iron is locked, no text above the mob |
| `full_tier_all` | `tier_gating` full_tier, `selection` all | `/summon minecraft:sniffer ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}` | coal opens only after dirt, cobblestone and sand are all done |
| `rotating` | `selection` rotating, `count`, `refresh_days` | `/summon minecraft:skeleton_horse ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}` | 2 quests, never iron. `/time add 24000` can roll a new set |
| `random_pool` | list of pools, `quest_chance`, `chunk_restriction_radius`, `selection` random_n | `/summon minecraft:illusioner ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}` | about every second one has quests, from one of two pools. While one has them, others within 1 chunk get none |
| `overrides` | both sounds, `overworld_message`, all five marker textures | `/summon minecraft:allay ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}` | grey marker, own text above the mob, bell on accept, firework on claim |
| `villager_biome` | `villager_data` with a biome | `/summon minecraft:villager ~ ~ ~ {NoAI:1b,VillagerData:{type:"minecraft:jungle",profession:"minecraft:nitwit",level:1}}` | all condition quests |
| `villager_biome_profession` | `villager_data` with biome and profession | `/summon minecraft:villager ~ ~ ~ {NoAI:1b,VillagerData:{type:"minecraft:jungle",profession:"minecraft:farmer",level:2}}` | wins over `villager_biome`: the task quests, in the quest tab of the trade window or with sneak and right-click |
| `block_quest_assignment/quest_block` | same idea for a block | `/give @s quest_api:test_quest_block` | place it (`/setblock` gives it no quests): 3 random quests on right-click. For the default (all 5, only Iron stays locked) use `/give @s quest_api:test_quest_block[quest_api:quest_pool="quest_api:tiers_test"]` |
