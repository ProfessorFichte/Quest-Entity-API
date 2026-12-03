package com.qeapi.neoforge.network;

import com.qeapi.network.packet.JournalPacket;
import com.qeapi.network.packet.OpenQuestMenuPacket;
import com.qeapi.network.packet.QuestProgressPacket;
import com.qeapi.network.packet.ShowHudMessagePacket;
import com.qeapi.network.packet.SyncDeliveryTargetPacket;
import com.qeapi.network.packet.SyncEntityQuestsPacket;

public final class NeoForgeClientBridge {

    public interface Handler {
        void openQuestMenu(OpenQuestMenuPacket packet);

        void questProgress(QuestProgressPacket packet);

        void syncEntityQuests(SyncEntityQuestsPacket packet);

        void syncDeliveryTarget(SyncDeliveryTargetPacket packet);

        void journal(JournalPacket packet);

        void showHudMessage(ShowHudMessagePacket packet);
    }

    private static volatile Handler handler;

    private NeoForgeClientBridge() {}

    // Set by the client entrypoint; stays null on a dedicated server.
    public static void setHandler(Handler value) {
        handler = value;
    }

    static Handler get() {
        return handler;
    }
}
