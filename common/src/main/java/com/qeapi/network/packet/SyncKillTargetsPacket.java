package com.qeapi.network.packet;

import com.qeapi.network.QENetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.UUID;

public record SyncKillTargetsPacket(
        List<UUID> targets
) implements CustomPacketPayload {

    public static final Type<SyncKillTargetsPacket> TYPE = new Type<>(QENetworking.SYNC_KILL_TARGETS);

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncKillTargetsPacket> STREAM_CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncKillTargetsPacket::targets,
                    SyncKillTargetsPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
