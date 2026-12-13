package com.qeapi.network.packet;

import com.qeapi.network.QENetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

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
