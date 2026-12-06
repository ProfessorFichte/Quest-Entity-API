package com.qeapi.quest.requirement;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.QuestManager;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestPool;
import com.qeapi.util.TextFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// A pool counts as done once the player has claimed a quest of its highest tier, at any giver.
public record CompletedPoolsRequirement(
        List<ResourceLocation> pools,
        Optional<ResourceLocation> textureOverrideId
) implements QuestRequirement {

    public static final ResourceLocation DEFAULT_TEXTURE = QuestAPI.id("textures/gui/quest_requirements/has_advancement.png");

    public static final MapCodec<CompletedPoolsRequirement> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.listOf()
                            .validate(list -> list.isEmpty()
                                    ? DataResult.error(() -> "pools needs at least one entry")
                                    : DataResult.success(list))
                            .fieldOf("pools").forGetter(CompletedPoolsRequirement::pools),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(CompletedPoolsRequirement::textureOverrideId)
            ).apply(instance, CompletedPoolsRequirement::new)
    );

    private static final Set<ResourceLocation> WARNED = ConcurrentHashMap.newKeySet();

    @Override
    public ResourceLocation getTypeId() {
        return QuestAPI.id("completed_pools");
    }

    @Override
    public boolean isMet(ServerPlayer player) {
        PlayerQuestData data = QuestEntityAccess.getPlayerData(player);
        for (ResourceLocation poolId : pools) {
            if (!isPoolDone(poolId, data)) return false;
        }
        return true;
    }

    private static boolean isPoolDone(ResourceLocation poolId, PlayerQuestData data) {
        Optional<QuestPool> pool = QuestManager.getQuestPoolFromTag(poolId);
        List<Quest> quests = pool.map(p -> p.getAllQuests().stream().filter(Quest::isModLoaded).toList()).orElse(List.of());
        if (quests.isEmpty()) {
            if (WARNED.add(poolId)) {
                QuestAPI.LOGGER.warn("completed_pools: pool {} is missing or empty", poolId);
            }
            return false;
        }
        int maxTier = quests.stream().mapToInt(Quest::tier).max().getAsInt();
        return quests.stream().anyMatch(q -> q.tier() == maxTier && data.hasClaimedQuest(q.id()));
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("requirement.quest_api.completed_pools", getPoolNames());
    }

    @Override
    public Component getFailureMessage() {
        return Component.translatable("requirement.quest_api.completed_pools.failure", getPoolNames());
    }

    // "villager_quests:minecraft/farmer" -> "Farmer"
    private String getPoolNames() {
        return pools.stream()
                .map(id -> {
                    String path = id.getPath();
                    return TextFormatting.titleCaseWords(path.substring(path.lastIndexOf('/') + 1));
                })
                .collect(java.util.stream.Collectors.joining(", "));
    }

    @Override
    public Optional<ResourceLocation> getDisplayTexture() {
        return Optional.of(textureOverrideId.orElse(DEFAULT_TEXTURE));
    }

    public static CompletedPoolsRequirement of(List<ResourceLocation> pools) {
        return new CompletedPoolsRequirement(pools, Optional.empty());
    }
}
