package com.qeapi.event;

import com.qeapi.block.QuestBlockGiverRegistry;
import com.qeapi.config.QuestAPIFunctionalConfig;
import com.qeapi.network.QuestServerNetworking;
import com.qeapi.network.packet.CloseQuestScreenPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// The server closes the window, because only it knows the real interaction_range.
public final class QuestMenuTracker {

    private static final double EXTRA_RANGE = 1.0;
    private static final int CHECK_INTERVAL_TICKS = 5;

    private record OpenMenu(int giverId, boolean showingAll, boolean watchRange) {}

    private static final Map<UUID, OpenMenu> OPEN_MENUS = new HashMap<>();

    private QuestMenuTracker() {}

    public static void start(ServerPlayer player, int giverId, boolean showingAll) {
        Vec3 pos = giverPosition(player, giverId);
        OPEN_MENUS.put(player.getUUID(), new OpenMenu(giverId, showingAll, pos != null && isWithin(player, pos, 0)));
    }

    public static boolean isShowingAll(ServerPlayer player, int giverId) {
        OpenMenu menu = OPEN_MENUS.get(player.getUUID());
        return menu != null && menu.giverId() == giverId && menu.showingAll();
    }

    public static void onMenuClosed(ServerPlayer player, int giverId) {
        OpenMenu menu = OPEN_MENUS.get(player.getUUID());
        if (menu != null && menu.giverId() == giverId) OPEN_MENUS.remove(player.getUUID());
    }

    public static void forgetPlayer(UUID playerUuid) {
        OPEN_MENUS.remove(playerUuid);
    }

    public static void clear() {
        OPEN_MENUS.clear();
    }

    public static void close(ServerPlayer player) {
        OpenMenu menu = OPEN_MENUS.remove(player.getUUID());
        if (menu != null) QuestServerNetworking.send(player, new CloseQuestScreenPacket(menu.giverId()));
    }

    public static void tick(MinecraftServer server) {
        if (OPEN_MENUS.isEmpty() || server.getTickCount() % CHECK_INTERVAL_TICKS != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            OpenMenu menu = OPEN_MENUS.get(player.getUUID());
            if (menu == null || !menu.watchRange()) continue;
            Vec3 pos = giverPosition(player, menu.giverId());
            if (pos == null) {
                close(player);
            } else if (!isWithin(player, pos, EXTRA_RANGE)) {
                close(player);
                player.displayClientMessage(Component.translatable("message.quest_api.too_far_away"), true);
            }
        }
    }

    private static boolean isWithin(ServerPlayer player, Vec3 pos, double extra) {
        double range = QuestAPIFunctionalConfig.get().interaction_range + extra;
        return player.distanceToSqr(pos) <= range * range;
    }

    private static Vec3 giverPosition(ServerPlayer player, int giverId) {
        if (QuestBlockGiverRegistry.isBlockGiverId(giverId)) {
            return QuestBlockGiverRegistry.resolve(giverId, player.getServer())
                    .filter(block -> block.getLevel() == player.level())
                    .map(block -> Vec3.atCenterOf(block.getBlockPos()))
                    .orElse(null);
        }
        Entity giver = player.serverLevel().getEntity(giverId);
        return giver != null && giver.isAlive() ? giver.position() : null;
    }
}
