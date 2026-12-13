package com.qeapi.client;

import com.qeapi.QuestAPI;

public final class QuestAPIClient {

    private QuestAPIClient() {}

    public static void init() {
        QuestAPI.LOGGER.debug("Initializing Quest API client");

        registerPacketHandlers();
        registerRenderers();
    }

    private static void registerPacketHandlers() {
    }

    private static void registerRenderers() {
    }
}
