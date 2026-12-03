package com.qeapi.network.packet;

import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.UUID;

// One row of the Quest Journal - either a quest currently in progress or one already completed
// (see PlayerQuestData.getAllProgress/getCompletedQuestHistory, which this combines). progress is
// only present for ACTIVE entries; a COMPLETED one renders every task/reward as done without needing
// real counts.
public record JournalEntry(
        UUID entityUuid,
        GiverLocation location,
        Quest quest,
        Status status,
        Optional<QuestProgress> progress,
        long completedAtMillis,
        boolean favorited,
        boolean teleportAvailable
) {
    public enum Status {
        ACTIVE, COMPLETED
    }

    public record GiverLocation(
            ResourceLocation entityType,
            ResourceLocation dimension,
            BlockPos pos,
            boolean coordinatesKnown,
            String displayName,
            Optional<ResourceLocation> villagerProfession
    ) {
        public static final StreamCodec<RegistryFriendlyByteBuf, GiverLocation> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, GiverLocation::entityType,
                ResourceLocation.STREAM_CODEC, GiverLocation::dimension,
                BlockPos.STREAM_CODEC, GiverLocation::pos,
                ByteBufCodecs.BOOL, GiverLocation::coordinatesKnown,
                ByteBufCodecs.STRING_UTF8, GiverLocation::displayName,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), GiverLocation::villagerProfession,
                GiverLocation::new
        );
    }

    // StreamCodec.composite tops out at 6 fields, so the last two are packed into one nested record
    private record Extra(long completedAtMillis, boolean favorited, boolean teleportAvailable) {
        static final StreamCodec<RegistryFriendlyByteBuf, Extra> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Extra::completedAtMillis,
                ByteBufCodecs.BOOL, Extra::favorited,
                ByteBufCodecs.BOOL, Extra::teleportAvailable,
                Extra::new
        );
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, JournalEntry> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, JournalEntry::entityUuid,
            GiverLocation.STREAM_CODEC, JournalEntry::location,
            Quest.STREAM_CODEC, JournalEntry::quest,
            ByteBufCodecs.BOOL.map(completed -> completed ? Status.COMPLETED : Status.ACTIVE, status -> status == Status.COMPLETED),
            JournalEntry::status,
            ByteBufCodecs.optional(QuestProgress.STREAM_CODEC), JournalEntry::progress,
            Extra.STREAM_CODEC,
            entry -> new Extra(entry.completedAtMillis(), entry.favorited(), entry.teleportAvailable()),
            (entityUuid, location, quest, status, progress, extra) ->
                    new JournalEntry(entityUuid, location, quest, status, progress,
                            extra.completedAtMillis(), extra.favorited(), extra.teleportAvailable())
    );
}
