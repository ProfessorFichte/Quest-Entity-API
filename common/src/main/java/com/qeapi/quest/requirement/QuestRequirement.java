package com.qeapi.quest.requirement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public interface QuestRequirement {

    Map<ResourceLocation, RequirementType<?>> REQUIREMENT_TYPES = new java.util.concurrent.ConcurrentHashMap<>();

    Codec<QuestRequirement> CODEC = Codec.lazyInitialized(() ->
            ResourceLocation.CODEC.dispatch(
                    "requirement",
                    QuestRequirement::getTypeId,
                    id -> {
                        RequirementType<?> type = REQUIREMENT_TYPES.get(id);
                        if (type == null) {
                            throw new IllegalArgumentException("Unknown requirement type: " + id);
                        }
                        return type.mapCodec();
                    }
            )
    );

    ResourceLocation getTypeId();

    boolean isMet(ServerPlayer player);

    Component getDisplayText();

    Component getFailureMessage();

    // only meaningful when canCheckClientSide() is true; defaults to false (cannot determine)
    default boolean isMetClientSide(Player player) {
        return false;
    }

    default boolean canCheckClientSide() {
        return false;
    }

    default Optional<ResourceLocation> getDisplayTexture() {
        return Optional.empty();
    }

    // see QuestTask.textureOverrideId
    Optional<ResourceLocation> textureOverrideId();

    static <T extends QuestRequirement> void registerType(ResourceLocation id, MapCodec<T> codec) {
        if (REQUIREMENT_TYPES.containsKey(id)) {
            QuestAPI.LOGGER.warn("Quest type {} registered twice, the later one wins", id);
        }
        REQUIREMENT_TYPES.put(id, new RequirementType<>(id, codec));
    }

    static void registerBuiltInTypes() {
        registerType(QuestAPI.id("has_advancement"), HasAdvancementRequirement.CODEC);
        registerType(QuestAPI.id("completed_pools"), CompletedPoolsRequirement.CODEC);
        registerType(QuestAPI.id("has_item"), HasItemRequirement.CODEC);
        registerType(QuestAPI.id("has_level"), HasLevelRequirement.CODEC);
        registerType(ResourceLocation.fromNamespaceAndPath("levelz", "has_levelz_skill"), HasLevelZSkillRequirement.CODEC);
    }

    record RequirementType<T extends QuestRequirement>(ResourceLocation id, MapCodec<T> codec) {
        @SuppressWarnings("unchecked")
        public MapCodec<QuestRequirement> mapCodec() {
            return (MapCodec<QuestRequirement>) (MapCodec<?>) codec;
        }
    }
}
