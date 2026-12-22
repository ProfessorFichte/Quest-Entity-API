package com.qeapi.neoforge.network;

import com.qeapi.network.packet.JournalPacket;
import com.qeapi.network.packet.OpenQuestMenuPacket;
import com.qeapi.network.packet.QuestProgressPacket;
import com.qeapi.network.packet.SyncDeliveryTargetPacket;
import com.qeapi.network.packet.SyncEntityQuestsPacket;

public final class NeoForgeClientBridge {

    public interface Handler {
        void openQuestMenu(OpenQuestMenuPacket packet);

        void questProgress(QuestProgressPacket packet);

        void syncEntityQuests(SyncEntityQuestsPacket packet);

        void syncDeliveryTarget(SyncDeliveryTargetPacket packet);

        void journal(JournalPacket packet);

        void trackedQuest(com.qeapi.network.packet.TrackedQuestPacket packet);

        void closeQuestScreen(com.qeapi.network.packet.CloseQuestScreenPacket packet);

        void syncKillTargets(com.qeapi.network.packet.SyncKillTargetsPacket packet);
    }

    private static volatile Handler handler;

    private NeoForgeClientBridge() {}

    public static void setHandler(Handler value) {
        handler = value;
    }

    static Handler get() {
        return handler;
    }
}
