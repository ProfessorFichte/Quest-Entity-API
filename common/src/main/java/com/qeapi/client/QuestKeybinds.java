package com.qeapi.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.qeapi.network.ClientPacketSender;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class QuestKeybinds {

    public static final String CATEGORY = "key.categories.quest_api";

    public static final KeyMapping OPEN_ACTIVE_QUESTS = new KeyMapping(
            "key.quest_api.open_active_quests",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_J,
            CATEGORY
    );

    private QuestKeybinds() {}

    // Only fires while no screen is open, so closing the journal with the same key is handled in QuestJournalScreen.
    public static void tick() {
        QuestTrackerClient.tick();
        Minecraft minecraft = Minecraft.getInstance();
        while (OPEN_ACTIVE_QUESTS.consumeClick()) {
            if (minecraft.player != null && minecraft.screen == null) {
                ClientPacketSender.sendRequestJournal();
            }
        }
    }
}
