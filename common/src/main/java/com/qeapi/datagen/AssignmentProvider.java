package com.qeapi.datagen;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.qeapi.QuestAPI;
import com.qeapi.data.BlockQuestAssignment;
import com.qeapi.data.EntityQuestAssignment;
import com.qeapi.data.EntityQuestAssignment.VillagerMatcher;
import com.qeapi.data.MarkerTextureOverrides;
import com.qeapi.quest.PoolBehavior;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public abstract class AssignmentProvider implements DataProvider {

    protected final PackOutput output;
    protected final String modId;
    private final Map<String, EntityQuestAssignment> assignments = new LinkedHashMap<>();
    private final Map<String, BlockQuestAssignment> blockAssignments = new LinkedHashMap<>();

    protected AssignmentProvider(PackOutput output, String modId) {
        this.output = output;
        this.modId = modId;
    }

    protected abstract void addAssignments();

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        assignments.clear();
        blockAssignments.clear();
        addAssignments();

        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (Map.Entry<String, EntityQuestAssignment> entry : assignments.entrySet()) {
            Path path = output.getOutputFolder()
                    .resolve("data").resolve(modId).resolve("entity_quest_assignment")
                    .resolve(entry.getKey() + ".json");

            JsonElement json = EntityQuestAssignment.CODEC.encodeStart(JsonOps.INSTANCE, entry.getValue())
                    .resultOrPartial(error -> QuestAPI.LOGGER.error("Failed to encode assignment {}: {}", entry.getKey(), error))
                    .orElse(null);

            if (json != null) {
                futures.add(DataProvider.saveStable(cache, json, path));
            }
        }
        for (Map.Entry<String, BlockQuestAssignment> entry : blockAssignments.entrySet()) {
            Path path = output.getOutputFolder()
                    .resolve("data").resolve(modId).resolve("block_quest_assignment")
                    .resolve(entry.getKey() + ".json");

            JsonElement json = BlockQuestAssignment.CODEC.encodeStart(JsonOps.INSTANCE, entry.getValue())
                    .resultOrPartial(error -> QuestAPI.LOGGER.error("Failed to encode block assignment {}: {}", entry.getKey(), error))
                    .orElse(null);

            if (json != null) {
                futures.add(DataProvider.saveStable(cache, json, path));
            }
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    @Override
    public String getName() {
        return "Quest API Assignments: " + modId;
    }

    protected AssignmentBuilder assign(String fileName, String entityId) {
        return new AssignmentBuilder(fileName, ResourceLocation.parse(entityId));
    }

    protected BlockAssignmentBuilder assignBlock(String fileName, String blockId) {
        return new BlockAssignmentBuilder(fileName, ResourceLocation.parse(blockId));
    }

    public class AssignmentBuilder {
        private final String fileName;
        private final ResourceLocation entityId;
        private final List<String> questPools = new ArrayList<>();
        private double questChance = 1.0;
        private Optional<Integer> chunkRestrictionRadius = Optional.empty();
        private Optional<VillagerMatcher> villagerData = Optional.empty();
        private Optional<ResourceLocation> acceptQuestSoundOverride = Optional.empty();
        private Optional<ResourceLocation> finishQuestSoundOverride = Optional.empty();
        private Optional<EntityQuestAssignment.OverworldMessage> overworldMessage = Optional.empty();
        private Optional<MarkerTextureOverrides> markerTextureOverride = Optional.empty();
        private final PoolBehaviorBuilder behavior = new PoolBehaviorBuilder();

        AssignmentBuilder(String fileName, ResourceLocation entityId) {
            this.fileName = fileName;
            this.entityId = entityId;
        }

        public AssignmentBuilder questPool(String... pools) {
            questPools.addAll(Arrays.asList(pools));
            return this;
        }

        public AssignmentBuilder questChance(double chance) {
            this.questChance = chance;
            return this;
        }

        public AssignmentBuilder chunkRestrictionRadius(int radius) {
            this.chunkRestrictionRadius = Optional.of(radius);
            return this;
        }

        public AssignmentBuilder villager(String biomeType, String profession) {
            this.villagerData = Optional.of(new VillagerMatcher(
                    Optional.ofNullable(biomeType), Optional.ofNullable(profession)));
            return this;
        }

        public AssignmentBuilder villagerProfession(String profession) {
            return villager(null, profession);
        }

        public AssignmentBuilder villagerBiome(String biomeType) {
            return villager(biomeType, null);
        }

        // overrides the config default for entities carrying this assignment, beaten in turn by a quest's own override
        public AssignmentBuilder acceptQuestSoundOverride(ResourceLocation soundId) {
            this.acceptQuestSoundOverride = Optional.of(soundId);
            return this;
        }

        public AssignmentBuilder finishQuestSoundOverride(ResourceLocation soundId) {
            this.finishQuestSoundOverride = Optional.of(soundId);
            return this;
        }

        // renderMessage: force overworld text on/off for this assignment regardless of the global config; either text override (a lang key) may be left absent
        public AssignmentBuilder overworldMessage(Optional<Boolean> renderMessage, Optional<String> availableTextKey,
                                                    Optional<String> finishedTextKey) {
            this.overworldMessage = Optional.of(new EntityQuestAssignment.OverworldMessage(
                    renderMessage,
                    availableTextKey.map(net.minecraft.network.chat.Component::translatable),
                    finishedTextKey.map(net.minecraft.network.chat.Component::translatable)));
            return this;
        }

        // beaten in turn by a quest's own override, same priority as the sound/text ones above
        public AssignmentBuilder markerTextureOverride(MarkerTextureOverrides override) {
            this.markerTextureOverride = Optional.of(override);
            return this;
        }

        public AssignmentBuilder tierGating(PoolBehavior.TierGating gating) {
            behavior.tierGating = gating;
            return this;
        }

        public AssignmentBuilder selectAll() {
            behavior.select(PoolBehavior.Selection.ALL, Optional.empty(), 1);
            return this;
        }

        public AssignmentBuilder randomN(int count) {
            behavior.select(PoolBehavior.Selection.RANDOM_N, Optional.of(count), 1);
            return this;
        }

        // a new set of `count` quests every `refreshDays` in-game days
        public AssignmentBuilder rotating(int count, int refreshDays) {
            behavior.select(PoolBehavior.Selection.ROTATING, Optional.of(count), refreshDays);
            return this;
        }

        public void add() {
            assignments.put(fileName, new EntityQuestAssignment(
                    entityId, List.copyOf(questPools), questChance, chunkRestrictionRadius, villagerData,
                    acceptQuestSoundOverride, finishQuestSoundOverride, overworldMessage, markerTextureOverride,
                    behavior.build()));
        }
    }

    public class BlockAssignmentBuilder {
        private final String fileName;
        private final ResourceLocation blockId;
        private final List<String> questPools = new ArrayList<>();
        private Optional<ResourceLocation> acceptQuestSoundOverride = Optional.empty();
        private Optional<ResourceLocation> finishQuestSoundOverride = Optional.empty();
        private Optional<MarkerTextureOverrides> markerTextureOverride = Optional.empty();
        private final PoolBehaviorBuilder behavior = new PoolBehaviorBuilder();

        BlockAssignmentBuilder(String fileName, ResourceLocation blockId) {
            this.fileName = fileName;
            this.blockId = blockId;
        }

        public BlockAssignmentBuilder questPool(String... pools) {
            questPools.addAll(Arrays.asList(pools));
            return this;
        }

        public BlockAssignmentBuilder acceptQuestSoundOverride(ResourceLocation soundId) {
            this.acceptQuestSoundOverride = Optional.of(soundId);
            return this;
        }

        public BlockAssignmentBuilder finishQuestSoundOverride(ResourceLocation soundId) {
            this.finishQuestSoundOverride = Optional.of(soundId);
            return this;
        }

        public BlockAssignmentBuilder markerTextureOverride(MarkerTextureOverrides override) {
            this.markerTextureOverride = Optional.of(override);
            return this;
        }

        public BlockAssignmentBuilder tierGating(PoolBehavior.TierGating gating) {
            behavior.tierGating = gating;
            return this;
        }

        public BlockAssignmentBuilder selectAll() {
            behavior.select(PoolBehavior.Selection.ALL, Optional.empty(), 1);
            return this;
        }

        public BlockAssignmentBuilder randomN(int count) {
            behavior.select(PoolBehavior.Selection.RANDOM_N, Optional.of(count), 1);
            return this;
        }

        public BlockAssignmentBuilder rotating(int count, int refreshDays) {
            behavior.select(PoolBehavior.Selection.ROTATING, Optional.of(count), refreshDays);
            return this;
        }

        public void add() {
            blockAssignments.put(fileName, new BlockQuestAssignment(blockId, List.copyOf(questPools),
                    acceptQuestSoundOverride, finishQuestSoundOverride, markerTextureOverride, behavior.build()));
        }
    }

    private static class PoolBehaviorBuilder {
        private PoolBehavior.TierGating tierGating = PoolBehavior.TierGating.ORDER;
        private PoolBehavior.Selection selection = PoolBehavior.Selection.ONE_PER_TIER;
        private Optional<Integer> count = Optional.empty();
        private int refreshDays = 1;

        void select(PoolBehavior.Selection selection, Optional<Integer> count, int refreshDays) {
            this.selection = selection;
            this.count = count;
            this.refreshDays = refreshDays;
        }

        PoolBehavior build() {
            return new PoolBehavior(tierGating, selection, count, refreshDays);
        }
    }
}
