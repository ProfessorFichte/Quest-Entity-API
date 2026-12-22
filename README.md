<!-- IMAGE: .media/images/quest_api_banner.png | Quest API banner -->

<div align="center" style="text-align:center">
<h1> Create quests for entities or blocks!</h1>
<!-- TODO: CurseForge badge, Quest API slug unknown -->
<!-- TODO: Modrinth badge, Quest API slug unknown -->
<a href="https://discord.com/invite/AShKd5XrTu"><img src="https://img.shields.io/discord/1209063880790376468?style=for-the-badge&amp;logo=discord&amp;label=discord&amp;labelColor=black&amp;color=grey" alt="Discord"></a> <a href="https://ko-fi.com/fichteee"><img src="https://img.shields.io/badge/donations-black?style=for-the-badge&amp;logo=kofi&amp;labelColor=black&amp;color=grey" alt="Ko-fi"></a> <a href="https://github.com/ProfessorFichte/Quest-Entity-API"><img src="https://img.shields.io/badge/github-black?style=for-the-badge&amp;logo=github&amp;labelColor=black&amp;color=grey" alt="GitHub"></a>
</div>

---

A villager, a custom mob or anything else can give one or more quests with tasks, requirements and rewards.
Everything is defined in JSON. If you're a mod author and want to hook your own entities or blocks in directly, there's a small Java API for that.

---

## 📂 Installation


**IMPORTANT:** On its own this mod does nothing. Quests only show up once a content mod or datapack that adds quests is installed.

### 🚨 Required Mods

<table>
<thead><tr><th>Mod</th><th>Download</th></tr></thead>
<tbody>
<tr><td><b>Fabric API</b> (Fabric only)</td><td><a href="https://www.curseforge.com/minecraft/mc-mods/fabric-api"><img src="https://img.shields.io/badge/-CurseForge-F16436?style=flat-square&logo=curseforge&logoColor=white" alt="CurseForge"></a> <a href="https://modrinth.com/mod/fabric-api"><img src="https://img.shields.io/badge/-Modrinth-00AF5C?style=flat-square&logo=modrinth&logoColor=white" alt="Modrinth"></a></td></tr>
<tr><td><b>Cloth Config</b></td><td><!-- TODO: CurseForge link, Cloth Config slug unknown --><a href="https://modrinth.com/mod/cloth-config"><img src="https://img.shields.io/badge/-Modrinth-00AF5C?style=flat-square&logo=modrinth&logoColor=white" alt="Modrinth"></a></td></tr>
<tr><td><b>More RPG Library</b> (2.9.0 or newer)</td><td><a href="https://www.curseforge.com/minecraft/mc-mods/more-rpg-library"><img src="https://img.shields.io/badge/-CurseForge-F16436?style=flat-square&logo=curseforge&logoColor=white" alt="CurseForge"></a> <a href="https://modrinth.com/mod/more-rpg-library"><img src="https://img.shields.io/badge/-Modrinth-00AF5C?style=flat-square&logo=modrinth&logoColor=white" alt="Modrinth"></a></td></tr>
</tbody></table>

### 👍 Highly Recommended / Compatibility Mods

<details>
<summary><b>Show recommended &amp; compatible mods</b></summary>

<table>
<thead><tr><th>Mod</th><th>Compatibility Info</th><th>Download</th></tr></thead>
<tbody>
<tr><td><b>Spell Engine</b></td><td>Spell tasks, spell filters and spell rewards (version 1.10.7 or newer)</td><td><a href="https://www.curseforge.com/minecraft/mc-mods/spell-engine"><img src="https://img.shields.io/badge/-CurseForge-F16436?style=flat-square&logo=curseforge&logoColor=white" alt="CurseForge"></a> <a href="https://modrinth.com/mod/spell-engine"><img src="https://img.shields.io/badge/-Modrinth-00AF5C?style=flat-square&logo=modrinth&logoColor=white" alt="Modrinth"></a></td></tr>
<tr><td><b>Pufferfish's Skills</b></td><td>Skill experience and skill level rewards</td><td><!-- TODO: CurseForge link --><a href="https://modrinth.com/mod/skills"><img src="https://img.shields.io/badge/-Modrinth-00AF5C?style=flat-square&logo=modrinth&logoColor=white" alt="Modrinth"></a></td></tr>
<tr><td><b>Dungeon Difficulty</b></td><td>Power level rewards, item functions and filters</td><td><!-- TODO: CurseForge link --><a href="https://modrinth.com/mod/dungeon-difficulty"><img src="https://img.shields.io/badge/-Modrinth-00AF5C?style=flat-square&logo=modrinth&logoColor=white" alt="Modrinth"></a></td></tr>
<tr><td><b>Enchant Limiter</b></td><td>Reward that increases the enchant slots of an item</td><td><!-- TODO: CurseForge link --><a href="https://modrinth.com/mod/enchant-limiter"><img src="https://img.shields.io/badge/-Modrinth-00AF5C?style=flat-square&logo=modrinth&logoColor=white" alt="Modrinth"></a></td></tr>
<tr><td><b>LevelZ</b></td><td>Skill requirement and skill level reward, skill icons are used automatically</td><td><!-- TODO: CurseForge link --><a href="https://modrinth.com/mod/levelz"><img src="https://img.shields.io/badge/-Modrinth-00AF5C?style=flat-square&logo=modrinth&logoColor=white" alt="Modrinth"></a></td></tr>
<tr><td><b>Villager Names</b></td><td>Quest givers use the villager names from this mod</td><td><!-- TODO: CurseForge link --><a href="https://modrinth.com/mod/villager-names"><img src="https://img.shields.io/badge/-Modrinth-00AF5C?style=flat-square&logo=modrinth&logoColor=white" alt="Modrinth"></a></td></tr>
<tr><td><b>Mod Menu</b> (Fabric)</td><td>Adds a config button for Quest API in the Mod Menu list</td><td><!-- TODO: CurseForge and Modrinth links, Mod Menu slug not checked --></td></tr>
</tbody></table>

</details>

For more details on what each integration adds, see the [Compatibility](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/Compatibility) page.

---

## 🕹️ Features

Quests live in data files, so modpack and datapack makers can add them without writing any Java. Mod authors can go deeper with the Java API.

<!-- IMAGE: .media/images/features_quest_givers.png | Quest givers with the quest marker above them -->

**Quest givers**
Any entity can give quests. Villagers can get theirs from a datapack, and mod authors can hook in their own mobs or blocks. Every player has their own progress, and a giver offers only one quest per tier. See [Quest Givers](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/Quest-Givers).

**Tasks and requirements**
Tasks can be killing mobs, bringing or delivering items, mining, crafting, fishing, visiting biomes or finding structures. Requirements check things like advancements, experience level or items before a quest can be accepted. See [Tasks](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/Tasks) and [Requirements](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/Requirements).

**Rewards**
Rewards can be experience, items, status effects, loot tables, teleports or commands. Reward choice pools let the player pick one of several rewards. Target-item rewards can enchant or repair an item the player already owns. See [Rewards](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/Rewards).

<!-- IMAGE: .media/images/features_journal.png | Quest Journal -->

**Quest Journal**
Press J, or open it from the RPG Hub of More RPG Library, to see every quest you have in progress or have completed. You can favorite a quest, track it on your HUD, check where its giver is, or teleport back to the giver once the tasks are done. See [GUI and Quest Journal](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/GUI-and-Quest-Journal).

**Quest paths and quest lines**
Branch a quest pool into paths that players pick, or offer a visible story menu with several quest lines. See [Quest Paths and Quest Lines](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/Quest-Paths-and-Lines).

**Quest blocks and conditional drops**
Blocks can give quests too, and items can drop only for a matching mob kill or chest loot roll. See [Quest Blocks](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/Quest-Blocks) and [Conditional Drops](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/Conditional-Drops).

**Overworld text and markers**
Quest givers can speak a short line above their marker, and every marker state can use a custom texture. See [Text, Icons and Overworld](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/Text-Icons-and-Overworld).

---

## ⚙️ Configuration

<details>
<summary><b>Show config files</b></summary>

<table>
<thead><tr><th>Setting</th><th>File</th></tr></thead>
<tbody>
<tr><td>Villager trade XP, hit cooldown, interaction range, quest sounds, quest mob limit (<code>max_quest_mobs_per_player</code>, default 24)</td><td><code>config/quest_api/functional-server.json5</code></td></tr>
<tr><td>Quest coordinates and teleport button in the Journal</td><td><code>config/quest_api/functional-server.json5</code></td></tr>
<tr><td>Typewriter text</td><td><code>config/quest_api/visual-client.json5</code></td></tr>
<tr><td>Quest marker, delivery icon and overworld text look</td><td><code>config/quest_api/visual-client.json5</code></td></tr>
</tbody></table>

</details>

Settings can be changed in-game with Cloth Config, and Mod Menu's config button offers client or server settings. You can also edit the files directly. For the full list, see [Commands and Configuration](https://github.com/ProfessorFichte/Quest-Entity-API/wiki/Commands-and-Configuration).

---

## 🙌 Credits

<details>
<summary><b>Show credits</b></summary>

<table>
<thead><tr><th>Who</th><th>Contribution</th></tr></thead>
<tbody>
<tr><td>Daedelus</td><td>Created the Spell Engine API</td></tr>
</tbody></table>

</details>

---

<div align="center" style="text-align:center">
<h3>Check out my other RPG-themed mods!</h3>
<!-- BANNERS:own --><!-- /BANNERS:own -->
</div>

<div align="center" style="text-align:center">
<h3>Discover more of the RPG Series by Daedelus</h3>
<!-- BANNERS:series --><!-- /BANNERS:series -->
</div>

<div align="center" style="text-align:center">
<h3>More RPG content by other Spell Engine devs</h3>
<!-- BANNERS:others --><!-- /BANNERS:others -->
</div>

---

<div align="center" style="text-align:center">
<p>Found a bug or have an idea? Let me know on the <a href="https://discord.com/invite/AShKd5XrTu">Discord</a> or open an issue on <a href="https://github.com/ProfessorFichte/Quest-Entity-API/issues">GitHub Issues</a>.</p>
</div>
