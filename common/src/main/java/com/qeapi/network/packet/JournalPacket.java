package com.qeapi.network.packet;

import com.qeapi.QuestAPI;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

// Sent in response to RequestJournalPacket - every quest the player has active or has ever
// completed, across every quest-giver. See JournalEntry.
public record JournalPacket(List<JournalEntry> entries) implements CustomPacketPayload {

    public static final ResourceLocation ID = QuestAPI.id("journal");
    public static final Type<JournalPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, JournalPacket> STREAM_CODEC = StreamCodec.composite(
            JournalEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), JournalPacket::entries,
            JournalPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
