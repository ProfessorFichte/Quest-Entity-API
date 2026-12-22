package com.qeapi.network.packet;

import com.qeapi.QuestAPI;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record ToggleTrackQuestPacket(UUID entityUuid, ResourceLocation questId) implements CustomPacketPayload {

    public static final ResourceLocation ID = QuestAPI.id("toggle_track_quest");
    public static final Type<ToggleTrackQuestPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleTrackQuestPacket> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ToggleTrackQuestPacket::entityUuid,
            ResourceLocation.STREAM_CODEC, ToggleTrackQuestPacket::questId,
            ToggleTrackQuestPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
