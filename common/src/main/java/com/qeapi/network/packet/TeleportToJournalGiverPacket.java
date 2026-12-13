package com.qeapi.network.packet;

import com.qeapi.QuestAPI;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record TeleportToJournalGiverPacket(UUID entityUuid, ResourceLocation dimension) implements CustomPacketPayload {

    public static final ResourceLocation ID = QuestAPI.id("teleport_to_journal_giver");
    public static final Type<TeleportToJournalGiverPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, TeleportToJournalGiverPacket> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, TeleportToJournalGiverPacket::entityUuid,
            ResourceLocation.STREAM_CODEC, TeleportToJournalGiverPacket::dimension,
            TeleportToJournalGiverPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
