package com.qeapi.network.packet;

import com.qeapi.QuestAPI;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

// Journal's Teleport button - resolved by giver UUID + dimension, same as DismissJournalQuestPacket,
// and same real-entity-only limitation (quest block givers aren't resolvable this way). The server
// re-validates the config gate and task/requirement completion itself - never trust the client's
// decision to show the button as the only gate (see NeoForgeNetworking/FabricNetworking's
// computeTeleportAvailable, called again at handle time here).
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
