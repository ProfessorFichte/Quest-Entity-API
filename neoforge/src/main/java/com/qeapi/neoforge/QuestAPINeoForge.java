package com.qeapi.neoforge;

import com.qeapi.QuestAPI;
import com.qeapi.advancement.QuestCompleteTrigger;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.block.QuestBlockEntities;
import com.qeapi.block.QuestBlockEntity;
import com.qeapi.command.QuestCommands;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.BlockQuestAssignmentLoader;
import com.qeapi.data.EntityQuestAssignmentLoader;
import com.qeapi.data.EntityQuestTagLoader;
import com.qeapi.data.QuestLoader;
import com.qeapi.item.QuestItems;
import com.qeapi.loot.ConditionalDropLootSupport;
import com.qeapi.mixin.LootTableAccessor;
import com.qeapi.event.QuestServerEvents;
import com.qeapi.neoforge.network.NeoForgeNetworking;
import com.qeapi.registry.QEDataComponents;
import com.qeapi.quest.Quest;
import com.qeapi.quest.task.ConditionalDropTask;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.loot.LootPool;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;

// Entity quest checks use getExistingData(...).orElse(null), the player attachment has a default and uses getData(...).
@Mod(QuestAPI.MOD_ID)
public final class QuestAPINeoForge {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, QuestAPI.MOD_ID);

    private static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, QuestAPI.MOD_ID);

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, QuestAPI.MOD_ID);

    private static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, QuestAPI.MOD_ID);

    public static final DeferredHolder<Item, Item> QUEST_ITEM =
            ITEMS.register(QuestItems.QUEST_ITEM_ID.getPath(), QuestItems::createQuestItem);

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, QuestAPI.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<QuestBlockEntity>> QUEST_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register("quest_block_entity", () -> {
                QuestBlockEntities.QUEST_BLOCK_ENTITY = new BlockEntityType<>(
                        QuestBlockEntity::new, QuestBlockEntities.VALID_BLOCKS, null) {
                    @Override
                    public boolean isValid(net.minecraft.world.level.block.state.BlockState state) {
                        return QuestBlockEntities.isValid(state);
                    }
                };
                return QuestBlockEntities.QUEST_BLOCK_ENTITY;
            });

    public static final DeferredRegister<CriterionTrigger<?>> TRIGGER_TYPES =
            DeferredRegister.create(Registries.TRIGGER_TYPE, QuestAPI.MOD_ID);

    public static final DeferredHolder<CriterionTrigger<?>, QuestCompleteTrigger> QUEST_COMPLETE_TRIGGER =
            TRIGGER_TYPES.register(QuestCompleteTrigger.ID.getPath(), () -> QuestCompleteTrigger.INSTANCE);

    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, QuestAPI.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> QUEST_POOL_COMPONENT =
            DATA_COMPONENTS.register(QEDataComponents.QUEST_POOL_ID.getPath(), () -> QEDataComponents.QUEST_POOL);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<EntityQuestComponent>> ENTITY_QUEST_ATTACHMENT =
            ATTACHMENT_TYPES.register("entity_quests",
                    () -> AttachmentType.<EntityQuestComponent>builder(holder -> null)
                            .serialize(EntityQuestComponent.CODEC)
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerQuestData>> PLAYER_QUEST_ATTACHMENT =
            ATTACHMENT_TYPES.register("player_quests",
                    () -> AttachmentType.builder(() -> new PlayerQuestData())
                            .serialize(PlayerQuestData.CODEC)
                            .copyOnDeath()
                            .build());

    public QuestAPINeoForge(IEventBus modEventBus) {
        QuestAPI.init();
        init(modEventBus);
    }

    public static void init(IEventBus modEventBus) {
        QuestAPI.LOGGER.debug("Initializing NeoForge-specific Quest API components");

        ATTACHMENT_TYPES.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        DATA_COMPONENTS.register(modEventBus);
        TRIGGER_TYPES.register(modEventBus);

        if (!net.neoforged.fml.loading.FMLEnvironment.production) {
            ENTITY_TYPES.register(com.qeapi.testing.TestQuestGiver.ID.getPath(), com.qeapi.testing.TestQuestGiver::createType);
            ENTITY_TYPES.register(modEventBus);
            BLOCKS.register(com.qeapi.testing.TestQuestBlock.ID.getPath(), com.qeapi.testing.TestQuestBlock::createBlock);
            BLOCKS.register(modEventBus);
            ITEMS.register(com.qeapi.testing.TestQuestBlock.ID.getPath(), com.qeapi.testing.TestQuestBlock::createItem);
            modEventBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) ->
                    event.put(com.qeapi.testing.TestQuestGiver.TYPE, net.minecraft.world.entity.npc.Villager.createAttributes().build()));
        }

        QuestAPI.LOGGER.debug("Registered advancement trigger: {}", QuestCompleteTrigger.ID);

        initQuestEntityAccess();

        modEventBus.addListener(NeoForgeNetworking::registerPayloadHandlers);
        modEventBus.addListener(QuestAPINeoForge::onGatherData);
        if (com.qeapi.testing.TestPacks.isEnabled()) {
            modEventBus.addListener((net.neoforged.neoforge.event.AddPackFindersEvent event) -> {
                if (event.getPackType() == net.minecraft.server.packs.PackType.SERVER_DATA) {
                    event.addRepositorySource(com.qeapi.testing.TestPacks::load);
                }
            });
        }

        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onServerTick);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onAttackEntity);
        // deliveries first, a villager waiting for one can have quests of its own
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onDeliverItemInteract);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onPlayerInteract);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onGrindstoneInteract);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onServerStopping);
        NeoForge.EVENT_BUS.addListener(QuestAPINeoForge::onLootTableLoad);

        QuestServerEvents.init();
    }

    private static void initQuestEntityAccess() {
        QuestEntityAccess.init(
                entity -> entity.getExistingData(ENTITY_QUEST_ATTACHMENT).orElse(null),
                (entity, component) -> entity.setData(ENTITY_QUEST_ATTACHMENT, component),
                player -> player.getData(PLAYER_QUEST_ATTACHMENT),
                (player, data) -> player.setData(PLAYER_QUEST_ATTACHMENT, data)
        );
    }

    private static void onAddReloadListeners(AddReloadListenerEvent event) {
        // order matters: quests, then tags (validate pool existence), then assignments (validate quests+tags)
        event.addListener(new QuestLoader());
        event.addListener(new EntityQuestTagLoader());
        event.addListener(new EntityQuestAssignmentLoader());
        event.addListener(new BlockQuestAssignmentLoader());
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        QuestCommands.register(event.getDispatcher());
        QuestAPI.LOGGER.debug("Registered Quest API commands");
    }

    private static void onGatherData(GatherDataEvent event) {
        event.getGenerator().addProvider(event.includeServer(),
                (net.minecraft.data.DataProvider.Factory<com.qeapi.datagen.ExampleQuestProvider>) com.qeapi.datagen.ExampleQuestProvider::new);
        event.getGenerator().addProvider(event.includeClient(),
                (net.minecraft.data.DataProvider.Factory<com.qeapi.datagen.LangProvider>) output ->
                        new com.qeapi.datagen.LangProvider(output, "quest_api", new com.qeapi.datagen.ExampleQuestProvider(output)));
        event.getGenerator().addProvider(event.includeClient(),
                (net.minecraft.data.DataProvider.Factory<com.qeapi.datagen.QuestItemModelProvider>) output ->
                        new com.qeapi.datagen.QuestItemModelProvider(output, "quest_api", new com.qeapi.datagen.ExampleQuestProvider(output)));
    }

    private static void onServerStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        QuestServerEvents.onServerStopping();
    }

    // LootTableLoadEvent hands out the built LootTable (Fabric's MODIFY gives a Builder), so the pool is added via LootTableAccessor.
    private static void onLootTableLoad(LootTableLoadEvent event) {
        LootPool pool = ConditionalDropLootSupport.buildPoolBuilder(event.getName()).build();
        LootTableAccessor accessor = (LootTableAccessor) (Object) event.getTable();
        List<LootPool> pools = new ArrayList<>(accessor.quest_api$getPools());
        pools.add(pool);
        accessor.quest_api$setPools(List.copyOf(pools));
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        QuestServerEvents.onServerTick(event.getServer());
    }

    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            QuestServerEvents.onPlayerJoin(player);
        }
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        QuestServerEvents.onPlayerDisconnect(event.getEntity().getUUID());
    }

    private static void onEntityJoinLevel(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && !QuestServerEvents.onEntityLoad(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    private static void onLivingDeath(LivingDeathEvent event) {
        QuestServerEvents.onLivingDeath(event.getEntity(), event.getSource());
    }

    private static void onAttackEntity(AttackEntityEvent event) {
        QuestServerEvents.onAttackEntity(event.getEntity(), event.getTarget());
    }

    private static void onPlayerInteract(PlayerInteractEvent.EntityInteract event) {
        cancelOnSuccess(event, QuestServerEvents.onEntityInteract(event.getEntity(), event.getHand(), event.getTarget()));
    }

    private static void onDeliverItemInteract(PlayerInteractEvent.EntityInteract event) {
        cancelOnSuccess(event, QuestServerEvents.onDeliverItemInteract(event.getEntity(), event.getHand(), event.getTarget()));
    }

    private static void onGrindstoneInteract(PlayerInteractEvent.RightClickBlock event) {
        InteractionResult result = QuestServerEvents.onUseBlock(event.getEntity(), event.getHand(), event.getLevel(), event.getPos());
        if (result == InteractionResult.SUCCESS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    private static void cancelOnSuccess(PlayerInteractEvent.EntityInteract event, InteractionResult result) {
        if (result == InteractionResult.SUCCESS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }
}
