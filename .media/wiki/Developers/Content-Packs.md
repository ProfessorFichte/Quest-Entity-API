# Content Packs

Quest content doesn't have to live inside a mod jar. You can ship it as a standalone datapack and resource pack. The repository has working examples in its `packs/` folder, such as `rpg_series_quests` and `villager_quests`, each with Fabric and NeoForge variants.

A pack keeps its data and assets in `src/main/resources`, next to a `pack.mcmeta`. The quest data uses the usual layout:

- `data/<namespace>/quest/`: quest files, see [Quests](Quests)
- `data/<namespace>/tags/quests/`: pools, see [Tags and Pools](Tags-and-Pools)
- `data/<namespace>/entity_quest_assignment/`: entity assignments, see [Entity Assignments](Entity-Assignments)
- `assets/`: textures, lang and models for the content

Each example also has its own mod metadata, a `fabric.mod.json` or a `neoforge.mods.toml`.
