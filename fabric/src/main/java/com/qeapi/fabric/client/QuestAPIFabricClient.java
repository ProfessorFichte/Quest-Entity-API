package com.qeapi.fabric.client;

import com.qeapi.QuestAPI;
import com.qeapi.block.QuestBlockEntities;
import com.qeapi.client.ClientQuestCache;
import com.qeapi.client.QuestAPIClient;
import com.qeapi.client.QuestKeybinds;
import com.qeapi.client.render.QuestBlockEntityRenderer;
import com.qeapi.client.render.QuestMarkerRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;

public final class QuestAPIFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        QuestAPIClient.init();
        init();
    }

    public static void init() {
        QuestAPI.LOGGER.debug("Initializing Fabric client for Quest API");

        com.qeapi.config.QuestAPIVisualConfig.register();

        registerRenderLayers();
        registerPacketHandlers();
        registerClientEvents();
        registerKeybinds();
        registerBlockEntityRenderer();
        registerQuestItemModels();
        com.qeapi.client.QuestHubEntry.register();
        com.qeapi.client.QuestHudSource.register();
    }

    private static void registerQuestItemModels() {
        net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin.register(
                (resourceManager, executor) -> java.util.concurrent.CompletableFuture.supplyAsync(
                        () -> com.qeapi.client.QuestItemModels.discover(resourceManager), executor),
                (models, context) -> context.addModels(models));
        com.qeapi.client.QuestItemModels.setBakedLookup(id ->
                net.minecraft.client.Minecraft.getInstance().getModelManager().getModel(id));
    }

    private static void registerBlockEntityRenderer() {
        BlockEntityRendererRegistry.register(QuestBlockEntities.QUEST_BLOCK_ENTITY, QuestBlockEntityRenderer::new);
        registerTestEntityRenderer();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerTestEntityRenderer() {
        if (com.qeapi.testing.TestQuestGiver.TYPE != null) {
            EntityRendererRegistry.register(com.qeapi.testing.TestQuestGiver.TYPE,
                    (net.minecraft.client.renderer.entity.EntityRendererProvider) net.minecraft.client.renderer.entity.VillagerRenderer::new);
        }
    }

    private static void registerKeybinds() {
        KeyBindingHelper.registerKeyBinding(QuestKeybinds.OPEN_ACTIVE_QUESTS);
        ClientTickEvents.END_CLIENT_TICK.register(client -> QuestKeybinds.tick());
    }

    private static void registerRenderLayers() {
        // markers render via LivingEntityRendererMixin; this registration only exists so the callback fires and the entity type initializes
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
        });
    }

    private static void registerPacketHandlers() {
        FabricClientNetworking.register();
    }

    private static void registerClientEvents() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            QuestAPI.LOGGER.debug("Clearing client quest cache on disconnect");
            ClientQuestCache.clear();
            com.qeapi.client.QuestJournalClient.reset();
            com.qeapi.client.QuestTrackerClient.reset();
        });
    }
}
