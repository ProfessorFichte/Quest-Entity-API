package com.qeapi.datagen;

import com.google.gson.JsonObject;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;

import java.nio.file.Path;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

public class LangProvider implements DataProvider {

    private final PackOutput output;
    private final String modId;
    private final List<QuestProvider> questProviders;
    private final boolean includeBaseTranslations;

    public LangProvider(PackOutput output, String modId, QuestProvider... questProviders) {
        this(output, modId, true, questProviders);
    }

    // includeBaseTranslations=false for content packs: only this pack's own quest keys, the GUI strings ship in the mod's lang file.
    public LangProvider(PackOutput output, String modId, boolean includeBaseTranslations, QuestProvider... questProviders) {
        this.output = output;
        this.modId = modId;
        this.includeBaseTranslations = includeBaseTranslations;
        this.questProviders = List.of(questProviders);
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        LangEntries.clear();
        if (includeBaseTranslations) {
            addStaticTranslations();
        }

        // Re-run here so it doesn't depend on DataProvider ordering.
        for (QuestProvider questProvider : questProviders) {
            questProvider.collectQuests();
        }

        JsonObject json = new JsonObject();
        new TreeMap<>(LangEntries.getAll()).forEach(json::addProperty);

        Path path = output.getOutputFolder()
                .resolve("assets")
                .resolve(modId)
                .resolve("lang")
                .resolve("en_us.json");

        return DataProvider.saveStable(cache, json, path);
    }

    private void addStaticTranslations() {
        LangEntries.add("gui.quest_api.quest_screen.title", "%s Quest's");
        LangEntries.add("gui.quest_api.quest_screen.default_name", "Quest Giver");
        LangEntries.add("gui.quest_api.claim", "Claim Rewards");
        LangEntries.add("gui.quest_api.tasks", "Tasks:");
        LangEntries.add("gui.quest_api.stage", "Stage %s/%s");
        LangEntries.add("gui.quest_api.choose_tasks", "Choose Tasks: (%d/%d)");
        LangEntries.add("gui.quest_api.rewards", "Rewards:");
        LangEntries.add("gui.quest_api.requirements", "Requirements:");
        LangEntries.add("gui.quest_api.effect_duration", "Duration: %s");
        LangEntries.add("gui.quest_api.effect_level", "Level: %d");
        LangEntries.add("gui.quest_api.entity_rotating", "Showing %1$d of %2$d possible targets");
        LangEntries.add("gui.quest_api.loot_table_reward", "Loot Table Reward");
        LangEntries.add("gui.quest_api.pick_item", "Pick an item:");
        LangEntries.add("gui.quest_api.no_matching_items", "No matching items");
        LangEntries.add("gui.quest_api.back", "Back");
        LangEntries.add("gui.quest_api.journal_screen.title", "Quest Journal");
        LangEntries.add("gui.quest_api.journal_search", "Search...");
        LangEntries.add("gui.quest_api.no_active_quests", "No quests found.");
        LangEntries.add("gui.quest_api.quest_line_finished", "Finished all Tasks!");
        LangEntries.add("gui.quest_api.quest_line_not_accepted", "Accept this quest to choose a line.");
        LangEntries.add("gui.quest_api.quest_screen.not_offered", "Not offered right now");
        LangEntries.add("gui.quest_api.quest_locked", "Unlock previous quests to unlock this quest.");
        LangEntries.add("gui.quest_api.task_locked", "(Locked)");
        LangEntries.add("gui.quest_api.task_or_hint", "(OR)");
        LangEntries.add("gui.quest_api.refresh_timer", "Refreshes in %d minute(s)");
        LangEntries.add("gui.quest_api.confirm_dismiss_message", "Confirm to dismiss Quest, all progress will be lost");
        LangEntries.add("gui.quest_api.confirm_dismiss", "Yes");
        LangEntries.add("gui.quest_api.cancel_dismiss", "No");
        LangEntries.add("gui.quest_api.coordinates_line", "Coordinates: %d, %d, %d");
        LangEntries.add("gui.quest_api.dimension_line", "Dimension: %s");
        LangEntries.add("gui.quest_api.favorite_quest_enable", "Click to highlight this Quest.");
        LangEntries.add("gui.quest_api.favorite_quest_disable", "Click to not highlight this Quest anymore.");
        LangEntries.add("gui.quest_api.track_quest_enable", "Click to track this Quest on your screen.");
        LangEntries.add("gui.quest_api.track_quest_disable", "Click to stop tracking this Quest.");
        LangEntries.add("gui.quest_api.teleport_to_entity", "Teleport to Entity.");
        LangEntries.add("gui.quest_api.filter", "Filter");
        LangEntries.add("gui.quest_api.filter.open", "Open");
        LangEntries.add("gui.quest_api.filter.accepted", "Accepted");
        LangEntries.add("gui.quest_api.filter.completed", "Completed");
        LangEntries.add("gui.quest_api.filter.failed", "Failed");
        LangEntries.add("gui.quest_api.filter.locked", "Locked");
        LangEntries.add("gui.quest_api.filter.favorites", "Favorites");
        LangEntries.add("gui.quest_api.filter.ascending", "Ascending");
        LangEntries.add("gui.quest_api.filter.descending", "Descending");
        LangEntries.add("gui.quest_api.quest_list", "Quest List");
        LangEntries.add("gui.quest_api.accept", "Accept");
        LangEntries.add("gui.quest_api.abandon", "Abandon");
        LangEntries.add("gui.quest_api.dismiss", "Dismiss");
        LangEntries.add("gui.quest_api.trade", "Trade");
        LangEntries.add("gui.quest_api.quests", "Quests");
        LangEntries.add("gui.quest_api.quest_blocked_other_active", "Finish or abandon your active quest first.");
        LangEntries.add("gui.quest_api.quest_already_completed", "You already completed this quest.");

        LangEntries.add("key.categories.quest_api", "Quest API");
        LangEntries.add("key.quest_api.open_active_quests", "Open Active Quests");
        LangEntries.add(com.qeapi.client.QuestHubEntry.NAME_KEY, "Quest Journal");
        LangEntries.add(com.qeapi.client.QuestHubEntry.DESCRIPTION_KEY, "Your active and finished quests");

        LangEntries.add("task.quest_api.entity_kill", "Defeat {kill_amount} {entity_name} ({current_kills}/{kill_amount})");
        LangEntries.add("task.quest_api.entity_kill_dynamic", "Defeat %1$d %2$s (%3$d/%4$d)");
        LangEntries.add("task.quest_api.entity_kill.in_structure", "Must be within: %s");
        LangEntries.add("task.quest_api.entity_kill.in_biome", "Must be in biome: %s");
        LangEntries.add("task.quest_api.entity_kill.in_dimension", "Must be in dimension: %s");
        LangEntries.add("task.quest_api.entity_kill.damage_types", "Must be killed by:");
        LangEntries.add("task.quest_api.find_structure", "Discover {structure_name}");
        LangEntries.add("task.quest_api.bring_item", "Bring {item_amount}x {item_name}");
        LangEntries.add("task.quest_api.blocks_traveled", "Travel {target_distance} blocks ({current_distance}/{target_distance})");
        LangEntries.add("task.quest_api.item_used", "Use {item_name} {use_amount} times ({current_uses}/{use_amount})");
        LangEntries.add("task.quest_api.brew_potion", "Brew {brew_amount}x {potion_name} ({current_brews}/{brew_amount})");
        LangEntries.add("task.quest_api.mine_block", "Mine {mine_amount}x {block_name} ({current_mined}/{mine_amount})");
        LangEntries.add("task.quest_api.spell_cast", "Cast {spell_name} {cast_amount} times ({current_casts}/{cast_amount})");
        LangEntries.add("task.quest_api.spell_cast_dynamic", "Cast a %2$s %1$d Times (%3$d/%4$d)");
        LangEntries.add("task.quest_api.entity_kill.in_spell_id", "Must be killed with the spell(s): %s");
        LangEntries.add("task.quest_api.entity_kill.in_spell_pool", "Must be killed with a spell from: %s");
        LangEntries.add("task.quest_api.entity_kill.in_spell_school", "Must be killed with a spell of the spell school: %s");
        LangEntries.add("task.quest_api.deal_damage_amount.in_spell_id", "Damage must be dealt with the spell(s): %s");
        LangEntries.add("task.quest_api.deal_damage_amount.in_spell_pool", "Damage must be dealt with a spell from: %s");
        LangEntries.add("task.quest_api.deal_damage_amount.in_spell_school", "Damage must be dealt with a spell of the spell school: %s");
        LangEntries.add("task.quest_api.do_healing_amount.in_spell_id", "Must be healed with the spell(s): %s");
        LangEntries.add("task.quest_api.do_healing_amount.in_spell_pool", "Must be healed with a spell from: %s");
        LangEntries.add("task.quest_api.do_healing_amount.in_spell_school", "Must be healed with a spell of the spell school: %s");
        LangEntries.add("task.quest_api.apply_status_effect.in_spell_id", "Must be applied with the spell(s): %s");
        LangEntries.add("task.quest_api.apply_status_effect.in_spell_pool", "Must be applied with a spell from: %s");
        LangEntries.add("task.quest_api.apply_status_effect.in_spell_school", "Must be applied with a spell of the spell school: %s");
        LangEntries.add("task.quest_api.entity_kill.min_power_level", "Must be power level %d or higher");
        LangEntries.add("task.quest_api.entity_kill.min_range", "Must be at least %s blocks away");
        LangEntries.add("task.quest_api.entity_kill.max_range", "Must be within %s blocks");
        LangEntries.add("task.quest_api.entity_kill.required_item", "Must be killed while holding: %s");
        LangEntries.add("task.quest_api.entity_kill.required_effect_on_killed", "Target must have effect: %s");
        LangEntries.add("task.quest_api.entity_kill.required_effect_on_killer", "You must have effect: %s");
        LangEntries.add("task.quest_api.entity_kill.min_attribute_value", "Target's %s must be at least %s");
        LangEntries.add("task.quest_api.entity_kill.max_attribute_value", "Target's %s must be at most %s");
        LangEntries.add("task.quest_api.fishing", "Catch {fish_amount}x {fish_name} ({current_fish}/{fish_amount})");
        LangEntries.add("task.quest_api.plant_crops", "Plant {plant_amount}x {crop_name} ({current_planted}/{plant_amount})");
        LangEntries.add("task.quest_api.trade_with_villager", "Trade {trade_amount}x with: {villager_name} ({current_trades}/{trade_amount})");
        LangEntries.add("task.quest_api.harvest_crops", "Harvest {harvest_amount}x {crop_name} ({current_harvested}/{harvest_amount})");
        LangEntries.add("task.quest_api.anvil_repair", "Repair {item_name} {repair_amount} time(s) at an anvil ({current_repairs}/{repair_amount})");
        LangEntries.add("task.quest_api.smithing", "Smith {smith_amount}x {item_name} ({current_smithed}/{smith_amount})");
        LangEntries.add("task.quest_api.crafting", "Craft {craft_amount}x {item_name} ({current_crafted}/{craft_amount})");
        LangEntries.add("task.quest_api.enchanting", "Enchant {enchant_amount} item(s) with {enchantment_name} ({current_enchants}/{enchant_amount})");
        LangEntries.add("task.quest_api.spell_bind", "Bind {bind_amount}x {spell_pool_name} ({current_binds}/{bind_amount})");
        LangEntries.add("task.quest_api.spell_bind_dynamic", "Bind %2$s %1$d time(s) (%3$d/%4$d)");
        LangEntries.add("task.quest_api.spell_pool_complete", "Finish binding {spell_pool_name} ({current_completions}/{complete_amount})");
        LangEntries.add("task.quest_api.spell_pool_complete_dynamic", "Finish binding %2$s (%3$d/%4$d)");
        LangEntries.add("task.quest_api.conditional_drop", "Find {item_amount}x {item_name} ({current_found}/{item_amount})");
        LangEntries.add("task.quest_api.raid_complete", "Win {raid_amount} raid(s) ({current_raids}/{raid_amount})");
        LangEntries.add("task.quest_api.trial_spawner_complete", "Clear {spawner_amount} trial spawner(s) ({current_spawners}/{spawner_amount})");
        LangEntries.add("task.quest_api.deliver_item", "Bring {item_amount}x {item_name} to the marked NPC");
        LangEntries.add("task.quest_api.deliver_item_multi", "Bring {item_amount}x {item_name} to each of the {target_count} marked NPCs ({delivered_count}/{target_count})");
        LangEntries.add("task.quest_api.apply_status_effect", "Apply {effect_name} {effect_amount} time(s) ({current_effects}/{effect_amount})");
        LangEntries.add("task.quest_api.deal_damage_amount", "Deal {damage_amount} damage to {entity_name} ({current_damage}/{damage_amount})");
        LangEntries.add("task.quest_api.do_healing_amount", "Heal {heal_amount} health ({current_healing}/{heal_amount})");
        LangEntries.add("task.quest_api.visit_biome", "Visit {biome_amount}x {biome_name} ({current_biomes}/{biome_amount})");
        LangEntries.add("tag.worldgen.biome.minecraft.is_nether", "Nether Biome");
        LangEntries.add("tag.worldgen.biome.minecraft.is_end", "End Biome");
        LangEntries.add("tag.worldgen.biome.minecraft.is_overworld", "Overworld Biome");
        LangEntries.add("task.quest_api.quest_line_choice", "Choose a Quest Line");

        LangEntries.add("condition.quest_api.no_death", "Do not die");
        LangEntries.add("condition.quest_api.no_death.failure", "you died");
        LangEntries.add("condition.quest_api.time_limit", "Finish all tasks within %s");
        LangEntries.add("condition.quest_api.time_limit.with_return", "Finish all tasks and return within %s");
        LangEntries.add("condition.quest_api.time_limit.failure", "time ran out");
        LangEntries.add("condition.quest_api.only", "%s (only %s)");
        LangEntries.add("condition.quest_api.inside", "%s inside %s");
        LangEntries.add("condition.quest_api.from_mobs", "%s (from mobs)");
        LangEntries.add("condition.quest_api.and_more", "%s and %s more");
        LangEntries.add("condition.quest_api.max_damage", "Take no damage");
        LangEntries.add("condition.quest_api.max_damage.amount", "Take no more than %s damage");
        LangEntries.add("condition.quest_api.max_damage.percent", "Take no more damage than %s%% of your maximum health");
        LangEntries.add("condition.quest_api.max_damage.failure", "you took too much damage");
        LangEntries.add("condition.quest_api.max_healing", "Do not heal");
        LangEntries.add("condition.quest_api.max_healing.amount", "Heal no more than %s health");
        LangEntries.add("condition.quest_api.max_healing.percent", "Heal no more than %s%% of your maximum health");
        LangEntries.add("condition.quest_api.max_healing.natural", "%s, natural regeneration counts too");
        LangEntries.add("condition.quest_api.max_healing.failure", "you healed too much");
        LangEntries.add("condition.quest_api.min_health", "Do not fall below %s%% health");
        LangEntries.add("condition.quest_api.min_health.failure", "your health fell too low");
        LangEntries.add("condition.quest_api.no_item_use", "Do not use any items");
        LangEntries.add("condition.quest_api.no_item_use.list", "Do not use: %s");
        LangEntries.add("condition.quest_api.no_item_use.failure", "you used a forbidden item");
        LangEntries.add("condition.quest_api.no_block_place", "Do not place blocks");
        LangEntries.add("condition.quest_api.no_block_place.list", "Do not place: %s");
        LangEntries.add("condition.quest_api.no_block_place.failure", "you placed a forbidden block");
        LangEntries.add("condition.quest_api.no_block_break", "Do not break blocks");
        LangEntries.add("condition.quest_api.no_block_break.list", "Do not break: %s");
        LangEntries.add("condition.quest_api.no_block_break.failure", "you broke a forbidden block");
        LangEntries.add("condition.quest_api.no_spell_cast", "Do not cast spells");
        LangEntries.add("condition.quest_api.no_spell_cast.list", "Do not cast: %s");
        LangEntries.add("condition.quest_api.no_spell_cast.failure", "you cast a forbidden spell");
        LangEntries.add("condition.quest_api.spell_kind", "%s spells");
        LangEntries.add("condition.quest_api.spell_impact.damage", "damage spells");
        LangEntries.add("condition.quest_api.spell_impact.heal", "healing spells");
        LangEntries.add("condition.quest_api.spell_impact.status_effect", "effect spells");
        LangEntries.add("condition.quest_api.spell_impact.teleport", "teleport spells");
        LangEntries.add("condition.quest_api.spell_impact.summon", "summoning spells");
        LangEntries.add("condition.quest_api.no_status_effect", "Do not get any status effects");
        LangEntries.add("condition.quest_api.no_status_effect.list", "Do not get: %s");
        LangEntries.add("condition.quest_api.no_status_effect.failure", "you got a forbidden effect");
        LangEntries.add("condition.quest_api.effect_category.harmful", "harmful effects");
        LangEntries.add("condition.quest_api.effect_category.beneficial", "beneficial effects");
        LangEntries.add("condition.quest_api.effect_category.neutral", "neutral effects");
        LangEntries.add("condition.quest_api.no_damage_dealt", "Do not hurt anyone");
        LangEntries.add("condition.quest_api.no_damage_dealt.list", "Do not hurt: %s");
        LangEntries.add("condition.quest_api.no_damage_dealt.failure", "you hurt someone you should not");
        LangEntries.add("condition.quest_api.no_entity_kill", "Do not kill anyone");
        LangEntries.add("condition.quest_api.no_entity_kill.list", "Do not kill: %s");
        LangEntries.add("condition.quest_api.no_entity_kill.failure", "you killed someone you should not");
        LangEntries.add("tag.damage_type.minecraft.is_fire", "fire");
        LangEntries.add("tag.damage_type.minecraft.is_projectile", "projectiles");
        LangEntries.add("tag.damage_type.minecraft.is_explosion", "explosions");
        LangEntries.add("tag.damage_type.minecraft.is_fall", "falling");
        LangEntries.add("tag.damage_type.minecraft.is_drowning", "drowning");
        LangEntries.add("tag.damage_type.minecraft.is_lightning", "lightning");
        LangEntries.add("tag.damage_type.minecraft.is_freezing", "freezing");
        LangEntries.add("tag.damage_type.minecraft.is_player_attack", "player attacks");
        LangEntries.add("condition.quest_api.no_container_open", "Do not open containers");
        LangEntries.add("condition.quest_api.no_container_open.list", "Do not open: %s");
        LangEntries.add("condition.quest_api.no_container_open.failure", "you opened a forbidden container");
        LangEntries.add("condition.quest_api.stay_in_area", "Do not leave: %s");
        LangEntries.add("condition.quest_api.stay_in_area.radius", "Stay within %s blocks of the quest giver");
        LangEntries.add("condition.quest_api.stay_in_area.both", "Do not leave: %s, and stay within %s blocks of the quest giver");
        LangEntries.add("condition.quest_api.stay_in_area.failure", "you left the area");
        LangEntries.add("condition.quest_api.kill_only_with", "Only kill with: %s");
        LangEntries.add("condition.quest_api.kill_only_with.list", "Kill %s only with: %s");
        LangEntries.add("condition.quest_api.kill_only_with.failure", "you killed with the wrong weapon");
        LangEntries.add("condition.quest_api.max_armor", "Do not wear armor");
        LangEntries.add("condition.quest_api.max_armor.list", "Do not wear: %s");
        LangEntries.add("condition.quest_api.max_armor.pieces", "Wear no more than %s pieces of armor");
        LangEntries.add("condition.quest_api.max_armor.pieces.list", "Wear no more than %s of: %s");
        LangEntries.add("condition.quest_api.max_armor.failure", "you wore too much armor");
        LangEntries.add("condition.quest_api.no_sleep", "Do not sleep");
        LangEntries.add("condition.quest_api.no_sleep.failure", "you went to sleep");
        LangEntries.add("condition.quest_api.no_trading", "Do not trade");
        LangEntries.add("condition.quest_api.no_trading.failure", "you traded");
        LangEntries.add("condition.quest_api.protect_entity.nearby", "Let nobody near you die");
        LangEntries.add("condition.quest_api.protect_entity.nearby.list", "Protect everyone near you: %s");
        LangEntries.add("condition.quest_api.protect_entity.own_pets", "Keep your pets alive");
        LangEntries.add("condition.quest_api.protect_entity.own_pets.list", "Keep your pets alive: %s");
        LangEntries.add("condition.quest_api.protect_entity.delivery_target", "Keep the recipient alive");
        LangEntries.add("condition.quest_api.protect_entity.delivery_target.list", "Keep the recipient alive: %s");
        LangEntries.add("condition.quest_api.protect_entity.failure", "someone you had to protect died");
        LangEntries.add("condition.quest_api.time_of_day.day", "Tasks only count during the day");
        LangEntries.add("condition.quest_api.time_of_day.night", "Tasks only count at night");
        LangEntries.add("condition.quest_api.time_of_day.failure", "it was the wrong time");
        LangEntries.add("condition.quest_api.solo", "Fight alone, kills with help from other players do not count");
        LangEntries.add("condition.quest_api.solo.failure", "you had help");
        LangEntries.add("condition.quest_api.stay_undetected", "Do not let any mob notice you");
        LangEntries.add("condition.quest_api.stay_undetected.list", "Do not get noticed by: %s");
        LangEntries.add("condition.quest_api.stay_undetected.failure", "you were noticed");
        LangEntries.add("condition.quest_api.no_movement", "Do not use: %s");
        LangEntries.add("condition.quest_api.no_movement.failure", "you moved in a forbidden way");
        LangEntries.add("condition.quest_api.movement.sprint", "sprinting");
        LangEntries.add("condition.quest_api.movement.jump", "jumping");
        LangEntries.add("condition.quest_api.movement.swim", "swimming");
        LangEntries.add("condition.quest_api.movement.glide", "gliding");
        LangEntries.add("condition.quest_api.movement.ride", "riding");
        LangEntries.add("condition.quest_api.movement.ender_pearl", "ender pearls");
        LangEntries.add("condition.quest_api.kill_streak", "Never wait longer than %s seconds between two kills");
        LangEntries.add("condition.quest_api.kill_streak.list", "Kill the next %s within %s seconds each time");
        LangEntries.add("condition.quest_api.kill_streak.failure", "your kill streak ended");
        LangEntries.add("condition.quest_api.keep_item", "Do not lose %sx %s");
        LangEntries.add("condition.quest_api.keep_item.failure", "you lost an item you had to keep");
        LangEntries.add("condition.quest_api.min_food", "Do not fall below %s food points");
        LangEntries.add("condition.quest_api.min_food.failure", "you got too hungry");
        LangEntries.add("gui.quest_api.conditions", "Conditions:");
        LangEntries.add("gui.quest_api.condition_paused", "%s (paused)");
        LangEntries.add("message.quest_api.condition_warning", "%s: %s");
        LangEntries.add("gui.quest_api.condition_count", "%s (%s)");
        LangEntries.add("gui.quest_api.condition_starts_later", "%s (starts with your first progress)");
        LangEntries.add("gui.quest_api.no_retry", "You only get one try");
        LangEntries.add("gui.quest_api.quest_failed", "You failed this quest.");
        LangEntries.add("gui.quest_api.time_left", "Time left: %s");
        LangEntries.add("message.quest_api.quest_failed", "Quest failed: %s (%s)");
        LangEntries.add("requirement.quest_api.has_advancement", "Requires advancement: %s");
        LangEntries.add("requirement.quest_api.has_advancement.failure", "You need to unlock the advancement: %s");
        LangEntries.add("requirement.quest_api.completed_pools", "Complete the %s quests");
        LangEntries.add("requirement.quest_api.completed_pools.failure", "You need to complete the %s quests first");
        LangEntries.add("requirement.quest_api.has_level", "Requires level %d");
        LangEntries.add("requirement.quest_api.has_level.failure", "You need to be at least level %d");
        LangEntries.add("requirement.quest_api.has_item", "Requires %dx %s");
        LangEntries.add("requirement.quest_api.has_item.failure", "You need %dx %s");
        LangEntries.add("requirement.quest_api.has_levelz_skill", "Requires level %d in %s");
        LangEntries.add("requirement.quest_api.has_levelz_skill.failure", "You need level %d in %s");

        LangEntries.add("reward.quest_api.experience", "%d Experience Points");
        LangEntries.add("reward.quest_api.item", "%dx %s");
        LangEntries.add("reward.quest_api.status_effect", "%s for %s");
        LangEntries.add("reward.quest_api.loot_table", "Random loot from: %s");
        LangEntries.add("reward.quest_api.loot_table_formatted", "Random rewards from: %s");
        LangEntries.add("reward.quest_api.command", "%s");
        LangEntries.add("reward.quest_api.advancement", "Grants advancement: %s");
        LangEntries.add("reward.quest_api.skill_experience", "%d Experience");
        LangEntries.add("reward.quest_api.skill_level", "%d Level(s)");
        LangEntries.add("reward.quest_api.levelz_skill_level", "%d Level(s) in %s");
        LangEntries.add("reward.quest_api.spell_scroll", "%dx Spell Scroll (%s)");
        LangEntries.add("reward.quest_api.spell_scroll_from_book", "%dx Random Spell Scroll from your Spell Book");
        LangEntries.add("reward.quest_api.spell_scroll_random", "%dx Random Spell Scroll");
        LangEntries.add("reward.quest_api.enchant_randomly", "Randomly enchant an item (up to level %d)");
        LangEntries.add("reward.quest_api.enchant_specific", "Enchant an item with %2$s %1$d");
        LangEntries.add("reward.quest_api.upgrade_enchantment", "Upgrade %s on an item by %d level(s)");
        LangEntries.add("reward.quest_api.upgrade_enchantment.cap", "Upgrade %s on an item by %d level(s), up to level %d");
        LangEntries.add("reward.quest_api.enhance_equipment", "Improve your equipped gear: %s");
        LangEntries.add("reward.quest_api.repair_item", "Fully repair an item's durability");
        LangEntries.add("reward.quest_api.spell_bind", "Bind spell %s to an item");
        LangEntries.add("reward.quest_api.spell_bind_random", "Bind a random spell from %s to an item");
        LangEntries.add("reward.quest_api.spell_bind.cap", " (up to %s spells)");
        LangEntries.add("reward.quest_api.increase_power_level", "Increase an item's power level by %d");
        LangEntries.add("reward.quest_api.increase_enchant_slots", "Grant an item %d extra enchantment slot(s)");
        LangEntries.add("reward.quest_api.set_quest_group", "Choose the %s path");
        LangEntries.add("reward.quest_api.teleport_to_structure", "Teleport to %s");
        LangEntries.add("reward.quest_api.teleport_to_coordinates", "Teleport to %d, %d, %d");
        LangEntries.add("reward.quest_api.teleport_to_biome", "Teleport to the nearest %s");
        LangEntries.add("reward.quest_api.map_to_structure", "Map to %s");
        LangEntries.add("reward.quest_api.map_to_random_structure", "Map to one of: %s");
        LangEntries.add("reward.quest_api.map_to_structure_tag", "Map to a random %s");
        LangEntries.add("item.quest_api.structure_map", "Map: %s");
        LangEntries.add("task.quest_api.skipped", "Skipped task");

        LangEntries.add("gui.quest_api.config.title", "Quest API settings");
        LangEntries.add("gui.quest_api.config.client", "Client settings");
        LangEntries.add("gui.quest_api.config.server", "Server settings");
        LangEntries.add("gui.quest_api.config.server_note",
                "Server settings only apply to singleplayer and self-hosted worlds. On other servers, the server's own file counts.");

        LangEntries.add("text.autoconfig.quest_api/functional-server.title", "Quest API (Functional)");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.villager_trade_xp_enabled", "Villager trade XP on quest claim");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.villager_trade_xp_enabled.@Tooltip",
                "Villagers gain trading-level experience when a player claims quest rewards from them.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.villager_trade_xp_per_tier", "Trade XP per quest tier");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.villager_trade_xp_per_tier.@Tooltip",
                "Trading XP granted per quest tier on claim (tier * this value).");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.hit_cooldown_enabled", "Hitting a quest giver cancels quests");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.hit_cooldown_enabled.@Tooltip",
                "Attacking a quest giver cancels your active quest with them and puts them on an interaction cooldown.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.hit_cooldown_minutes", "Hit cooldown (minutes)");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.hit_cooldown_minutes.@Tooltip",
                "How many minutes a quest giver refuses interaction after being hit.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.hit_witnesses_enabled", "Witnesses react to hits");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.hit_witnesses_enabled.@Tooltip",
                "Other quest givers who see you hit one refuse interaction for the same time. Quests you already accepted from them are kept.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.hit_witness_radius", "Witness radius (blocks)");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.hit_witness_radius.@Tooltip",
                "How close a quest giver has to be to the one that was hit to count as a witness. It also needs a clear line of sight to you.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.show_quest_coordinates", "Show quest giver coordinates");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.show_quest_coordinates.@Tooltip",
                "Show the quest giver's coordinates in the Active Quests screen. Always shown in creative mode regardless of this setting.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.finish_quest_fireworks_enabled", "Fireworks on quest claim");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.finish_quest_fireworks_enabled.@Tooltip",
                "Spawn a colorful firework burst on the player when they claim quest rewards.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.show_all_quests", "Show all quest tiers");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.show_all_quests.@Tooltip",
                "Show all quest tiers in the list at once, with locked ones marked. Off = reveal each tier as you complete the previous one.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.entity_sync_radius", "Quest entity sync radius");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.entity_sync_radius.@Tooltip",
                "How close a player has to be to a quest-giving entity or block, in blocks, before its marker/overworld text/quest state syncs to that player.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.interaction_range", "Quest interaction range");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.interaction_range.@Tooltip",
                "How close a player has to be to a quest giver, in blocks, to open its menu or accept, claim and dismiss quests. Quest blocks are measured from their center.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.journal_max_completed_entries", "Completed quests in the journal");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.journal_max_completed_entries.@Tooltip",
                "How many completed quests the Quest Journal lists, newest first. Favorites are always listed.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.journal_max_favorites", "Favorite quests in the journal");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.journal_max_favorites.@Tooltip",
                "How many quests a player can favorite in the Quest Journal. 0 = unlimited.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.teleport_to_quest_entity_enabled", "Teleport to quest giver");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.teleport_to_quest_entity_enabled.@Tooltip",
                "Let players teleport to a quest giver from the Quest Journal once that quest's tasks and requirements are met. In creative mode the button always shows.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.accept_quest_sound", "Quest accept sound");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.accept_quest_sound.@Tooltip",
                "Default sound played when accepting a quest. Entity assignments and quests can override it.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.finish_quest_sound", "Quest claim sound");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.finish_quest_sound.@Tooltip",
                "Default sound played when claiming quest rewards. Entity assignments and quests can override it.");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.max_quest_mobs_per_player", "Max quest mobs per player");
        LangEntries.add("text.autoconfig.quest_api/functional-server.option.max_quest_mobs_per_player.@Tooltip",
                "Most quest mobs that can be alive for one player at once, across all quests and mob categories, on top of the vanilla limit per category. 0 = only the vanilla limit applies.");

        LangEntries.add("text.autoconfig.quest_api/visual-client.title", "Quest API (Visual)");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.text_typewriter_enabled", "Typewriter quest text");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.text_typewriter_enabled.@Tooltip",
                "Reveal quest text (the quest description pane, and overworld speech text) one character at a time the first time it's shown in a client session.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.text_typewriter_speed_ms", "Typewriter speed (ms/character)");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.text_typewriter_speed_ms.@Tooltip",
                "Milliseconds per revealed character for the typewriter effect.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.show_quest_tracker", "Quest tracker panel");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.show_quest_tracker.@Tooltip",
                "Show the tracked quest as a panel on the HUD. Position and size are set in the More RPG Library HUD config.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.kill_marker_enabled", "Kill target marker");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.kill_marker_enabled.@Tooltip",
                "Show a marker above mobs you still have to kill for an active quest.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_enabled", "Overworld quest text");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_enabled.@Tooltip",
                "Render a line of speech-like text in the world below a quest giver's marker, announcing that it has a quest available or ready to claim.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_marker_gap", "Overworld text gap below marker");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_marker_gap.@Tooltip",
                "Gap between the bottom of the quest state marker and the top of the overworld text, in blocks.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_fade_ms", "Overworld text fade-out (ms)");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_fade_ms.@Tooltip",
                "How long the overworld text takes to fade out once its visible time is up. 0 disables the fade.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_shadow_enabled", "Overworld text shadow");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_shadow_enabled.@Tooltip",
                "Draw a shadow behind the overworld text, so it stays readable over any background.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_shadow_offset", "Overworld text shadow offset");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_shadow_offset.@Tooltip",
                "Offset of the overworld text's shadow (down and to the right). Keep this small, values above ~1 detach the shadow from the text.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_shadow_opacity", "Overworld text shadow opacity");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.overworld_text_shadow_opacity.@Tooltip",
                "Opacity of the overworld text's shadow, from 0 (invisible) to 1 (solid black).");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.quest_marker_height_offset", "Quest marker height");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.quest_marker_height_offset.@Tooltip",
                "How far above the entity's hitbox the quest marker floats, in blocks.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.quest_marker_scale", "Quest marker scale");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.quest_marker_scale.@Tooltip",
                "Render scale of the quest marker above quest givers.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.delivery_item_height_offset", "Delivery icon height");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.delivery_item_height_offset.@Tooltip",
                "How far above the entity's hitbox the floating delivery item icon sits, in blocks.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.delivery_item_scale", "Delivery icon scale");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.delivery_item_scale.@Tooltip",
                "Render scale of the floating delivery item icon.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.name_tag_icon_gap", "Name tag gap");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.name_tag_icon_gap.@Tooltip",
                "Space between a visible name tag and the marker or delivery icon above it, in blocks.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.quest_marker_shadow_enabled", "Quest marker shadow");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.quest_marker_shadow_enabled.@Tooltip",
                "Draw a dark drop shadow behind the quest marker.");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.quest_marker_shadow_opacity", "Quest marker shadow opacity");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.quest_marker_shadow_opacity.@Tooltip",
                "Opacity of the quest marker's shadow, from 0 (invisible) to 1 (solid black).");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.quest_marker_shadow_offset", "Quest marker shadow offset");
        LangEntries.add("text.autoconfig.quest_api/visual-client.option.quest_marker_shadow_offset.@Tooltip",
                "How far the shadow is offset down and to the right of the marker.");

        LangEntries.add("hud.quest_api.source", "Quest messages");
        LangEntries.add("hud.quest_api.tracker_source", "Quest tracker");
        LangEntries.add("hud.quest_api.tracker_time_left", "Time left");
        LangEntries.add("hud.quest_api.tracker_damage", "Damage taken");
        LangEntries.add("hud.quest_api.tracker_healing", "Healed");
        LangEntries.add("hud.quest_api.tracker_return", "Return to %s");
        LangEntries.add("hud.quest_api.tracker_giver_fallback", "the quest giver");
        LangEntries.add("hud.quest_api.all_tasks_completed", "Completed all tasks for %s, visit the %s to claim your rewards!");
        LangEntries.add("hud.quest_api.quest_entity_enraged", "%s does not interact with you for the next %s minutes.");

        LangEntries.add("hud.quest_api.witnesses_enraged", "Other quest givers saw that (%s) and won't deal with you for the next %s minutes.");

        LangEntries.add("message.quest_api.enhance_equipment_nothing", "Nothing you are wearing or holding could be improved.");
        LangEntries.add("message.quest_api.too_far_away", "You're too far away.");
        LangEntries.add("message.quest_api.quest_cancelled", "Your quest has been cancelled because the quest giver is no longer available.");
        LangEntries.add("message.quest_api.quest_entity_died", "The quest giver has died - your quest has been cancelled.");
        LangEntries.add("message.quest_api.requirements_not_met", "You don't meet the requirements for this quest.");
        LangEntries.add("message.quest_api.not_offered", "This quest isn't offered right now.");
        LangEntries.add("message.quest_api.already_has_quest", "You already have an active quest with this entity.");
        LangEntries.add("message.quest_api.already_failed", "You failed this quest and can't take it again.");
        LangEntries.add("message.quest_api.already_completed", "You have already completed this quest.");
        LangEntries.add("message.quest_api.no_active_quest", "You don't have an active quest to claim.");
        LangEntries.add("message.quest_api.quest_not_complete", "You haven't completed all the tasks yet.");
        LangEntries.add("message.quest_api.no_quests_available", "This entity has no quests available.");
        LangEntries.add("message.quest_api.cooldown_active", "This quest giver is on cooldown for %d more minute(s).");
        LangEntries.add("message.quest_api.invalid_reward_target", "Pick a valid item for the reward before claiming.");
        LangEntries.add("gui.quest_api.no_valid_target_item", "You have no item this reward can be applied to.");
        LangEntries.add("message.quest_api.no_delivery_target", "No delivery target could be found, so the quest was not accepted.");
        LangEntries.add("message.quest_api.item_delivered", "Delivered %s!");
        LangEntries.add("message.quest_api.delivery_target_lost", "Your delivery target is gone - the quest has been cancelled.");
        LangEntries.add("message.quest_api.favorite_limit_reached", "You can't favorite more quests. Remove a favorite first.");
        LangEntries.add("message.quest_api.structure_placement_failed", "No place for the quest's structure could be found - the quest has been cancelled.");

        LangEntries.add("rendered_text.quest_api.quest_available_default_message", "Hello Adventurer, I might've something for you");
        LangEntries.add("rendered_text.quest_api.quest_finished_default_message", "I've seen you made progress Adventurer, have your reward!");
    }

    @Override
    public String getName() {
        return "Quest API Lang: " + modId;
    }
}
