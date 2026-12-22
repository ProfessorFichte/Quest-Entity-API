package com.qeapi.neoforge.network;

import com.qeapi.network.QuestServerNetworking;
import com.qeapi.QuestAPI;
import com.qeapi.network.packet.AcceptQuestPacket;
import com.qeapi.network.packet.CancelQuestLinePacket;
import com.qeapi.network.packet.ChooseQuestLinePacket;
import com.qeapi.network.packet.ClaimQuestLineRootPacket;
import com.qeapi.network.packet.ClaimRewardsPacket;
import com.qeapi.network.packet.DismissJournalQuestPacket;
import com.qeapi.network.packet.DismissQuestLineRootPacket;
import com.qeapi.network.packet.DismissQuestPacket;
import com.qeapi.network.packet.TeleportToJournalGiverPacket;
import com.qeapi.network.packet.ToggleFavoriteQuestPacket;
import com.qeapi.network.packet.OpenQuestMenuPacket;
import com.qeapi.network.packet.QuestProgressPacket;
import com.qeapi.network.packet.JournalPacket;
import com.qeapi.network.packet.RequestJournalPacket;
import com.qeapi.network.packet.RequestMerchantMenuPacket;
import com.qeapi.network.packet.RequestQuestMenuPacket;
import com.qeapi.network.packet.SyncEntityQuestsPacket;
import com.qeapi.quest.Quest;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;


// S2C handlers only forward to NeoForgeClientBridge, so no client classes load on a dedicated server.
public final class NeoForgeNetworking {

    private NeoForgeNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        QuestAPI.LOGGER.debug("Registering server-side Quest API packets");

        QuestServerNetworking.setSender(PacketDistributor::sendToPlayer);

        var registrar = event.registrar("1");

        registrar.playToClient(OpenQuestMenuPacket.TYPE, OpenQuestMenuPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    var h = NeoForgeClientBridge.get();
                    if (h != null) h.openQuestMenu(packet);
                }));

        registrar.playToClient(QuestProgressPacket.TYPE, QuestProgressPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    var h = NeoForgeClientBridge.get();
                    if (h != null) h.questProgress(packet);
                }));

        registrar.playToClient(SyncEntityQuestsPacket.TYPE, SyncEntityQuestsPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    var h = NeoForgeClientBridge.get();
                    if (h != null) h.syncEntityQuests(packet);
                }));

        registrar.playToClient(com.qeapi.network.packet.SyncDeliveryTargetPacket.TYPE,
                com.qeapi.network.packet.SyncDeliveryTargetPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    var h = NeoForgeClientBridge.get();
                    if (h != null) h.syncDeliveryTarget(packet);
                }));

        registrar.playToClient(JournalPacket.TYPE, JournalPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    var h = NeoForgeClientBridge.get();
                    if (h != null) h.journal(packet);
                }));

        registrar.playToClient(com.qeapi.network.packet.TrackedQuestPacket.TYPE, com.qeapi.network.packet.TrackedQuestPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    var h = NeoForgeClientBridge.get();
                    if (h != null) h.trackedQuest(packet);
                }));

        registrar.playToClient(com.qeapi.network.packet.CloseQuestScreenPacket.TYPE, com.qeapi.network.packet.CloseQuestScreenPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    var h = NeoForgeClientBridge.get();
                    if (h != null) h.closeQuestScreen(packet);
                }));

        registrar.playToClient(com.qeapi.network.packet.SyncKillTargetsPacket.TYPE, com.qeapi.network.packet.SyncKillTargetsPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    var h = NeoForgeClientBridge.get();
                    if (h != null) h.syncKillTargets(packet);
                }));

        registrar.playToServer(AcceptQuestPacket.TYPE, AcceptQuestPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    QuestServerNetworking.handleAcceptQuest((ServerPlayer) context.player(), packet);
                    com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
                }));

        registrar.playToServer(DismissQuestPacket.TYPE, DismissQuestPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    QuestServerNetworking.handleDismissQuest((ServerPlayer) context.player(), packet);
                    com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
                }));

        registrar.playToServer(ClaimRewardsPacket.TYPE, ClaimRewardsPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    QuestServerNetworking.handleClaimRewards((ServerPlayer) context.player(), packet);
                    com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
                }));

        registrar.playToServer(RequestQuestMenuPacket.TYPE, RequestQuestMenuPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    QuestServerNetworking.handleRequestQuestMenu((ServerPlayer) context.player(), packet);
                    com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
                }));

        registrar.playToServer(RequestMerchantMenuPacket.TYPE, RequestMerchantMenuPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> QuestServerNetworking.handleRequestMerchantMenu((ServerPlayer) context.player(), packet)));

        registrar.playToServer(com.qeapi.network.packet.CloseQuestMenuPacket.TYPE, com.qeapi.network.packet.CloseQuestMenuPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    com.qeapi.event.QuestGiverFocus.onMenuClosed((ServerPlayer) context.player(), packet.entityId());
                    com.qeapi.event.QuestMenuTracker.onMenuClosed((ServerPlayer) context.player(), packet.entityId());
                }));

        registrar.playToServer(RequestJournalPacket.TYPE, RequestJournalPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> QuestServerNetworking.handleRequestJournal((ServerPlayer) context.player())));

        registrar.playToServer(DismissJournalQuestPacket.TYPE, DismissJournalQuestPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> QuestServerNetworking.handleDismissJournalQuest((ServerPlayer) context.player(), packet)));

        registrar.playToServer(ToggleFavoriteQuestPacket.TYPE, ToggleFavoriteQuestPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> QuestServerNetworking.handleToggleFavoriteQuest((ServerPlayer) context.player(), packet)));

        registrar.playToServer(com.qeapi.network.packet.ToggleTrackQuestPacket.TYPE, com.qeapi.network.packet.ToggleTrackQuestPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> QuestServerNetworking.handleToggleTrackQuest((ServerPlayer) context.player(), packet)));

        registrar.playToServer(TeleportToJournalGiverPacket.TYPE, TeleportToJournalGiverPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> QuestServerNetworking.handleTeleportToJournalGiver((ServerPlayer) context.player(), packet)));

        registrar.playToServer(ChooseQuestLinePacket.TYPE, ChooseQuestLinePacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    QuestServerNetworking.handleChooseQuestLine((ServerPlayer) context.player(), packet);
                    com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
                }));

        registrar.playToServer(ClaimQuestLineRootPacket.TYPE, ClaimQuestLineRootPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    QuestServerNetworking.handleClaimQuestLineRoot((ServerPlayer) context.player(), packet);
                    com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
                }));

        registrar.playToServer(CancelQuestLinePacket.TYPE, CancelQuestLinePacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    QuestServerNetworking.handleCancelQuestLine((ServerPlayer) context.player(), packet);
                    com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
                }));

        registrar.playToServer(DismissQuestLineRootPacket.TYPE, DismissQuestLineRootPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    QuestServerNetworking.handleDismissQuestLineRoot((ServerPlayer) context.player(), packet);
                    com.qeapi.block.QuestBlockGiverAccess.flushPendingGiver();
                }));
    }
}
