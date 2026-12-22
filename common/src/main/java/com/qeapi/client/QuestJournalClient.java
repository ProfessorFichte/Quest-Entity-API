package com.qeapi.client;

import com.qeapi.client.gui.QuestJournalScreen;
import com.qeapi.network.ClientPacketSender;
import com.qeapi.network.packet.JournalEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;

public final class QuestJournalClient {

    private static Screen pendingParent;
    private static boolean waitingForHub;
    private static boolean openRequested;

    private QuestJournalClient() {}

    public static void openFromHub(Screen parent) {
        pendingParent = parent;
        waitingForHub = true;
        ClientPacketSender.sendRequestJournal();
    }

    public static void onRequested() {
        openRequested = true;
    }

    public static void handle(List<JournalEntry> entries) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof QuestJournalScreen journalScreen) {
            journalScreen.updateEntries(entries);
            reset();
            return;
        }
        // The server also answers favorite, track and dismiss clicks, the player may have closed the journal by then.
        if (!openRequested) return;

        Screen parent = null;
        if (waitingForHub) {
            if (minecraft.screen != null && minecraft.screen == pendingParent) {
                parent = pendingParent;
            } else if (minecraft.screen != null) {
                reset();
                return;
            }
        }
        reset();
        minecraft.setScreen(new QuestJournalScreen(entries, parent));
    }

    public static void reset() {
        pendingParent = null;
        waitingForHub = false;
        openRequested = false;
    }
}
