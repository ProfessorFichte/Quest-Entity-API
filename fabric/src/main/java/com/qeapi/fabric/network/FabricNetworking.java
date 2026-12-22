package com.qeapi.fabric.network;

import com.qeapi.network.QuestServerNetworking;
import com.qeapi.QuestAPI;
import com.qeapi.network.packet.*;
import com.qeapi.quest.Quest;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;


public final class FabricNetworking {

    private FabricNetworking() {}

    public static void registerServer() {
        QuestServerNetworking.setSender(ServerPlayNetworking::send);

        QuestAPI.LOGGER.debug("Registering server-side Quest API packets");

        PayloadTypeRegistry.playS2C().register(OpenQuestMenuPacket.TYPE, OpenQuestMenuPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(QuestProgressPacket.TYPE, QuestProgressPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncEntityQuestsPacket.TYPE, SyncEntityQuestsPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncDeliveryTargetPacket.TYPE, SyncDeliveryTargetPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(JournalPacket.TYPE, JournalPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(com.qeapi.network.packet.TrackedQuestPacket.TYPE, com.qeapi.network.packet.TrackedQuestPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(com.qeapi.network.packet.CloseQuestScreenPacket.TYPE, com.qeapi.network.packet.CloseQuestScreenPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(com.qeapi.network.packet.SyncKillTargetsPacket.TYPE, com.qeapi.network.packet.SyncKillTargetsPacket.STREAM_CODEC);

        PayloadTypeRegistry.playC2S().register(AcceptQuestPacket.TYPE, AcceptQuestPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(DismissQuestPacket.TYPE, DismissQuestPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ClaimRewardsPacket.TYPE, ClaimRewardsPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(RequestQuestMenuPacket.TYPE, RequestQuestMenuPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(RequestMerchantMenuPacket.TYPE, RequestMerchantMenuPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(com.qeapi.network.packet.CloseQuestMenuPacket.TYPE, com.qeapi.network.packet.CloseQuestMenuPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(RequestJournalPacket.TYPE, RequestJournalPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(DismissJournalQuestPacket.TYPE, DismissJournalQuestPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ToggleFavoriteQuestPacket.TYPE, ToggleFavoriteQuestPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(com.qeapi.network.packet.ToggleTrackQuestPacket.TYPE, com.qeapi.network.packet.ToggleTrackQuestPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(TeleportToJournalGiverPacket.TYPE, TeleportToJournalGiverPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ChooseQuestLinePacket.TYPE, ChooseQuestLinePacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ClaimQuestLineRootPacket.TYPE, ClaimQuestLineRootPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(CancelQuestLinePacket.TYPE, CancelQuestLinePacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(DismissQuestLineRootPacket.TYPE, DismissQuestLineRootPacket.STREAM_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(AcceptQuestPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleAcceptQuest(context.player(), packet);
                com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(DismissQuestPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleDismissQuest(context.player(), packet);
                com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ClaimRewardsPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleClaimRewards(context.player(), packet);
                com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(RequestQuestMenuPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleRequestQuestMenu(context.player(), packet);
                com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(RequestMerchantMenuPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleRequestMerchantMenu(context.player(), packet);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(com.qeapi.network.packet.CloseQuestMenuPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                com.qeapi.event.QuestGiverFocus.onMenuClosed(context.player(), packet.entityId());
                com.qeapi.event.QuestMenuTracker.onMenuClosed(context.player(), packet.entityId());
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(RequestJournalPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleRequestJournal(context.player());
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(DismissJournalQuestPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleDismissJournalQuest(context.player(), packet);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ToggleFavoriteQuestPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleToggleFavoriteQuest(context.player(), packet);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(com.qeapi.network.packet.ToggleTrackQuestPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleToggleTrackQuest(context.player(), packet);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(TeleportToJournalGiverPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleTeleportToJournalGiver(context.player(), packet);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ChooseQuestLinePacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleChooseQuestLine(context.player(), packet);
                com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ClaimQuestLineRootPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleClaimQuestLineRoot(context.player(), packet);
                com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(CancelQuestLinePacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleCancelQuestLine(context.player(), packet);
                com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(DismissQuestLineRootPacket.TYPE, (packet, context) -> {
            context.server().execute(() -> {
                QuestServerNetworking.handleDismissQuestLineRoot(context.player(), packet);
                com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
            });
        });
    }
}
