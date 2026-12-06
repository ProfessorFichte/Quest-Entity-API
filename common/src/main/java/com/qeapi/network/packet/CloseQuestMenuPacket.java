package com.qeapi.network.packet;

import com.qeapi.network.QENetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Sent when the quest screen of a giver closes for good (not when it's just refreshed), so the
// server can let the giver walk again - see QuestGiverFocus.
public record CloseQuestMenuPacket(
        int entityId
) implements CustomPacketPayload {

    public static final Type<CloseQuestMenuPacket> TYPE = new Type<>(QENetworking.CLOSE_QUEST_MENU);

    public static final StreamCodec<RegistryFriendlyByteBuf, CloseQuestMenuPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, CloseQuestMenuPacket::entityId,
                    CloseQuestMenuPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
