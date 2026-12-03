package com.qeapi.network.packet;

import com.qeapi.QuestAPI;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

// Cancels an ACTIVE quest from the Quest Journal - identified by giver UUID + dimension rather than
// the client-visible int entity id DismissQuestPacket uses, since the Journal can list givers the
// player isn't currently near. Only resolves real entities via ServerLevel.getEntity(UUID); quest
// block givers (see QuestBlockGiverAccess) aren't resolvable this way and can't be cancelled here.
public record DismissJournalQuestPacket(UUID entityUuid, ResourceLocation dimension) implements CustomPacketPayload {

    public static final ResourceLocation ID = QuestAPI.id("dismiss_journal_quest");
    public static final Type<DismissJournalQuestPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, DismissJournalQuestPacket> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, DismissJournalQuestPacket::entityUuid,
            ResourceLocation.STREAM_CODEC, DismissJournalQuestPacket::dimension,
            DismissJournalQuestPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
