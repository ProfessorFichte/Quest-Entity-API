# Quest API Documentation

[DISCLAIMER] -> This documentation is under construction, there might be API breaking changes in future updates and information might not be up-to date.
The [README](../README.md) has general information and basic explanation how this API works.
Here is in depth explanation of all the different functionalities:
1. [Quests, Tags & Assignments](01-quests-and-tags.md) - the quest JSON itself, task completion
   modes (`"all"`/`"order"`/`"decision"`, `choice_group`), tags, and entity assignments
2. [Quest Blocks](02-quest-blocks.md) - giving quests from a block instead of an entity
3. [Task Types](03-tasks.md) - every task type's fields, plus delivering items and quest items
4. [Requirement Types](04-requirements.md) - gates checked on accept
5. [Reward Types](05-rewards.md) - everything granted on completion: plain rewards, teleport
   rewards, target-item rewards, item reward functions, and reward choice pools
6. [Quest Paths & Quest Lines](06-quest-paths-and-lines.md) - branching a pool invisibly vs. a
   visible story menu
7. [Conditional Drops](07-conditional-drops.md) - item drops gated on a mob kill and/or chest loot
8. [Text, Icons & Overworld Presentation](08-text-icons-and-overworld.md) - description text
   mutators, icon overrides, overworld speech text, marker texture overrides
9. [GUI, Quest Journal & HUD Messages](09-gui-and-journal.md) - the player-facing screens
10. [Commands & Configuration](10-commands-and-configuration.md)
11. [Compatibility](11-compatibility.md) - what each optional integration adds
12. [Mod-Author API & Datagen](12-api-and-datagen.md) - hooking in your own entities/blocks, and
    generating quest content in Java instead of hand-written JSON
