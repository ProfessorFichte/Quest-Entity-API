package com.qeapi.quest.tracking;

import com.qeapi.api.QuestEntityAccess;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.QuestManager;
import com.qeapi.network.QuestServerNetworking;
import com.qeapi.network.packet.TrackedQuestPacket;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class QuestTracking {
    private static final int SEND_INTERVAL = 5;

    private static final Map<UUID, Integer> SHOWN = new HashMap<>();
    private static final Map<UUID, Integer> LAST_SENT_TICK = new HashMap<>();
    private static final Set<UUID> DIRTY = new HashSet<>();

    private QuestTracking() {}

    public static void sync(ServerPlayer player) {
        refresh(player, true);
    }

    public static void onProgress(ServerPlayer player, UUID giverUuid, QuestProgress progress) {
        PlayerQuestData data = QuestEntityAccess.getPlayerData(player);
        if (data == null || !data.getTrackedQuest().map(ref -> ref.giverUuid().equals(giverUuid)).orElse(false)) return;
        UUID id = player.getUUID();
        int now = player.server.getTickCount();
        Integer last = LAST_SENT_TICK.get(id);
        if (last == null || now - last >= SEND_INTERVAL) {
            refresh(player, false);
        } else {
            DIRTY.add(id);
        }
    }

    public static void untrack(ServerPlayer player) {
        PlayerQuestData data = QuestEntityAccess.getPlayerData(player);
        if (data != null && data.getTrackedQuest().isPresent()) {
            data.clearTrackedQuest();
            QuestEntityAccess.setPlayerData(player, data);
        }
        refresh(player, true);
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % SEND_INTERVAL != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            if (SHOWN.containsKey(id) || DIRTY.contains(id)) {
                refresh(player, false);
            }
        }
    }

    public static void forget(UUID playerId) {
        SHOWN.remove(playerId);
        LAST_SENT_TICK.remove(playerId);
        DIRTY.remove(playerId);
    }

    private static void refresh(ServerPlayer player, boolean force) {
        UUID id = player.getUUID();
        DIRTY.remove(id);
        Optional<TrackedQuestPacket.Data> data = resolve(player);
        Integer signature = data.map(QuestTracking::signature).orElse(null);
        if (!force && Objects.equals(signature, SHOWN.get(id))) return;
        if (signature == null) {
            SHOWN.remove(id);
        } else {
            SHOWN.put(id, signature);
        }
        LAST_SENT_TICK.put(id, player.server.getTickCount());
        QuestServerNetworking.send(player, new TrackedQuestPacket(data));
    }

    private static int signature(TrackedQuestPacket.Data data) {
        return Objects.hash(data.giver(), data.quest().id(), data.progress().getAllTaskProgress(),
                data.progress().getAllConditionTotals(),
                data.readyToClaim(), data.giverName());
    }

    private static Optional<TrackedQuestPacket.Data> resolve(ServerPlayer player) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData == null) return Optional.empty();
        if (playerData.pruneTracked(id -> QuestManager.getQuest(id).isPresent())) {
            QuestEntityAccess.setPlayerData(player, playerData);
        }
        Optional<PlayerQuestData.FavoriteQuestRef> tracked = playerData.getTrackedQuest();
        if (tracked.isEmpty()) return Optional.empty();
        UUID giver = tracked.get().giverUuid();
        Optional<QuestProgress> progress = playerData.getProgressForEntity(giver);
        Optional<Quest> quest = QuestManager.getQuest(tracked.get().questId());
        if (progress.isEmpty() || quest.isEmpty()) return Optional.empty();
        return Optional.of(new TrackedQuestPacket.Data(giver, quest.get(), progress.get().copy(),
                quest.get().isComplete(progress.get()), giverName(player, playerData, giver)));
    }

    private static String giverName(ServerPlayer player, PlayerQuestData data, UUID giver) {
        for (ServerLevel level : player.server.getAllLevels()) {
            Entity entity = level.getEntity(giver);
            if (entity != null) return entity.getName().getString();
        }
        return data.getEntityLocation(giver).map(PlayerQuestData.QuestGiverLocation::displayName).orElse("");
    }
}
