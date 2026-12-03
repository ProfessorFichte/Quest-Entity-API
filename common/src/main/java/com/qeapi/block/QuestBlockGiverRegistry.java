package com.qeapi.block;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

// Maps a synthetic negative "entity id" to a block giver's position, so QuestBlock interactions can
// reuse the existing entityId-keyed packet/GUI plumbing (OpenQuestMenuPacket, AcceptQuestPacket, ...)
// without widening every packet to carry a BlockPos. Real entity ids are always >= 0, so any negative
// id unambiguously means "look this up here instead of Level.getEntity". Ids are session-scoped
// (assigned lazily, never persisted) - a packet referencing one is only ever in flight while its
// QuestBlockEntity is loaded, since the player had to right-click the block to get the id at all.
public final class QuestBlockGiverRegistry {

    private QuestBlockGiverRegistry() {}

    private static final AtomicInteger NEXT_ID = new AtomicInteger(-1);
    private static final Map<Integer, GlobalPos> ID_TO_POS = new ConcurrentHashMap<>();

    public static int assign(GlobalPos pos) {
        int id = NEXT_ID.getAndDecrement();
        ID_TO_POS.put(id, pos);
        return id;
    }

    public static void release(int id) {
        ID_TO_POS.remove(id);
    }

    public static boolean isBlockGiverId(int id) {
        return id < 0;
    }

    public static Optional<QuestBlockEntity> resolve(int id, MinecraftServer server) {
        if (server == null || !isBlockGiverId(id)) {
            return Optional.empty();
        }
        GlobalPos pos = ID_TO_POS.get(id);
        if (pos == null) {
            return Optional.empty();
        }
        var level = server.getLevel(pos.dimension());
        if (level == null) {
            return Optional.empty();
        }
        if (level.getBlockEntity(pos.pos()) instanceof QuestBlockEntity questBlockEntity && questBlockEntity.getGiverId() == id) {
            return Optional.of(questBlockEntity);
        }
        return Optional.empty();
    }
}
