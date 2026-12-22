package com.qeapi.network.packet;

import com.qeapi.QuestAPI;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.UUID;

public record TrackedQuestPacket(Optional<Data> data) implements CustomPacketPayload {

    public static final ResourceLocation ID = QuestAPI.id("tracked_quest");
    public static final Type<TrackedQuestPacket> TYPE = new Type<>(ID);

    public record Data(UUID giver, Quest quest, QuestProgress progress, boolean readyToClaim, String giverName) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Data::giver,
                Quest.STREAM_CODEC, Data::quest,
                QuestProgress.STREAM_CODEC, Data::progress,
                ByteBufCodecs.BOOL, Data::readyToClaim,
                ByteBufCodecs.STRING_UTF8, Data::giverName,
                Data::new
        );
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, TrackedQuestPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Data.STREAM_CODEC), TrackedQuestPacket::data,
            TrackedQuestPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
