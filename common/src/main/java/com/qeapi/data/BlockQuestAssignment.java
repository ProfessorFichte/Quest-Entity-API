package com.qeapi.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.quest.PoolBehavior;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Optional;

// Assigns a quest pool to a block type via data files - the block-world equivalent of
// EntityQuestAssignment. Always applies (no quest_chance roll: a block quest-giver is either
// placed with a pool or it isn't) and has no chunk-restriction/villager-matcher equivalent, since
// those exist to stop every nearby villager from rolling the same quest, which doesn't apply here.
//
// Example JSON:
// {
//   "block_id": "mymod:notice_board",
//   "quest_pool": "quest_api:test_quests",
//   "tier_gating": "free",
//   "selection": "all"
// }
// "tier_gating"/"selection" work the same as on entity assignments, but default to free + all, see PoolBehavior.
public record BlockQuestAssignment(
        ResourceLocation blockId,
        List<String> questPools,
        Optional<ResourceLocation> acceptQuestSoundOverride,
        Optional<ResourceLocation> finishQuestSoundOverride,
        Optional<MarkerTextureOverrides> markerTextureOverride,
        PoolBehavior poolBehavior
) {
    private static final Codec<List<String>> QUEST_POOLS_CODEC = Codec.either(Codec.STRING, Codec.STRING.listOf())
            .xmap(
                    either -> either.map(List::of, list -> list),
                    list -> list.size() == 1 ? Either.left(list.get(0)) : Either.right(list)
            );

    public static final Codec<BlockQuestAssignment> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    ResourceLocation.CODEC.fieldOf("block_id").forGetter(BlockQuestAssignment::blockId),
                    QUEST_POOLS_CODEC.fieldOf("quest_pool").forGetter(BlockQuestAssignment::questPools),
                    ResourceLocation.CODEC.optionalFieldOf("accept_quest_sound_override").forGetter(BlockQuestAssignment::acceptQuestSoundOverride),
                    ResourceLocation.CODEC.optionalFieldOf("finish_quest_sound_override").forGetter(BlockQuestAssignment::finishQuestSoundOverride),
                    MarkerTextureOverrides.CODEC.optionalFieldOf("quest_marker_texture_override").forGetter(BlockQuestAssignment::markerTextureOverride),
                    PoolBehavior.BLOCK_MAP_CODEC.forGetter(BlockQuestAssignment::poolBehavior)
            ).apply(instance, BlockQuestAssignment::new)
    );

    public String pickQuestPool(RandomSource random) {
        if (questPools.size() == 1) {
            return questPools.get(0);
        }
        return questPools.get(random.nextInt(questPools.size()));
    }
}
