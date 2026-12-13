package com.qeapi.fabric;

import com.qeapi.QuestAPI;
import com.qeapi.advancement.QuestCompleteTrigger;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.block.QuestBlockEntities;
import com.qeapi.command.QuestCommands;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.event.QuestServerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import com.qeapi.fabric.network.FabricNetworking;
import com.qeapi.item.QuestItems;
import com.qeapi.loot.ConditionalDropLootSupport;
import com.qeapi.registry.QEDataComponents;
import com.qeapi.quest.Quest;
import com.qeapi.quest.task.ConditionalDropTask;
import net.minecraft.advancements.CriteriaTriggers;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.packs.PackType;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.*;

public final class QuestAPIFabric implements ModInitializer {

    public static final AttachmentType<EntityQuestComponent> ENTITY_QUEST_ATTACHMENT =
            AttachmentRegistry.<EntityQuestComponent>builder()
                    .persistent(EntityQuestComponent.CODEC)
                    .buildAndRegister(QuestAPI.id("entity_quests"));

    public static final AttachmentType<PlayerQuestData> PLAYER_QUEST_ATTACHMENT =
            AttachmentRegistry.<PlayerQuestData>builder()
                    .persistent(PlayerQuestData.CODEC)
                    .copyOnDeath()
                    .buildAndRegister(QuestAPI.id("player_quests"));

    @Override
    public void onInitialize() {
        QuestAPI.init();
        init();
    }

    public static void init() {
        QuestAPI.LOGGER.debug("Initializing Fabric-specific Quest API components");

        net.minecraft.core.Registry.register(BuiltInRegistries.ITEM, QuestItems.QUEST_ITEM_ID, QuestItems.createQuestItem());
        QuestBlockEntities.QUEST_BLOCK_ENTITY = new net.minecraft.world.level.block.entity.BlockEntityType<>(
                com.qeapi.block.QuestBlockEntity::new, QuestBlockEntities.VALID_BLOCKS, null) {
            @Override
            public boolean isValid(net.minecraft.world.level.block.state.BlockState state) {
                return QuestBlockEntities.isValid(state);
            }
        };
        net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
                QuestAPI.id("quest_block_entity"), QuestBlockEntities.QUEST_BLOCK_ENTITY);
        net.minecraft.core.Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                QEDataComponents.QUEST_POOL_ID, QEDataComponents.QUEST_POOL);

        CriteriaTriggers.register(QuestCompleteTrigger.ID.toString(), QuestCompleteTrigger.INSTANCE);

        if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
            net.minecraft.core.Registry.register(BuiltInRegistries.ENTITY_TYPE, com.qeapi.testing.TestQuestGiver.ID,
                    com.qeapi.testing.TestQuestGiver.createType());
            net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(
                    com.qeapi.testing.TestQuestGiver.TYPE, net.minecraft.world.entity.npc.Villager.createAttributes());
            net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK, com.qeapi.testing.TestQuestBlock.ID,
                    com.qeapi.testing.TestQuestBlock.createBlock());
            net.minecraft.core.Registry.register(BuiltInRegistries.ITEM, com.qeapi.testing.TestQuestBlock.ID,
                    com.qeapi.testing.TestQuestBlock.createItem());
        }
        QuestAPI.LOGGER.debug("Registered advancement trigger: {}", QuestCompleteTrigger.ID);

        initQuestEntityAccess();
        registerDataLoader();
        registerCommands();
        registerEventHandlers();
        registerNetworking();
    }

    private static void initQuestEntityAccess() {
        QuestEntityAccess.init(
                entity -> entity.getAttached(ENTITY_QUEST_ATTACHMENT),
                (entity, component) -> entity.setAttached(ENTITY_QUEST_ATTACHMENT, component),
                player -> player.getAttachedOrCreate(PLAYER_QUEST_ATTACHMENT, PlayerQuestData::new),
                (player, data) -> player.setAttached(PLAYER_QUEST_ATTACHMENT, data)
        );
    }

    private static void registerDataLoader() {
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(new FabricQuestLoader());
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(new FabricEntityQuestTagLoader());
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(new FabricEntityQuestAssignmentLoader());
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(new FabricBlockQuestAssignmentLoader());
    }

    private static void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            QuestCommands.register(dispatcher);
            QuestAPI.LOGGER.debug("Registered Quest API commands");
        });
    }

    private static void registerEventHandlers() {
        QuestServerEvents.init();

        ServerTickEvents.END_SERVER_TICK.register(QuestServerEvents::onServerTick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> QuestServerEvents.onServerStopping());

        LootTableEvents.MODIFY.register((key, tableBuilder, source) ->
                tableBuilder.withPool(ConditionalDropLootSupport.buildPoolBuilder(key.location())));

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                QuestServerEvents.onPlayerJoin(handler.getPlayer()));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                QuestServerEvents.onPlayerDisconnect(handler.getPlayer().getUUID()));

        ServerLivingEntityEvents.AFTER_DEATH.register(QuestServerEvents::onLivingDeath);

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!QuestServerEvents.onEntityLoad(entity)) entity.discard();
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            QuestServerEvents.onAttackEntity(player, entity);
            return InteractionResult.PASS;
        });

        // deliveries first, a villager waiting for one can have quests of its own
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) ->
                QuestServerEvents.onDeliverItemInteract(player, hand, entity));

        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) ->
                QuestServerEvents.onEntityInteract(player, hand, entity));

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) ->
                QuestServerEvents.onUseBlock(player, hand, world, hitResult.getBlockPos()));
    }

    private static void registerNetworking() {
        FabricNetworking.registerServer();
    }
}
