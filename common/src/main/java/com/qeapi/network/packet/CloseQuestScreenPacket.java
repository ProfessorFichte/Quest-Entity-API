package com.qeapi.network.packet;

import com.qeapi.network.QENetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record CloseQuestScreenPacket(
        int entityId
) implements CustomPacketPayload {

    public static final Type<CloseQuestScreenPacket> TYPE = new Type<>(QENetworking.CLOSE_QUEST_SCREEN);

    public static final StreamCodec<RegistryFriendlyByteBuf, CloseQuestScreenPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, CloseQuestScreenPacket::entityId,
                    CloseQuestScreenPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
