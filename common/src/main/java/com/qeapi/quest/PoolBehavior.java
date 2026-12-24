package com.qeapi.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Optional;
import java.util.Set;

// How a giver offers its pool, set on assignments with "tier_gating" and "selection".
// Default for entities: order + one_per_tier, for quest blocks: free + all.
// A quest's own follow_quest_order still wins.
public record PoolBehavior(TierGating tierGating, Selection selection, Optional<Integer> count, int refreshDays) {
    public static final PoolBehavior DEFAULT = new PoolBehavior(TierGating.ORDER, Selection.ONE_PER_TIER, Optional.empty(), 1);
    public static final PoolBehavior BLOCK_DEFAULT = new PoolBehavior(TierGating.FREE, Selection.ALL, Optional.empty(), 1);

    public enum TierGating implements StringRepresentable {
        ORDER("order"),
        FREE("free"),
        FULL_TIER("full_tier");

        public static final Codec<TierGating> CODEC = StringRepresentable.fromEnum(TierGating::values);
        private final String name;

        TierGating(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public enum Selection implements StringRepresentable {
        ONE_PER_TIER("one_per_tier"),
        ALL("all"),
        RANDOM_N("random_n"),
        ROTATING("rotating");

        public static final Codec<Selection> CODEC = StringRepresentable.fromEnum(Selection::values);
        private final String name;

        Selection(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public boolean usesCount() {
            return this == RANDOM_N || this == ROTATING;
        }
    }

    // Flat fields, so they sit directly in the assignment JSON.
    public static final MapCodec<PoolBehavior> MAP_CODEC = mapCodec(DEFAULT);
    public static final MapCodec<PoolBehavior> BLOCK_MAP_CODEC = mapCodec(BLOCK_DEFAULT);

    public static final Codec<PoolBehavior> CODEC = MAP_CODEC.codec();

    private static MapCodec<PoolBehavior> mapCodec(PoolBehavior defaults) {
        return RecordCodecBuilder.<PoolBehavior>mapCodec(instance ->
                instance.group(
                        TierGating.CODEC.optionalFieldOf("tier_gating", defaults.tierGating).forGetter(PoolBehavior::tierGating),
                        Selection.CODEC.optionalFieldOf("selection", defaults.selection).forGetter(PoolBehavior::selection),
                        Codec.intRange(1, 64).optionalFieldOf("count").forGetter(PoolBehavior::count),
                        Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("refresh_days", defaults.refreshDays).forGetter(PoolBehavior::refreshDays)
                ).apply(instance, PoolBehavior::new)
        ).validate(PoolBehavior::validate);
    }

    private static DataResult<PoolBehavior> validate(PoolBehavior behavior) {
        if (behavior.selection.usesCount() && behavior.count.isEmpty()) {
            return DataResult.error(() -> "selection '" + behavior.selection.getSerializedName() + "' needs a count");
        }
        return DataResult.success(behavior);
    }

    public int countOrDefault() {
        return count.orElse(1);
    }

    public TierGating effectiveGating(Quest quest) {
        Optional<Boolean> override = quest.followQuestOrderOverride();
        if (override.isEmpty()) {
            return tierGating;
        }
        if (!override.get()) {
            return TierGating.FREE;
        }
        return tierGating == TierGating.FULL_TIER ? TierGating.FULL_TIER : TierGating.ORDER;
    }

    public boolean isLocked(List<QuestPool> pools, Quest quest, Set<ResourceLocation> completedQuests,
                            Optional<String> chosenGroup, Optional<String> activeLine) {
        TierGating gating = effectiveGating(quest);
        if (gating == TierGating.FREE || quest.tier() <= 1) {
            return false;
        }
        for (QuestPool pool : pools) {
            if (pool.getQuestsForTier(quest.tier()).stream().noneMatch(q -> q.id().equals(quest.id()))) continue;
            for (int lowerTier = 1; lowerTier < quest.tier(); lowerTier++) {
                List<Quest> lowerTierQuests = pool.getQuestsForTier(lowerTier);
                if (gating == TierGating.ORDER) {
                    if (!lowerTierQuests.isEmpty() && lowerTierQuests.stream().noneMatch(q -> completedQuests.contains(q.id()))) {
                        return true;
                    }
                } else {
                    boolean missing = lowerTierQuests.stream()
                            .filter(q -> q.questGroup().isEmpty() || q.questGroup().equals(chosenGroup))
                            .filter(q -> q.questLine().isEmpty() || q.questLine().equals(activeLine))
                            .anyMatch(q -> !completedQuests.contains(q.id()));
                    if (missing) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
