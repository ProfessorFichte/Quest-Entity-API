package com.qeapi.event;

import net.minecraft.server.MinecraftServer;

public final class QuestWorldTicker {

    private QuestWorldTicker() {}

    public static void tickSecond(MinecraftServer server) {
        QuestStructurePlacer.tick(server);
        QuestMobSpawner.tick(server);
    }

    public static void reset() {
        QuestStructurePlacer.reset();
        QuestMobSpawner.reset();
    }
}
