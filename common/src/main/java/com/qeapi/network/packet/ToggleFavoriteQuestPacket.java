package com.qeapi.network.packet;

import com.qeapi.QuestAPI;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

// Pins/unpins a Journal entry to the top of the list - re-toggling the currently-favorited (giver,
// quest) pair clears it instead, since only one quest can be favorited at a time (see
// PlayerQuestData.toggleFavoriteQuest). Identified the same way DismissJournalQuestPacket is, by
// giver UUID + quest id, since favoriting doesn't require the giver to be loaded at all.
public record ToggleFavoriteQuestPacket(UUID entityUuid, ResourceLocation questId) implements CustomPacketPayload {

    public static final ResourceLocation ID = QuestAPI.id("toggle_favorite_quest");
    public static final Type<ToggleFavoriteQuestPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleFavoriteQuestPacket> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ToggleFavoriteQuestPacket::entityUuid,
            ResourceLocation.STREAM_CODEC, ToggleFavoriteQuestPacket::questId,
            ToggleFavoriteQuestPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
