package com.qeapi.block;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

// Negative ids stand for block givers (real entity ids are >= 0), so block quests reuse the entityId packets.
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

    public static List<QuestBlockEntity> loadedGivers(MinecraftServer server) {
        return ID_TO_POS.keySet().stream().flatMap(id -> resolve(id, server).stream()).toList();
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
