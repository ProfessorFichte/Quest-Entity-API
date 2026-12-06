package com.qeapi.network.packet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.UUID;

// Sent when the player approaches a quest-bearing entity, so the marker (and the overworld text
// below it) can render. overworldAvailableText/overworldFinishedText are already fully resolved
// (override chain applied, {entity_name}/{player_name} mutated) - see OverworldMessageResolver -
// and empty when overworld text is disabled for this entity. markerTextureOverride is the same
// deal, already resolved for whichever marker state this sync represents - empty means "use the
// default texture for that state".
public record SyncEntityQuestsPacket(
        int entityId,
        UUID entityUuid,
        ResourceLocation questPoolId,
        boolean hasActiveQuest,
        boolean isQuestComplete,
        boolean allQuestsCompleted,
        boolean enraged,
        Optional<Component> overworldAvailableText,
        Optional<Component> overworldFinishedText,
        Optional<ResourceLocation> markerTextureOverride,
        // decided on the server (QuestEntity#shouldShowQuestMarker), since e.g. day time isn't reliable on the client
        boolean markerHidden
) implements CustomPacketPayload {

    public static final ResourceLocation ID = QuestAPI.id("sync_entity_quests");
    public static final Type<SyncEntityQuestsPacket> TYPE = new Type<>(ID);

    public static final Codec<SyncEntityQuestsPacket> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.INT.fieldOf("entity_id").forGetter(SyncEntityQuestsPacket::entityId),
                    UUIDUtil.STRING_CODEC.fieldOf("entity_uuid").forGetter(SyncEntityQuestsPacket::entityUuid),
                    ResourceLocation.CODEC.fieldOf("quest_pool_id").forGetter(SyncEntityQuestsPacket::questPoolId),
                    Codec.BOOL.fieldOf("has_active_quest").forGetter(SyncEntityQuestsPacket::hasActiveQuest),
                    Codec.BOOL.fieldOf("is_quest_complete").forGetter(SyncEntityQuestsPacket::isQuestComplete),
                    Codec.BOOL.fieldOf("all_quests_completed").forGetter(SyncEntityQuestsPacket::allQuestsCompleted),
                    Codec.BOOL.fieldOf("enraged").forGetter(SyncEntityQuestsPacket::enraged),
                    ComponentSerialization.CODEC.optionalFieldOf("overworld_available_text")
                            .forGetter(SyncEntityQuestsPacket::overworldAvailableText),
                    ComponentSerialization.CODEC.optionalFieldOf("overworld_finished_text")
                            .forGetter(SyncEntityQuestsPacket::overworldFinishedText),
                    ResourceLocation.CODEC.optionalFieldOf("marker_texture_override")
                            .forGetter(SyncEntityQuestsPacket::markerTextureOverride),
                    Codec.BOOL.optionalFieldOf("marker_hidden", false).forGetter(SyncEntityQuestsPacket::markerHidden)
            ).apply(instance, SyncEntityQuestsPacket::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncEntityQuestsPacket> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
