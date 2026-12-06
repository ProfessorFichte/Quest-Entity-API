package com.qeapi.client;

import com.qeapi.client.gui.QuestJournalScreen;
import com.qeapi.network.ClientPacketSender;
import com.qeapi.network.packet.JournalEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;

// The journal comes from the server, so opening it from the RPG Hub waits for the reply.
// The hub screen is remembered as parent only while it is still open when the reply arrives.
public final class QuestJournalClient {

    private static Screen pendingParent;
    private static boolean waitingForHub;

    private QuestJournalClient() {}

    public static void openFromHub(Screen parent) {
        pendingParent = parent;
        waitingForHub = true;
        ClientPacketSender.sendRequestJournal();
    }

    public static void handle(List<JournalEntry> entries) {
        Minecraft minecraft = Minecraft.getInstance();
        // reuse the open screen, so favoriting/cancelling keeps the search filter, scroll position and selected row
        if (minecraft.screen instanceof QuestJournalScreen journalScreen) {
            journalScreen.updateEntries(entries);
            reset();
            return;
        }

        Screen parent = null;
        if (waitingForHub) {
            if (minecraft.screen != null && minecraft.screen == pendingParent) {
                parent = pendingParent;
            } else if (minecraft.screen != null) {
                // the player already moved on to another window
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
    }
}
