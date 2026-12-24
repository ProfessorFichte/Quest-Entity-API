package com.qeapi.quest.task;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.qeapi.QuestAPI;
import com.qeapi.quest.QuestProgress;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public interface QuestTask {

    Map<ResourceLocation, TaskType<?>> TASK_TYPES = new java.util.concurrent.ConcurrentHashMap<>();

    Codec<QuestTask> CODEC = Codec.lazyInitialized(() ->
            ResourceLocation.CODEC.dispatch(
                    "task",
                    QuestTask::getTypeId,
                    id -> {
                        TaskType<?> type = TASK_TYPES.get(id);
                        if (type == null) {
                            throw new IllegalArgumentException("Unknown task type: " + id);
                        }
                        return type.mapCodec();
                    }
            )
    );

    ResourceLocation getTypeId();

    Component getDisplayText(QuestProgress progress, int taskIndex);

    String getDefaultTranslationKey();

    // every built-in task is complete once progress reaches its target amount
    default boolean isComplete(QuestProgress progress, int taskIndex) {
        return progress.getTaskProgress(taskIndex) >= getTargetAmount();
    }

    int getTargetAmount();

    // Quest.getDescription merges these as both {key} (from the first task) and {key_<index>} per task
    default Map<String, String> getDescriptionValues() {
        return Map.of();
    }

    default Optional<ResourceLocation> getDisplayTexture() {
        return Optional.empty();
    }

    // takes priority over this task's own icon logic regardless of what that would show - see QuestScreen.renderTextureOverride
    Optional<ResourceLocation> textureOverrideId();

    // absent falls back to the task's own index in the quest's tasks list - see Quest.isTaskUnlocked
    Optional<Integer> taskOrder();

    // tasks sharing a choice_group form one "OR" (or "any N of") group - see Quest.effectiveTaskChoiceGroups
    Optional<String> choiceGroup();

    /** Runs right after the quest was accepted, e.g. to count a goal the player already reached. */
    default void onAccepted(net.minecraft.server.level.ServerPlayer player, QuestProgress progress, int taskIndex) {
    }

    static <T extends QuestTask> void registerType(ResourceLocation id, MapCodec<T> codec) {
        if (TASK_TYPES.containsKey(id)) {
            QuestAPI.LOGGER.warn("Quest type {} registered twice, the later one wins", id);
        }
        TASK_TYPES.put(id, new TaskType<>(id, codec));
    }

    static void registerBuiltInTypes() {
        registerType(QuestAPI.id("entity_kill"), EntityKillTask.CODEC);
        registerType(QuestAPI.id("find_structure"), FindStructureTask.CODEC);
        registerType(QuestAPI.id("bring_item"), BringItemTask.CODEC);
        registerType(QuestAPI.id("blocks_traveled"), BlocksTraveledTask.CODEC);
        registerType(QuestAPI.id("item_used"), ItemUsedTask.CODEC);
        registerType(QuestAPI.id("brew_potion"), BrewPotionTask.CODEC);
        registerType(ResourceLocation.fromNamespaceAndPath("spell_engine", "spell_cast"), SpellCastTask.CODEC);
        registerType(QuestAPI.id("mine_block"), MineBlockTask.CODEC);
        registerType(QuestAPI.id("fishing"), FishingTask.CODEC);
        registerType(QuestAPI.id("harvest_crops"), HarvestCropsTask.CODEC);
        registerType(PlantCropsTask.TYPE_ID, PlantCropsTask.CODEC);
        registerType(TradeWithVillagerTask.TYPE_ID, TradeWithVillagerTask.CODEC);
        registerType(QuestAPI.id("anvil_repair"), AnvilTask.CODEC);
        registerType(QuestAPI.id("smithing"), SmithingTask.CODEC);
        registerType(QuestAPI.id("crafting"), CraftingTask.CODEC);
        registerType(QuestAPI.id("enchanting"), EnchantingTask.CODEC);
        registerType(ResourceLocation.fromNamespaceAndPath("spell_engine", "spell_bind"), SpellBindTask.CODEC);
        registerType(ResourceLocation.fromNamespaceAndPath("spell_engine", "spell_pool_complete"), SpellPoolCompleteTask.CODEC);
        registerType(QuestAPI.id("conditional_drop"), ConditionalDropTask.CODEC);
        registerType(QuestAPI.id("raid_complete"), RaidCompleteTask.CODEC);
        registerType(QuestAPI.id("trial_spawner_complete"), TrialSpawnerCompleteTask.CODEC);
        registerType(QuestAPI.id("deliver_item"), DeliverItemTask.CODEC);
        registerType(QuestAPI.id("apply_status_effect"), ApplyStatusEffectTask.CODEC);
        registerType(QuestAPI.id("deal_damage_amount"), DealDamageAmountTask.CODEC);
        registerType(QuestAPI.id("do_healing_amount"), DoHealingAmountTask.CODEC);
        registerType(QuestAPI.id("visit_biome"), VisitBiomeTask.CODEC);
        registerType(SkippedTask.TYPE_ID, SkippedTask.CODEC);
        registerType(QuestAPI.id("quest_line_choice"), QuestLineChoiceTask.CODEC);
    }

    record TaskType<T extends QuestTask>(ResourceLocation id, MapCodec<T> codec) {
        @SuppressWarnings("unchecked")
        public MapCodec<QuestTask> mapCodec() {
            return (MapCodec<QuestTask>) (MapCodec<?>) codec;
        }
    }
}
