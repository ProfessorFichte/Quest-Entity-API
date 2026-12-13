package com.qeapi.config;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;
import me.shedaniel.autoconfig.serializer.JanksonConfigSerializer;
import me.shedaniel.cloth.clothconfig.shadowed.blue.endless.jankson.Comment;

@Config(name = "quest_api/functional-server")
public class QuestAPIFunctionalConfig implements ConfigData {

    @Comment("Villagers gain trading-level experience when a player claims quest rewards from them.")
    @ConfigEntry.Gui.Tooltip
    public boolean villager_trade_xp_enabled = true;

    @Comment("Trading XP granted per quest tier on claim (tier * this value).")
    @ConfigEntry.Gui.Tooltip
    public int villager_trade_xp_per_tier = 5;

    @Comment("Attacking a quest giver cancels your active quest with them and puts them on an interaction cooldown.")
    @ConfigEntry.Gui.Tooltip
    public boolean hit_cooldown_enabled = true;

    @Comment("How many minutes a quest giver refuses interaction after being hit.")
    @ConfigEntry.Gui.Tooltip
    public int hit_cooldown_minutes = 5;

    @Comment("Other quest givers who see the player hit one refuse interaction for the same time. Quests already accepted from them are kept. Needs hit_cooldown_enabled.")
    @ConfigEntry.Gui.Tooltip
    public boolean hit_witnesses_enabled = true;

    @Comment("How close a quest giver has to be to the one that was hit, in blocks, to count as a witness. It also needs a clear line of sight to the player.")
    @ConfigEntry.Gui.Tooltip
    public double hit_witness_radius = 16.0;

    @Comment("Show the quest giver's coordinates in the Quest Journal. Always shown in creative mode regardless of this setting.")
    @ConfigEntry.Gui.Tooltip
    public boolean show_quest_coordinates = false;

    @Comment("Let players teleport to a quest giver from the Quest Journal, once that quest's tasks and requirements are all met (so it can't be used to skip travel-based tasks early). In a dev environment or creative mode, the button always shows and skips the completion check, for testing.")
    @ConfigEntry.Gui.Tooltip
    public boolean teleport_to_quest_entity_enabled = false;

    @Comment("Spawn a colorful firework burst on the player when they claim quest rewards.")
    @ConfigEntry.Gui.Tooltip
    public boolean finish_quest_fireworks_enabled = true;

    @Comment("Default sound played when accepting a quest. Overridden by an entity assignment's accept_quest_sound_override, which is in turn overridden by a quest's own accept_quest_sound_override.")
    @ConfigEntry.Gui.Tooltip
    public String accept_quest_sound = "minecraft:block.note_block.chime";

    @Comment("Default sound played when claiming quest rewards. Overridden by an entity assignment's finish_quest_sound_override, which is in turn overridden by a quest's own finish_quest_sound_override.")
    @ConfigEntry.Gui.Tooltip
    public String finish_quest_sound = "minecraft:entity.player.levelup";

    @Comment("Show all quest tiers in the list at once, with not-yet-unlocked ones marked as locked. Turn off to reveal each tier only after completing the previous one.")
    @ConfigEntry.Gui.Tooltip
    public boolean show_all_quests = true;

    @Comment("How close a player has to be to a quest-giving entity or block, in blocks, before the server syncs its marker/overworld text/quest state to that player.")
    @ConfigEntry.Gui.Tooltip
    public double entity_sync_radius = 32.0;

    @Comment("How close a player has to be to a quest giver (entity, or the center of a quest block), in blocks, to open its menu, accept, claim or dismiss quests. Independent of entity_sync_radius.")
    @ConfigEntry.Gui.Tooltip
    public double interaction_range = 8.0;

    @Comment("How many completed quests the Quest Journal lists, newest first. Favorites are always listed. Keeps the journal packet small on long-running servers.")
    @ConfigEntry.Gui.Tooltip
    public int journal_max_completed_entries = 250;

    @Comment("How many quests a player can favorite in the Quest Journal. 0 = unlimited. Favorites of quests that are gone from the journal do not count.")
    @ConfigEntry.Gui.Tooltip
    public int journal_max_favorites = 0;

    @Comment("Most quest mobs (from spawn_while_active) that can be alive for one player at the same time, across all quests and mob categories. On top of the vanilla limit per category. 0 = only the vanilla limit applies.")
    @ConfigEntry.Gui.Tooltip
    public int max_quest_mobs_per_player = 24;

    public static void register() {
        AutoConfig.register(QuestAPIFunctionalConfig.class, JanksonConfigSerializer::new);
    }

    public static QuestAPIFunctionalConfig get() {
        return AutoConfig.getConfigHolder(QuestAPIFunctionalConfig.class).getConfig();
    }
}
