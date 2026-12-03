package com.qeapi.network.packet;

import com.qeapi.QuestAPI;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

// Sent when opening the Quest Journal via keybind.
public record RequestJournalPacket() implements CustomPacketPayload {

    public static final ResourceLocation ID = QuestAPI.id("request_journal");
    public static final Type<RequestJournalPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestJournalPacket> STREAM_CODEC =
            StreamCodec.unit(new RequestJournalPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
