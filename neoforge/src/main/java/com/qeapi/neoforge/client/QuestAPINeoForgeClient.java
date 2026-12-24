package com.qeapi.neoforge.client;

import com.qeapi.QuestAPI;
import com.qeapi.block.QuestBlockEntities;
import com.qeapi.client.ClientQuestCache;
import com.qeapi.client.QuestKeybinds;
import com.qeapi.client.gui.widget.ShadowlessEditBox;
import com.qeapi.client.render.QuestBlockEntityRenderer;
import com.qeapi.network.ClientPacketSender;
import com.qeapi.network.packet.AcceptQuestPacket;
import com.qeapi.network.packet.JournalPacket;
import com.qeapi.network.packet.CancelQuestLinePacket;
import com.qeapi.network.packet.ChooseQuestLinePacket;
import com.qeapi.network.packet.ClaimQuestLineRootPacket;
import com.qeapi.network.packet.ClaimRewardsPacket;
import com.qeapi.network.packet.DismissQuestLineRootPacket;
import com.qeapi.network.packet.DismissQuestPacket;
import com.qeapi.network.packet.OpenQuestMenuPacket;
import com.qeapi.network.packet.QuestProgressPacket;
import com.qeapi.network.packet.RequestJournalPacket;
import com.qeapi.network.packet.RequestMerchantMenuPacket;
import com.qeapi.network.packet.RequestQuestMenuPacket;
import com.qeapi.network.packet.SyncEntityQuestsPacket;
import com.qeapi.network.packet.SyncDeliveryTargetPacket;
import com.qeapi.config.QuestAPIVisualConfig;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(value = QuestAPI.MOD_ID, dist = Dist.CLIENT)
public final class QuestAPINeoForgeClient {

    public QuestAPINeoForgeClient(IEventBus modEventBus) {
        QuestAPI.LOGGER.debug("Initializing NeoForge client for Quest API");
        QuestAPIVisualConfig.register();

        ClientPacketSender.setInstance(new ClientPacketSender.PacketSender() {
            @Override
            public void sendAcceptQuest(int entityId, net.minecraft.resources.ResourceLocation questId) {
                PacketDistributor.sendToServer(new AcceptQuestPacket(entityId, questId));
            }

            @Override
            public void sendDismissQuest(int entityId) {
                PacketDistributor.sendToServer(new DismissQuestPacket(entityId));
            }

            @Override
            public void sendClaimRewards(int entityId, java.util.List<java.util.List<Integer>> poolChoices,
                                          java.util.List<Integer> rewardTargetSlots, java.util.List<java.util.List<Integer>> bringItemSlots,
                                          java.util.List<java.util.List<Integer>> poolTargetSlots) {
                PacketDistributor.sendToServer(new ClaimRewardsPacket(entityId, poolChoices, rewardTargetSlots, bringItemSlots, poolTargetSlots));
            }

            @Override
            public void sendRequestQuestMenu(int entityId) {
                PacketDistributor.sendToServer(new RequestQuestMenuPacket(entityId));
            }

            @Override
            public void sendRequestMerchantMenu(int entityId) {
                PacketDistributor.sendToServer(new RequestMerchantMenuPacket(entityId));
            }

            @Override
            public void sendCloseQuestMenu(int entityId) {
                PacketDistributor.sendToServer(new com.qeapi.network.packet.CloseQuestMenuPacket(entityId));
            }

            @Override
            public void sendRequestJournal() {
                PacketDistributor.sendToServer(new RequestJournalPacket());
            }

            @Override
            public void sendDismissJournalQuest(java.util.UUID entityUuid, net.minecraft.resources.ResourceLocation dimension) {
                PacketDistributor.sendToServer(new com.qeapi.network.packet.DismissJournalQuestPacket(entityUuid, dimension));
            }

            @Override
            public void sendToggleTrackQuest(java.util.UUID entityUuid, net.minecraft.resources.ResourceLocation questId) {
                PacketDistributor.sendToServer(new com.qeapi.network.packet.ToggleTrackQuestPacket(entityUuid, questId));
            }

            @Override
            public void sendToggleFavoriteQuest(java.util.UUID entityUuid, net.minecraft.resources.ResourceLocation questId) {
                PacketDistributor.sendToServer(new com.qeapi.network.packet.ToggleFavoriteQuestPacket(entityUuid, questId));
            }

            @Override
            public void sendTeleportToJournalGiver(java.util.UUID entityUuid, net.minecraft.resources.ResourceLocation dimension) {
                PacketDistributor.sendToServer(new com.qeapi.network.packet.TeleportToJournalGiverPacket(entityUuid, dimension));
            }

            @Override
            public void sendChooseQuestLine(int entityId, net.minecraft.resources.ResourceLocation rootQuestId, String lineId) {
                PacketDistributor.sendToServer(new ChooseQuestLinePacket(entityId, rootQuestId, lineId));
            }

            @Override
            public void sendClaimQuestLineRoot(int entityId, net.minecraft.resources.ResourceLocation rootQuestId) {
                PacketDistributor.sendToServer(new ClaimQuestLineRootPacket(entityId, rootQuestId));
            }

            @Override
            public void sendCancelQuestLine(int entityId, net.minecraft.resources.ResourceLocation rootQuestId, String lineId) {
                PacketDistributor.sendToServer(new CancelQuestLinePacket(entityId, rootQuestId, lineId));
            }

            @Override
            public void sendDismissQuestLineRoot(int entityId, net.minecraft.resources.ResourceLocation rootQuestId) {
                PacketDistributor.sendToServer(new DismissQuestLineRootPacket(entityId, rootQuestId));
            }
        });

        com.qeapi.neoforge.network.NeoForgeClientBridge.setHandler(new com.qeapi.neoforge.network.NeoForgeClientBridge.Handler() {
            @Override public void openQuestMenu(OpenQuestMenuPacket packet) { handleOpenQuestMenu(packet); }
            @Override public void questProgress(QuestProgressPacket packet) { handleQuestProgress(packet); }
            @Override public void syncEntityQuests(SyncEntityQuestsPacket packet) { handleSyncEntityQuests(packet); }
            @Override public void syncDeliveryTarget(SyncDeliveryTargetPacket packet) { handleSyncDeliveryTarget(packet); }
            @Override public void journal(JournalPacket packet) { handleJournal(packet); }
            @Override public void trackedQuest(com.qeapi.network.packet.TrackedQuestPacket packet) { com.qeapi.client.QuestTrackerClient.handle(packet.data()); }
            @Override public void closeQuestScreen(com.qeapi.network.packet.CloseQuestScreenPacket packet) { com.qeapi.client.gui.QuestScreen.closeFor(packet.entityId()); }
            @Override public void syncKillTargets(com.qeapi.network.packet.SyncKillTargetsPacket packet) { ClientQuestCache.setKillTargets(packet.targets()); }
        });
        modEventBus.addListener(this::registerKeyMappings);
        modEventBus.addListener(this::registerRenderers);
        com.qeapi.client.QuestHubEntry.register();
        com.qeapi.client.QuestHudSource.register();
        modEventBus.addListener((net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) -> {
            for (var id : com.qeapi.client.QuestItemModels.discover(net.minecraft.client.Minecraft.getInstance().getResourceManager())) {
                event.register(net.minecraft.client.resources.model.ModelResourceLocation.standalone(id));
            }
        });
        com.qeapi.client.QuestItemModels.setBakedLookup(id -> net.minecraft.client.Minecraft.getInstance().getModelManager()
                .getModel(net.minecraft.client.resources.model.ModelResourceLocation.standalone(id)));

        ModLoadingContext.get().registerExtensionPoint(IConfigScreenFactory.class,
                () -> (modContainer, parent) -> new com.qeapi.client.gui.ConfigChoiceScreen(parent));

        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            QuestAPI.LOGGER.debug("Clearing client quest cache on disconnect");
            ClientQuestCache.clear();
            com.qeapi.client.QuestJournalClient.reset();
            com.qeapi.client.QuestTrackerClient.reset();
        });

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> QuestKeybinds.tick());

        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) -> event.getListenersList().forEach(listener -> {
            if (listener instanceof ShadowlessEditBox editBox) editBox.setTextShadow(false);
        }));
    }

    private void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(QuestKeybinds.OPEN_ACTIVE_QUESTS);
    }

    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(QuestBlockEntities.QUEST_BLOCK_ENTITY, QuestBlockEntityRenderer::new);
        registerTestEntityRenderer(event);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerTestEntityRenderer(EntityRenderersEvent.RegisterRenderers event) {
        if (com.qeapi.testing.TestQuestGiver.TYPE != null) {
            event.registerEntityRenderer(com.qeapi.testing.TestQuestGiver.TYPE,
                    (net.minecraft.client.renderer.entity.EntityRendererProvider) net.minecraft.client.renderer.entity.VillagerRenderer::new);
        }
    }

    private static void handleOpenQuestMenu(OpenQuestMenuPacket packet) {
        QuestAPI.LOGGER.debug("Opening quest menu for entity {}", packet.entityId());

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;

        net.minecraft.world.entity.Entity entity = minecraft.level.getEntity(packet.entityId());
        if (entity != null) {
            ClientQuestCache.markEntityHasQuests(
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
