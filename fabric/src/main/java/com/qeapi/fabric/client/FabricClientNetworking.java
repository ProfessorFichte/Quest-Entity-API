package com.qeapi.fabric.client;

import com.qeapi.QuestAPI;
import com.qeapi.client.ClientQuestCache;
import com.qeapi.network.ClientPacketSender;
import com.qeapi.network.packet.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Kept apart from FabricNetworking, a dedicated server can't load classes that touch screens.
public final class FabricClientNetworking {

    private FabricClientNetworking() {}

    public static void register() {
        QuestAPI.LOGGER.debug("Registering client-side Quest API packets");

        ClientPlayNetworking.registerGlobalReceiver(OpenQuestMenuPacket.TYPE, (packet, context) -> {
            context.client().execute(() -> {
                handleOpenQuestMenu(packet);
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(QuestProgressPacket.TYPE, (packet, context) -> {
            context.client().execute(() -> {
                handleQuestProgress(packet);
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(SyncEntityQuestsPacket.TYPE, (packet, context) -> {
            context.client().execute(() -> {
                handleSyncEntityQuests(packet);
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(SyncDeliveryTargetPacket.TYPE, (packet, context) -> {
            context.client().execute(() -> {
                handleSyncDeliveryTarget(packet);
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(JournalPacket.TYPE, (packet, context) -> {
            context.client().execute(() -> {
                handleJournal(packet);
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(com.qeapi.network.packet.TrackedQuestPacket.TYPE, (packet, context) ->
                context.client().execute(() -> com.qeapi.client.QuestTrackerClient.handle(packet.data())));

        ClientPlayNetworking.registerGlobalReceiver(com.qeapi.network.packet.CloseQuestScreenPacket.TYPE, (packet, context) ->
                context.client().execute(() -> com.qeapi.client.gui.QuestScreen.closeFor(packet.entityId())));

        ClientPlayNetworking.registerGlobalReceiver(com.qeapi.network.packet.SyncKillTargetsPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientQuestCache.setKillTargets(packet.targets())));


        ClientPacketSender.setInstance(new ClientPacketSender.PacketSender() {
            @Override
            public void sendAcceptQuest(int entityId, ResourceLocation questId) {
                ClientPlayNetworking.send(new AcceptQuestPacket(entityId, questId));
            }

            @Override
            public void sendDismissQuest(int entityId) {
                ClientPlayNetworking.send(new DismissQuestPacket(entityId));
            }

            @Override
            public void sendClaimRewards(int entityId, java.util.List<java.util.List<Integer>> poolChoices,
                                          java.util.List<Integer> rewardTargetSlots, java.util.List<java.util.List<Integer>> bringItemSlots,
                                          java.util.List<java.util.List<Integer>> poolTargetSlots) {
                ClientPlayNetworking.send(new ClaimRewardsPacket(entityId, poolChoices, rewardTargetSlots, bringItemSlots, poolTargetSlots));
            }

            @Override
            public void sendRequestQuestMenu(int entityId) {
                ClientPlayNetworking.send(new RequestQuestMenuPacket(entityId));
            }

            @Override
            public void sendRequestMerchantMenu(int entityId) {
                ClientPlayNetworking.send(new RequestMerchantMenuPacket(entityId));
            }

            @Override
            public void sendCloseQuestMenu(int entityId) {
                ClientPlayNetworking.send(new com.qeapi.network.packet.CloseQuestMenuPacket(entityId));
            }

            @Override
            public void sendRequestJournal() {
                ClientPlayNetworking.send(new RequestJournalPacket());
            }

            @Override
            public void sendDismissJournalQuest(UUID entityUuid, ResourceLocation dimension) {
                ClientPlayNetworking.send(new DismissJournalQuestPacket(entityUuid, dimension));
            }

            @Override
            public void sendToggleTrackQuest(UUID entityUuid, ResourceLocation questId) {
                ClientPlayNetworking.send(new com.qeapi.network.packet.ToggleTrackQuestPacket(entityUuid, questId));
            }

            @Override
            public void sendToggleFavoriteQuest(UUID entityUuid, ResourceLocation questId) {
                ClientPlayNetworking.send(new ToggleFavoriteQuestPacket(entityUuid, questId));
            }

            @Override
            public void sendTeleportToJournalGiver(UUID entityUuid, ResourceLocation dimension) {
                ClientPlayNetworking.send(new TeleportToJournalGiverPacket(entityUuid, dimension));
            }

            @Override
            public void sendChooseQuestLine(int entityId, ResourceLocation rootQuestId, String lineId) {
                ClientPlayNetworking.send(new ChooseQuestLinePacket(entityId, rootQuestId, lineId));
            }

            @Override
            public void sendClaimQuestLineRoot(int entityId, ResourceLocation rootQuestId) {
                ClientPlayNetworking.send(new ClaimQuestLineRootPacket(entityId, rootQuestId));
            }

            @Override
            public void sendCancelQuestLine(int entityId, ResourceLocation rootQuestId, String lineId) {
                ClientPlayNetworking.send(new CancelQuestLinePacket(entityId, rootQuestId, lineId));
            }

            @Override
            public void sendDismissQuestLineRoot(int entityId, ResourceLocation rootQuestId) {
                ClientPlayNetworking.send(new DismissQuestLineRootPacket(entityId, rootQuestId));
            }
        });
    }

    private static void handleOpenQuestMenu(OpenQuestMenuPacket packet) {
        QuestAPI.LOGGER.debug("Opening quest menu for entity {}", packet.entityId());

        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;

        net.minecraft.world.entity.Entity entity = minecraft.level.getEntity(packet.entityId());
        if (entity != null) {
            com.qeapi.client.ClientQuestCache.markEntityHasQuests(
                    entity.getUUID(),
                    packet.entityId(),
                    packet.questComponent()
            );
        }

        net.minecraft.network.chat.Component questGiverName = entity != null
                ? entity.getDisplayName()
                : net.minecraft.network.chat.Component.translatable("gui.quest_api.quest_screen.default_name");

        minecraft.setScreen(new com.qeapi.client.gui.QuestScreen(
                packet.entityId(),
                packet.availableQuests(),
                packet.questComponent(),
                minecraft.player.getUUID(),
                packet.activeLine(),
                packet.resolvedLines(),
                packet.claimedRoots(),
                packet.acceptedRoots(),
                packet.lockedQuests(),
                packet.notOfferedQuests(),
                packet.failedQuests(),
                packet.metRequirements(),
                questGiverName
        ));
    }

    private static void handleQuestProgress(QuestProgressPacket packet) {
        QuestAPI.LOGGER.debug("Received quest progress update for entity {}", packet.entityId());
    }

    private static void handleSyncEntityQuests(SyncEntityQuestsPacket packet) {
        QuestAPI.LOGGER.debug("Received entity quest sync for entity {} (UUID: {}), active={}, complete={}",
                packet.entityId(), packet.entityUuid(), packet.hasActiveQuest(), packet.isQuestComplete());

        ClientQuestCache.markEntityHasQuestsSimple(
                packet.entityUuid(),
                packet.entityId(),
                packet.hasActiveQuest(),
                packet.isQuestComplete(),
                packet.allQuestsCompleted(),
                packet.enraged()
        );
        ClientQuestCache.setOverworldText(packet.entityUuid(), packet.overworldAvailableText(), packet.overworldFinishedText());
        ClientQuestCache.setMarkerTextureOverride(packet.entityUuid(), packet.markerTextureOverride());
        ClientQuestCache.setMarkerHidden(packet.entityUuid(), packet.markerHidden());
    }

    private static void handleJournal(JournalPacket packet) {
        com.qeapi.client.QuestJournalClient.handle(packet.entries());
    }

    private static void handleSyncDeliveryTarget(SyncDeliveryTargetPacket packet) {
        if (!packet.active()) {
            ClientQuestCache.clearDeliveryTarget(packet.entityUuid());
            return;
        }

        net.minecraft.world.item.ItemStack stack;
        if (packet.questItem().isPresent()) {
            stack = packet.questItem().get().createStack(1);
        } else if (packet.itemId().isPresent()) {
            stack = new net.minecraft.world.item.ItemStack(
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.get(packet.itemId().get()));
        } else {
            stack = net.minecraft.world.item.ItemStack.EMPTY;
        }

        ClientQuestCache.setDeliveryTarget(packet.entityUuid(), stack);
    }

}
