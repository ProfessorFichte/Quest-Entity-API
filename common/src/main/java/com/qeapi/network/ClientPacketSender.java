package com.qeapi.network;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class ClientPacketSender {

    private static PacketSender instance;

    private ClientPacketSender() {}

    public static void setInstance(PacketSender sender) {
        instance = sender;
    }

    public static boolean isAvailable() {
        return instance != null;
    }

    public static void sendAcceptQuest(int entityId, ResourceLocation questId) {
        if (instance != null) {
            instance.sendAcceptQuest(entityId, questId);
        }
    }

    public static void sendDismissQuest(int entityId) {
        if (instance != null) {
            instance.sendDismissQuest(entityId);
        }
    }

    public static void sendClaimRewards(int entityId, List<List<Integer>> poolChoices,
                                         List<Integer> rewardTargetSlots, List<List<Integer>> bringItemSlots,
                                         List<List<Integer>> poolTargetSlots) {
        if (instance != null) {
            instance.sendClaimRewards(entityId, poolChoices, rewardTargetSlots, bringItemSlots, poolTargetSlots);
        }
    }

    public static void sendRequestQuestMenu(int entityId) {
        if (instance != null) {
            instance.sendRequestQuestMenu(entityId);
        }
    }

    public static void sendRequestMerchantMenu(int entityId) {
        if (instance != null) {
            instance.sendRequestMerchantMenu(entityId);
        }
    }

    public static void sendCloseQuestMenu(int entityId) {
        if (instance != null) {
            instance.sendCloseQuestMenu(entityId);
        }
    }

    public static void sendRequestJournal() {
        if (instance != null) {
            com.qeapi.client.QuestJournalClient.onRequested();
            instance.sendRequestJournal();
        }
    }

    public static void sendDismissJournalQuest(java.util.UUID entityUuid, ResourceLocation dimension) {
        if (instance != null) {
            instance.sendDismissJournalQuest(entityUuid, dimension);
        }
    }

    public static void sendToggleFavoriteQuest(java.util.UUID entityUuid, ResourceLocation questId) {
        if (instance != null) {
            instance.sendToggleFavoriteQuest(entityUuid, questId);
        }
    }

    public static void sendToggleTrackQuest(java.util.UUID entityUuid, ResourceLocation questId) {
        if (instance != null) {
            instance.sendToggleTrackQuest(entityUuid, questId);
        }
    }

    public static void sendTeleportToJournalGiver(java.util.UUID entityUuid, ResourceLocation dimension) {
        if (instance != null) {
            instance.sendTeleportToJournalGiver(entityUuid, dimension);
        }
    }

    public static void sendChooseQuestLine(int entityId, ResourceLocation rootQuestId, String lineId) {
        if (instance != null) {
            instance.sendChooseQuestLine(entityId, rootQuestId, lineId);
        }
    }

    public static void sendClaimQuestLineRoot(int entityId, ResourceLocation rootQuestId) {
        if (instance != null) {
            instance.sendClaimQuestLineRoot(entityId, rootQuestId);
        }
    }

    public static void sendCancelQuestLine(int entityId, ResourceLocation rootQuestId, String lineId) {
        if (instance != null) {
            instance.sendCancelQuestLine(entityId, rootQuestId, lineId);
        }
    }

    public static void sendDismissQuestLineRoot(int entityId, ResourceLocation rootQuestId) {
        if (instance != null) {
            instance.sendDismissQuestLineRoot(entityId, rootQuestId);
        }
    }

    public interface PacketSender {
        void sendAcceptQuest(int entityId, ResourceLocation questId);
        void sendDismissQuest(int entityId);
        void sendClaimRewards(int entityId, List<List<Integer>> poolChoices,
                              List<Integer> rewardTargetSlots, List<List<Integer>> bringItemSlots,
                              List<List<Integer>> poolTargetSlots);
        void sendRequestQuestMenu(int entityId);
        void sendRequestMerchantMenu(int entityId);
        void sendCloseQuestMenu(int entityId);
        void sendRequestJournal();
        void sendDismissJournalQuest(java.util.UUID entityUuid, ResourceLocation dimension);
        void sendToggleFavoriteQuest(java.util.UUID entityUuid, ResourceLocation questId);
        void sendToggleTrackQuest(java.util.UUID entityUuid, ResourceLocation questId);
        void sendTeleportToJournalGiver(java.util.UUID entityUuid, ResourceLocation dimension);
        void sendChooseQuestLine(int entityId, ResourceLocation rootQuestId, String lineId);
        void sendClaimQuestLineRoot(int entityId, ResourceLocation rootQuestId);
        void sendCancelQuestLine(int entityId, ResourceLocation rootQuestId, String lineId);
        void sendDismissQuestLineRoot(int entityId, ResourceLocation rootQuestId);
    }
}
