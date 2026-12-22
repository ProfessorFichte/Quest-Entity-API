package com.qeapi.client;

import com.mrpg_lib.api.client.hud.HudSource;
import com.mrpg_lib.api.client.hud.RpgHud;
import com.qeapi.config.QuestAPIVisualConfig;
import com.qeapi.event.QuestEventHandler;
import net.minecraft.network.chat.Component;

public final class QuestHudSource {

    private QuestHudSource() {}

    public static void register() {
        RpgHud.registerSource(HudSource.builder(QuestEventHandler.HUD_SOURCE)
                .name(Component.translatable("hud.quest_api.source"))
                .build());
        RpgHud.registerSource(HudSource.builder(QuestTrackerClient.SOURCE)
                .name(Component.translatable("hud.quest_api.tracker_source"))
                .trackerWhen(() -> QuestAPIVisualConfig.get().show_quest_tracker)
                .trackerRenderer(new QuestTrackerRenderer())
                .build());
    }
}
