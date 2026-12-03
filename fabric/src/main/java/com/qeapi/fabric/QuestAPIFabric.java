package com.qeapi.fabric;

import com.qeapi.QuestAPI;
import com.qeapi.advancement.QuestCompleteTrigger;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.block.QuestBlockEntities;
import com.qeapi.command.QuestCommands;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.ChunkAssignmentTracker;
import com.qeapi.data.EntityQuestAssignment;
import com.qeapi.data.EntityQuestAssignmentManager;
import com.qeapi.data.QuestManager;
import com.qeapi.event.QuestEventHandler;
import com.qeapi.fabric.network.FabricNetworking;
import com.qeapi.item.QuestItems;
import com.qeapi.loot.ConditionalDropLootSupport;
import com.qeapi.registry.QEDataComponents;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestPool;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.task.BringItemTask;
import com.qeapi.quest.task.ConditionalDropTask;
import com.qeapi.quest.task.EntityKillTask;
import com.qeapi.quest.task.QuestTask;
import com.qeapi.util.OverworldMessageResolver;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;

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
                com.qeapi.block.QuestBlockEntity::new, QuestBlockEntities.VALID_BLOCKS, null);
        net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
                QuestAPI.id("quest_block_entity"), QuestBlockEntities.QUEST_BLOCK_ENTITY);
        net.minecraft.core.Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                QEDataComponents.QUEST_POOL_ID, QEDataComponents.QUEST_POOL);

        CriteriaTriggers.register(QuestCompleteTrigger.ID.toString(), QuestCompleteTrigger.INSTANCE);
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
        QuestEntityAccess.initNearbyResyncTrigger(QuestAPIFabric::forceResyncForNearbyPlayers);
        QuestEntityAccess.initAvailableQuestsResolver(FabricNetworking::getAvailableQuestsForPlayer);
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

    // entities each player has already received a sync packet for
    private static final Map<UUID, Set<UUID>> SYNCED_ENTITIES_PER_PLAYER = new HashMap<>();

    // same "sync once while nearby" shape as SYNCED_ENTITIES_PER_PLAYER, keyed by the resolved delivery target's UUID instead of a quest giver's
    private static final Map<UUID, Set<UUID>> SYNCED_DELIVERY_TARGETS_PER_PLAYER = new HashMap<>();

    // call after an entity's quest data changes externally (e.g. villager job conversion), so it re-syncs next tick instead of staying stale
    public static void forceResyncForNearbyPlayers(Entity entity) {
        if (entity.level().isClientSide()) {
            return;
        }

        UUID entityUuid = entity.getUUID();

        if (entity.level() instanceof ServerLevel serverLevel) {
            AABB searchBox = entity.getBoundingBox().inflate(com.qeapi.config.QuestAPIFunctionalConfig.get().entity_sync_radius);
            List<ServerPlayer> nearbyPlayers = serverLevel.getEntitiesOfClass(ServerPlayer.class, searchBox);

            for (ServerPlayer player : nearbyPlayers) {
                UUID playerId = player.getUUID();
                Set<UUID> syncedEntities = SYNCED_ENTITIES_PER_PLAYER.get(playerId);
                if (syncedEntities != null) {
                    syncedEntities.remove(entityUuid);
                    QuestAPI.LOGGER.debug("Marked entity {} for re-sync to player {}",
                            entityUuid, player.getName().getString());
                }
            }
        }
    }

    private static void registerEventHandlers() {
        // see QuestEventHandler.progressSyncHandler for why this exists
        QuestEventHandler.setProgressSyncHandler((player, entityUuid) -> {
            Set<UUID> synced = SYNCED_ENTITIES_PER_PLAYER.get(player.getUUID());
            if (synced != null) {
                synced.remove(entityUuid);
            }
        });

        QuestEventHandler.setDeliveryClearedHandler((player, target) ->
                FabricNetworking.sendSyncDeliveryTarget(player, target.getId(), target.getUUID(), false,
                        java.util.Optional.empty(), java.util.Optional.empty()));

        QuestEventHandler.setHudMessageHandler(FabricNetworking::sendHudMessage);

        if (com.qeapi.compat.SpellEngineCompat.isLoaded()) {
            com.qeapi.compat.SpellEngineCompat.registerCastListener();
            QuestAPI.LOGGER.debug("Spell Engine detected - registered spell cast listener for quest tasks");
        }

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return; // once a second is enough

            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                checkNearbyQuestEntities(player);
                checkDeliveryTargets(player);
            }
            com.qeapi.event.QuestWorldTicker.tickSecond(server);
        });

        // structure-distance cache is keyed by chunk coords only, not world seed - clear it on stop so a later world in the same JVM can't reuse stale positions
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            com.qeapi.util.StructureDistanceUtil.clearCache();
            com.qeapi.event.QuestWorldTicker.reset();
        });

        // a no-op for tables no ConditionalDropTask targets - see ConditionalDropLootSupport for why matching happens at roll time, not here
        LootTableEvents.MODIFY.register((key, tableBuilder, source) ->
                tableBuilder.withPool(ConditionalDropLootSupport.buildPoolBuilder(key.location())));

        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> {
                    UUID playerUuid = handler.getPlayer().getUUID();
                    SYNCED_ENTITIES_PER_PLAYER.remove(playerUuid);
                    SYNCED_DELIVERY_TARGETS_PER_PLAYER.remove(playerUuid);
                    if (com.qeapi.compat.SpellEngineCompat.isLoaded()) com.qeapi.compat.SpellEngineCompat.forgetPlayer(playerUuid);
                }
        );

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            String damageType = damageSource.typeHolder().unwrapKey()
                    .map(key -> key.location().toString())
                    .orElse("unknown");
            QuestAPI.LOGGER.debug("Entity {} died from damage type: {}, attacker: {}, direct: {}",
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    damageType,
                    damageSource.getEntity() != null ? damageSource.getEntity().getName().getString() : "none",
                    damageSource.getDirectEntity() != null ? damageSource.getDirectEntity().getName().getString() : "none");

            EntityQuestComponent questComponent = entity.getAttached(ENTITY_QUEST_ATTACHMENT);
            if (questComponent != null && !questComponent.isNoQuestMarker()) {
                handleQuestEntityDeath(entity, questComponent);
            }

            com.qeapi.event.QuestEventHandler.onDeliveryTargetDied(entity);

            Entity attacker = damageSource.getEntity();
            if (attacker == null) {
                if (entity.level() instanceof ServerLevel serverLevel) {
                    handleEnvironmentalKill(serverLevel, entity, damageSource);
                }
                return;
            }

            if (!(attacker instanceof ServerPlayer player)) {
                QuestAPI.LOGGER.debug("Attacker is not a player, skipping quest tracking");
                return;
            }

            handleEntityKill(player, entity, damageSource);

            // shares entity_kill progress with nearby teammates, but each still needs to have independently accepted the quest for it to tick
            for (ServerPlayer teammate : findNearbyTeammates(player, entity)) {
                handleEntityKill(teammate, entity, damageSource);
            }
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide()) {
                return InteractionResult.PASS;
            }

            if (!(entity instanceof Villager) && !(entity instanceof WanderingTrader)) {
                return InteractionResult.PASS;
            }

            if (!com.qeapi.config.QuestAPIFunctionalConfig.get().hit_cooldown_enabled) {
                return InteractionResult.PASS;
            }

            EntityQuestComponent component = entity.getAttached(ENTITY_QUEST_ATTACHMENT);
            if (component == null || component.isNoQuestMarker()) {
                return InteractionResult.PASS;
            }

            UUID playerId = player.getGameProfile().getId();

            if (component.isOnCooldown(playerId)) {
                return InteractionResult.PASS;
            }

            int cooldownMinutes = com.qeapi.config.QuestAPIFunctionalConfig.get().hit_cooldown_minutes;

            // penalty applies regardless of whether the player had an active quest
            boolean hasActiveQuest = component.hasActiveQuest(playerId);
            EntityQuestComponent updated = component.withCooldown(playerId, cooldownMinutes * 60_000L);
            entity.setAttached(ENTITY_QUEST_ATTACHMENT, updated);

            if (player instanceof ServerPlayer serverPlayer) {
                if (hasActiveQuest) {
                    PlayerQuestData playerData = serverPlayer.getAttached(PLAYER_QUEST_ATTACHMENT);
                    if (playerData != null) {
                        playerData.clearEntityProgress(entity.getUUID());
                        serverPlayer.setAttached(PLAYER_QUEST_ATTACHMENT, playerData);
                    }

                }

                Set<UUID> syncedEntities = SYNCED_ENTITIES_PER_PLAYER.get(playerId);
                if (syncedEntities != null) {
                    syncedEntities.remove(entity.getUUID());
                }

                FabricNetworking.sendSyncEntityQuests(
                        serverPlayer,
                        entity.getId(),
                        entity.getUUID(),
                        updated.questPoolId(),
                        false,
                        false,
                        false,
                        true,
                        Optional.empty(),
                        Optional.empty(),
                        resolveMarkerTextureOverride(updated, serverPlayer, true, false, false, false, List.of())
                );

                FabricNetworking.sendHudMessage(serverPlayer, net.minecraft.network.chat.Component.translatable(
                        "hud.quest_api.quest_entity_enraged",
                        com.qeapi.util.EntityNameResolver.resolve(entity), cooldownMinutes));

            }

            QuestAPI.LOGGER.debug("Player {} hit quest villager - cooldown applied (had active quest: {})",
                    player.getName().getString(), hasActiveQuest);

            return InteractionResult.PASS;
        });

        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (hand != InteractionHand.MAIN_HAND) {
                return InteractionResult.PASS;
            }

            if (world.isClientSide()) {
                return InteractionResult.PASS;
            }

            if (player.isSecondaryUseActive()) {
                return InteractionResult.PASS;
            }

            if (entity instanceof WanderingTrader) {
                return InteractionResult.PASS;
            }

            if (entity instanceof Villager villager) {
                VillagerProfession profession = villager.getVillagerData().getProfession();
                // unemployed (NONE) and nitwit villagers have no trade GUI, so they open the quest GUI directly
                if (profession != VillagerProfession.NONE && profession != VillagerProfession.NITWIT) {
                    return InteractionResult.PASS;
                }
            }

            EntityQuestComponent component = entity.getAttached(ENTITY_QUEST_ATTACHMENT);

            if (component != null && component.isNoQuestMarker()) {
                return InteractionResult.PASS;
            }

            if (component == null && player instanceof ServerPlayer serverPlayer) {
                component = tryAssignQuestPool(entity, serverPlayer.serverLevel());
                if (component != null) {
                    entity.setAttached(ENTITY_QUEST_ATTACHMENT, component);
                    if (component.isNoQuestMarker()) {
                        QuestAPI.LOGGER.debug("Entity {} marked as no-quest from data-driven assignment",
                                BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
                        return InteractionResult.PASS;
                    }
                    QuestAPI.LOGGER.debug("Assigned quest pool {} to entity {} from data-driven assignment",
                            component.questPoolId(), BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
                }
            }

            if (component == null || component.isNoQuestMarker()) {
                return InteractionResult.PASS;
            }

            if (player instanceof ServerPlayer serverPlayer && component.isOnCooldown(serverPlayer.getUUID())) {
                return InteractionResult.SUCCESS;
            }

            if (player instanceof ServerPlayer serverPlayer) {
                openQuestGuiForPlayer(serverPlayer, entity, component);
                return InteractionResult.SUCCESS;
            }

            return InteractionResult.PASS;
        });

        // separate from the quest-giver GUI hook above - fires on any entity, checking whether it's a resolved deliver_item target
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (hand != InteractionHand.MAIN_HAND || world.isClientSide()) {
                return InteractionResult.PASS;
            }

            if (player instanceof ServerPlayer serverPlayer && QuestEventHandler.tryDeliverItem(serverPlayer, entity)) {
                return InteractionResult.SUCCESS;
            }

            return InteractionResult.PASS;
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (hand != InteractionHand.MAIN_HAND || world.isClientSide()) {
                return InteractionResult.PASS;
            }

            if (!world.getBlockState(hitResult.getBlockPos()).is(Blocks.GRINDSTONE)) {
                return InteractionResult.PASS;
            }

            if (player instanceof ServerPlayer serverPlayer
                    && com.qeapi.item.QuestItemRecycling.tryRecycle(serverPlayer, hand, world, hitResult.getBlockPos())) {
                return InteractionResult.SUCCESS;
            }

            return InteractionResult.PASS;
        });
    }

    private static void openQuestGuiForPlayer(ServerPlayer player, Entity entity, EntityQuestComponent component) {
        List<QuestPool> allPools = component.getAllQuestPools();
        if (allPools.isEmpty()) {
            QuestAPI.LOGGER.warn("No quest pools found for entity {} (pool/tag: {})",
                    entity.getId(), component.questPoolId());
            return;
        }

        List<Quest> quests = FabricNetworking.getAvailableQuestsForPlayer(allPools, component, player, entity);

        if (quests.isEmpty()) {
            QuestAPI.LOGGER.warn("No quests available for entity {}", entity.getId());
            return;
        }

        FabricNetworking.sendOpenQuestMenu(player, entity.getId(), component, quests);
    }

    // null if no assignments exist for this entity type, a "no quest" marker if the chance check failed, otherwise a valid component
    private static EntityQuestComponent tryAssignQuestPool(Entity entity, ServerLevel level) {
        ResourceLocation entityTypeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());

        if (entity instanceof Villager villager) {
            return tryAssignVillagerQuestPool(villager, level);
        }

        List<EntityQuestAssignment> allAssignments = EntityQuestAssignmentManager.getAssignmentsForEntity(entityTypeId);
        if (allAssignments.isEmpty()) {
            return null;
        }

        Optional<EntityQuestAssignment> assignmentOpt = EntityQuestAssignmentManager.findEntityAssignment(
                entityTypeId, level.getRandom());

        if (assignmentOpt.isEmpty()) {
            QuestAPI.LOGGER.debug("Entity {} failed quest chance check, marking as no-quest", entityTypeId);
            return EntityQuestComponent.createNoQuest();
        }

        EntityQuestAssignment assignment = assignmentOpt.get();
        return createComponentFromAssignment(entity, level, assignment);
    }

    // same null/no-quest/valid-component contract as tryAssignQuestPool, but matched by biome + profession
    private static EntityQuestComponent tryAssignVillagerQuestPool(Villager villager, ServerLevel level) {
        String biomeType = getVillagerBiomeType(villager);
        String profession = getVillagerProfessionName(villager);

        QuestAPI.LOGGER.debug("Trying to assign quest pool to villager: biome={}, profession={}",
                biomeType, profession);

        ResourceLocation villagerId = ResourceLocation.parse("minecraft:villager");
        List<EntityQuestAssignment> allAssignments = EntityQuestAssignmentManager.getAssignmentsForEntity(villagerId);
        if (allAssignments.isEmpty()) {
            return null;
        }

        Optional<EntityQuestAssignment> assignmentOpt = EntityQuestAssignmentManager.findVillagerAssignment(
                biomeType, profession, level.getRandom());

        if (assignmentOpt.isEmpty()) {
            QuestAPI.LOGGER.debug("Villager (biome={}, profession={}) failed quest assignment, marking as no-quest",
                    biomeType, profession);
            return EntityQuestComponent.createNoQuest();
        }

        EntityQuestAssignment assignment = assignmentOpt.get();
        QuestAPI.LOGGER.debug("Found villager assignment: {} -> {}", assignment.entityId(), assignment.questPools());
        return createComponentFromAssignment(villager, level, assignment);
    }

    // quest_pool always references a tag under tags/quests/, e.g. "quest_api:farm" -> data/quest_api/tags/quests/farm.json
    private static EntityQuestComponent createComponentFromAssignment(Entity entity, ServerLevel level, EntityQuestAssignment assignment) {
        if (assignment.chunkRestrictionRadius().isPresent()) {
            int radius = assignment.chunkRestrictionRadius().get();
            String restrictionKey = assignment.restrictionKey();
            ChunkPos chunkPos = new ChunkPos(entity.blockPosition());
            if (ChunkAssignmentTracker.get(level).isRestricted(restrictionKey, chunkPos, radius)) {
                QuestAPI.LOGGER.debug("[createComponentFromAssignment] Assignment {} is chunk-restricted near {}, marking as no-quest",
                        restrictionKey, chunkPos);
                return EntityQuestComponent.createNoQuest();
            }
        }

        String questPoolRef = assignment.pickQuestPool(level.getRandom());

        QuestAPI.LOGGER.debug("[createComponentFromAssignment] Creating component from assignment: {}", questPoolRef);

        if (questPoolRef.isEmpty()) {
            QuestAPI.LOGGER.warn("[createComponentFromAssignment] quest_pool is empty!");
            return null;
        }

        // strip the legacy "tag:" prefix, and convert its "/" form (tag:quest_api/farm -> quest_api:farm)
        if (questPoolRef.startsWith("tag:")) {
            questPoolRef = questPoolRef.substring(4);
            if (questPoolRef.contains("/") && !questPoolRef.contains(":")) {
                int slashIndex = questPoolRef.indexOf('/');
                questPoolRef = questPoolRef.substring(0, slashIndex) + ":" + questPoolRef.substring(slashIndex + 1);
            }
            QuestAPI.LOGGER.debug("[createComponentFromAssignment] Converted legacy tag format to: {}", questPoolRef);
        }

        ResourceLocation tagId = ResourceLocation.parse(questPoolRef);
        QuestAPI.LOGGER.debug("[createComponentFromAssignment] Creating component with tag ID: {}", tagId);

        EntityQuestComponent component = EntityQuestComponent.create(tagId,
                assignment.acceptQuestSoundOverride(), assignment.finishQuestSoundOverride(),
                assignment.overworldMessage().flatMap(EntityQuestAssignment.OverworldMessage::renderMessage),
                assignment.overworldMessage().flatMap(EntityQuestAssignment.OverworldMessage::overrideQuestAvailableText),
                assignment.overworldMessage().flatMap(EntityQuestAssignment.OverworldMessage::overrideQuestFinishedText),
                assignment.markerTextureOverride());

        List<QuestPool> pools = component.getAllQuestPools();
        if (pools.isEmpty()) {
            QuestAPI.LOGGER.error("[createComponentFromAssignment] WARNING: Tag {} has no quest pools! " +
                    "Check that data/{}/tags/quests/{}.json exists and references valid quest pool files.",
                    tagId, tagId.getNamespace(), tagId.getPath());
        } else {
            QuestAPI.LOGGER.debug("[createComponentFromAssignment] Tag {} has {} quest pools", tagId, pools.size());
        }

        if (assignment.chunkRestrictionRadius().isPresent()) {
            ChunkAssignmentTracker.get(level).markAssigned(
                    assignment.restrictionKey(), new ChunkPos(entity.blockPosition()), entity.getUUID());
        }

        return component;
    }

    // VillagerType corresponds to the biome (plains, desert, jungle, etc.)
    private static String getVillagerBiomeType(Villager villager) {
        ResourceLocation typeId = BuiltInRegistries.VILLAGER_TYPE.getKey(villager.getVillagerData().getType());
        return typeId != null ? typeId.getPath() : "plains";
    }

    // full resource location string, e.g. "minecraft:farmer" or "wizards:wizard_merchant"
    private static String getVillagerProfessionName(Villager villager) {
        ResourceLocation professionId = BuiltInRegistries.VILLAGER_PROFESSION.getKey(
                villager.getVillagerData().getProfession());
        return professionId != null ? professionId.toString() : "minecraft:none";
    }

    // no direct attacker (fire, lava, ...) - credits the kill to nearby players with a matching active quest
    private static void handleEnvironmentalKill(ServerLevel level, LivingEntity killed, DamageSource damageSource) {
        QuestAPI.LOGGER.debug("Handling environmental kill of {} at {}",
                BuiltInRegistries.ENTITY_TYPE.getKey(killed.getType()), killed.blockPosition());

        AABB searchBox = killed.getBoundingBox().inflate(32.0);
        List<ServerPlayer> nearbyPlayers = level.getEntitiesOfClass(ServerPlayer.class, searchBox);

        for (ServerPlayer player : nearbyPlayers) {
            handleEntityKill(player, killed, damageSource);
        }
    }

    private static void handleQuestEntityDeath(LivingEntity entity, EntityQuestComponent component) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }

        UUID entityUuid = entity.getUUID();
        QuestAPI.LOGGER.debug("Quest entity {} died - removing active quests from players",
                BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));

        ChunkAssignmentTracker.get(level).release(entityUuid);

        Map<UUID, EntityQuestComponent.ActiveQuestData> activeQuests = component.activeQuests();

        if (activeQuests.isEmpty()) {
            QuestAPI.LOGGER.debug("No active quests on dying entity {}", entityUuid);
            return;
        }

        for (UUID playerId : activeQuests.keySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(playerId);

            if (player != null) {
                PlayerQuestData playerData = player.getAttached(PLAYER_QUEST_ATTACHMENT);
                if (playerData != null) {
                    playerData.clearEntityProgress(entityUuid);
                    player.setAttached(PLAYER_QUEST_ATTACHMENT, playerData);
                }

                Set<UUID> syncedEntities = SYNCED_ENTITIES_PER_PLAYER.get(playerId);
                if (syncedEntities != null) {
                    syncedEntities.remove(entityUuid);
                }

                player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                        "message.quest_api.quest_entity_died").withStyle(net.minecraft.ChatFormatting.RED));

                QuestAPI.LOGGER.debug("Removed quest progress for player {} from dead entity {}",
                        player.getName().getString(), entityUuid);
            } else {
                // offline - their progress is cleared next login; the entity data is lost anyway since it's dying
                QuestAPI.LOGGER.debug("Player {} is offline, quest progress will be orphaned", playerId);
            }
        }
    }

    // same radius used for the other "nearby player" checks in this file, reused here for consistency
    private static final double TEAM_KILL_SHARE_RANGE = 32.0;

    // empty if the player isn't on a team
    private static List<ServerPlayer> findNearbyTeammates(ServerPlayer player, LivingEntity killed) {
        PlayerTeam team = player.getTeam();
        if (team == null) {
            return List.of();
        }

        AABB searchBox = killed.getBoundingBox().inflate(TEAM_KILL_SHARE_RANGE);
        return player.serverLevel().getEntitiesOfClass(ServerPlayer.class, searchBox,
                other -> other != player && team.equals(other.getTeam()));
    }

    // handles both nearby loaded quest entities and unloaded ones tracked via PlayerQuestData
    private static void handleEntityKill(ServerPlayer player, LivingEntity killed, DamageSource damageSource) {
        ServerLevel level = player.serverLevel();
        UUID playerId = player.getUUID();

        String actualDamageType = damageSource.typeHolder().unwrapKey()
                .map(key -> key.location().toString())
                .orElse("unknown");
        QuestAPI.LOGGER.debug("Entity {} killed by player {} with damage type: {}",
                BuiltInRegistries.ENTITY_TYPE.getKey(killed.getType()), player.getName().getString(), actualDamageType);

        Set<UUID> processedEntities = new HashSet<>(); // avoid double-counting an entity handled in both passes below

        if (com.qeapi.api.QuestEntityAccess.getPlayerData(player).isEmpty()) return;

        AABB searchBox = player.getBoundingBox().inflate(64.0);
        List<Entity> questEntities = level.getEntities(player, searchBox, entity -> {
            EntityQuestComponent component = entity.getAttached(ENTITY_QUEST_ATTACHMENT);
            return component != null && component.hasActiveQuest(playerId);
        });

        QuestAPI.LOGGER.debug("Found {} nearby quest entities with active quests for player {}",
                questEntities.size(), player.getName().getString());

        for (Entity questEntity : questEntities) {
            processedEntities.add(questEntity.getUUID());
            handleEntityKillForQuestEntity(player, killed, damageSource, level, questEntity);
        }

        // unloaded entities aren't in the world, so their progress lives in PlayerQuestData instead
        PlayerQuestData playerData = player.getAttached(PLAYER_QUEST_ATTACHMENT);
        if (playerData != null && !playerData.isEmpty()) {
            Map<UUID, QuestProgress> allProgress = playerData.getAllProgress();

            for (Map.Entry<UUID, QuestProgress> entry : allProgress.entrySet()) {
                UUID entityUuid = entry.getKey();

                if (processedEntities.contains(entityUuid)) {
                    continue;
                }

                QuestProgress progress = entry.getValue();
                ResourceLocation questId = progress.getQuestId();

                Optional<Quest> questOpt = QuestManager.getQuest(questId);
                if (questOpt.isEmpty()) {
                    QuestAPI.LOGGER.debug("Quest {} not found in QuestManager for unloaded entity {}",
                            questId, entityUuid);
                    continue;
                }

                Quest quest = questOpt.get();
                boolean progressUpdated = false;

                for (int i = 0; i < quest.tasks().size(); i++) {
                    QuestTask task = quest.tasks().get(i);
                    if (task instanceof EntityKillTask killTask) {
                        if (killTask.matches(killed, damageSource, level, player) && quest.isTaskUnlocked(progress, i)) {
                            int currentProgress = progress.getTaskProgress(i);
                            if (currentProgress < killTask.amount()) {
                                progress.setTaskProgress(i, currentProgress + 1);
                                progressUpdated = true;
                                QuestAPI.LOGGER.debug("Player {} killed matching entity for unloaded quest entity {}, task {}: {}/{}",
                                        player.getName().getString(), entityUuid, i, currentProgress + 1, killTask.amount());
                            }
                        }
                    } else if (task instanceof ConditionalDropTask dropTask) {
                        if (dropTask.matchesKill(killed, damageSource, level)) {
                            int currentProgress = progress.getTaskProgress(i);
                            // self-heal against a lost item - see ConditionalDropLootSupport.tryGrant. Persisted even
                            // if the drop_chance roll below misses, so it isn't left stale.
                            int heldCount = dropTask.countMatchingItems(player.getInventory().items);
                            if (heldCount < currentProgress) {
                                currentProgress = heldCount;
                                progress.setTaskProgress(i, currentProgress);
                                progressUpdated = true;
                            }
                            if (currentProgress < dropTask.amount() && level.getRandom().nextDouble() < dropTask.mobDropFilters().dropChance()) {
                                killed.spawnAtLocation(dropTask.createGrantStack(1));
                                progress.setTaskProgress(i, currentProgress + 1);
                                progressUpdated = true;
                                QuestAPI.LOGGER.debug("Player {} got a conditional drop for unloaded quest entity {}, task {}: {}/{}",
                                        player.getName().getString(), entityUuid, i, currentProgress + 1, dropTask.amount());
                            }
                        }
                    }
                }

                if (progressUpdated) {
                    playerData.setProgressForEntity(entityUuid, progress);
                    QuestAPI.LOGGER.debug("Updated kill progress for player {} on quest {} (entity {} unloaded)",
                            player.getName().getString(), questId, entityUuid);
                }
            }

            player.setAttached(PLAYER_QUEST_ATTACHMENT, playerData);
        }
    }

    private static void handleEntityKillForQuestEntity(ServerPlayer player, LivingEntity killed,
            DamageSource damageSource, ServerLevel level, Entity questEntity) {
        UUID playerId = player.getUUID();
        EntityQuestComponent component = questEntity.getAttached(ENTITY_QUEST_ATTACHMENT);
        if (component == null) return;

        Optional<EntityQuestComponent.ActiveQuestData> activeQuestOpt = component.getActiveQuest(playerId);
        if (activeQuestOpt.isEmpty()) return;

        EntityQuestComponent.ActiveQuestData activeQuest = activeQuestOpt.get();

        Quest quest = null;
        for (QuestPool pool : component.getAllQuestPools()) {
            quest = findQuestInPool(pool, activeQuest.questId());
            if (quest != null) break;
        }
        if (quest == null) return;

        boolean progressUpdated = false;
        QuestProgress progress = activeQuest.progress().copy();

        for (int i = 0; i < quest.tasks().size(); i++) {
            QuestTask task = quest.tasks().get(i);
            if (task instanceof EntityKillTask killTask) {
                if (killTask.matches(killed, damageSource, level, player) && quest.isTaskUnlocked(progress, i)) {
                    int currentProgress = progress.getTaskProgress(i);
                    if (currentProgress < killTask.amount()) {
                        progress.setTaskProgress(i, currentProgress + 1);
                        progressUpdated = true;
                        QuestAPI.LOGGER.debug("Player {} killed matching entity for task {}: {}/{}",
                                player.getName().getString(), i, currentProgress + 1, killTask.amount());
                    }
                }
            } else if (task instanceof ConditionalDropTask dropTask) {
                if (dropTask.matchesKill(killed, damageSource, level)) {
                    int currentProgress = progress.getTaskProgress(i);
                    // self-heal against a lost item - see ConditionalDropLootSupport.tryGrant. Persisted even
                    // if the drop_chance roll below misses, so it isn't left stale.
                    int heldCount = dropTask.countMatchingItems(player.getInventory().items);
                    if (heldCount < currentProgress) {
                        currentProgress = heldCount;
                        progress.setTaskProgress(i, currentProgress);
                        progressUpdated = true;
                    }
                    if (currentProgress < dropTask.amount() && level.getRandom().nextDouble() < dropTask.mobDropFilters().dropChance()) {
                        killed.spawnAtLocation(dropTask.createGrantStack(1));
                        progress.setTaskProgress(i, currentProgress + 1);
                        progressUpdated = true;
                        QuestAPI.LOGGER.debug("Player {} got a conditional drop for task {}: {}/{}",
                                player.getName().getString(), i, currentProgress + 1, dropTask.amount());
                    }
                }
            }
        }

        if (progressUpdated) {
            EntityQuestComponent updated = component.withUpdatedProgress(playerId, progress);
            questEntity.setAttached(ENTITY_QUEST_ATTACHMENT, updated);

            PlayerQuestData playerData = player.getAttached(PLAYER_QUEST_ATTACHMENT);
            if (playerData != null) {
                playerData.setProgressForEntity(questEntity.getUUID(), progress);
                player.setAttached(PLAYER_QUEST_ATTACHMENT, playerData);
            }

            QuestAPI.LOGGER.debug("Updated kill progress for player {} on quest {}",
                    player.getName().getString(), activeQuest.questId());

            Set<UUID> syncedEntities = SYNCED_ENTITIES_PER_PLAYER.get(playerId);
            if (syncedEntities != null) {
                syncedEntities.remove(questEntity.getUUID());
            }
        }
    }

    private static Quest findQuestInPool(QuestPool pool, net.minecraft.resources.ResourceLocation questId) {
        for (List<Quest> tierQuests : pool.getQuestsByTier().values()) {
            for (Quest quest : tierQuests) {
                if (quest.id().equals(questId)) {
                    return quest;
                }
            }
        }
        return null;
    }

    // also syncs progress from PlayerQuestData back into EntityQuestComponent for entities returning into range
    private static void checkNearbyQuestEntities(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        UUID playerId = player.getUUID();

        Set<UUID> syncedEntities = SYNCED_ENTITIES_PER_PLAYER.computeIfAbsent(playerId, k -> new HashSet<>());

        AABB searchBox = player.getBoundingBox().inflate(com.qeapi.config.QuestAPIFunctionalConfig.get().entity_sync_radius);
        List<Entity> nearbyEntities = level.getEntities(player, searchBox, entity -> {
            EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
            if (component != null) {
                return true;
            }
            if (entity instanceof Villager) {
                return true; // villagers can always get a quest assignment
            }
            ResourceLocation entityTypeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            return !EntityQuestAssignmentManager.getAssignmentsForEntity(entityTypeId).isEmpty();
        });

        Set<UUID> currentlyNearby = new HashSet<>();
        PlayerQuestData playerData = player.getAttached(PLAYER_QUEST_ATTACHMENT);

        for (Entity entity : nearbyEntities) {
            UUID entityUuid = entity.getUUID();
            currentlyNearby.add(entityUuid);

            if (!syncedEntities.contains(entityUuid)) {
                EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);

                if (component != null && component.isNoQuestMarker()) {
                    syncedEntities.add(entityUuid);
                    continue;
                }

                if (component == null) {
                    component = tryAssignQuestPool(entity, level);
                    if (component != null) {
                        entity.setAttached(ENTITY_QUEST_ATTACHMENT, component);
                        if (component.isNoQuestMarker()) {
                            QuestAPI.LOGGER.debug("Entity {} marked as no-quest on proximity detection",
                                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
                            syncedEntities.add(entityUuid);
                            continue;
                        }
                        QuestAPI.LOGGER.debug("Assigned quest pool {} to entity {} on proximity detection",
                                component.questPoolId(), BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
                    }
                }

                if (component != null && !component.isNoQuestMarker()) {
                    // sync PlayerQuestData back onto the component - covers progress made while this entity was unloaded
                    if (playerData != null) {
                        Optional<QuestProgress> playerProgress = playerData.getProgressForEntity(entityUuid);
                        if (playerProgress.isPresent() && component.hasActiveQuest(playerId)) {
                            Optional<EntityQuestComponent.ActiveQuestData> activeQuestOpt = component.getActiveQuest(playerId);
                            if (activeQuestOpt.isPresent()) {
                                QuestProgress storedProgress = playerProgress.get();
                                QuestProgress entityProgress = activeQuestOpt.get().progress();

                                boolean needsSync = false;
                                for (Map.Entry<Integer, Integer> entry : storedProgress.getAllTaskProgress().entrySet()) {
                                    if (entry.getValue() > entityProgress.getTaskProgress(entry.getKey())) {
                                        needsSync = true;
                                        break;
                                    }
                                }

                                if (needsSync) {
                                    EntityQuestComponent updated = component.withUpdatedProgress(playerId, storedProgress);
                                    entity.setAttached(ENTITY_QUEST_ATTACHMENT, updated);
                                    component = updated;
                                    QuestAPI.LOGGER.debug("Synced progress from PlayerQuestData to EntityQuestComponent for entity {}",
                                            entityUuid);
                                }
                            }
                        }
                    }

                    boolean hasActiveQuest = component.hasActiveQuest(playerId);

                    // bring-item progress isn't tracked incrementally like other tasks, so it needs a refresh here or completion below reads stale (usually zero) progress
                    if (hasActiveQuest) {
                        List<QuestPool> refreshPools = component.getAllQuestPools();
                        if (!refreshPools.isEmpty()) {
                            component = FabricNetworking.checkAndUpdateBringItemProgress(player, entity, component, refreshPools.get(0));
                        }

                        // opportunistic refresh for the Active Quest screen, since this entity is already in range of this proximity scan
                        if (playerData != null) {
                            playerData.recordEntityLocation(entity);
                            player.setAttached(PLAYER_QUEST_ATTACHMENT, playerData);
                        }
                    }

                    boolean isQuestComplete = false;

                    if (hasActiveQuest) {
                        isQuestComplete = checkQuestCompletion(player, component);
                    }

                    boolean allQuestsCompleted = false;
                    List<Quest> availableQuests = List.of();
                    if (!hasActiveQuest) {
                        List<QuestPool> pools = component.getAllQuestPools();
                        if (!pools.isEmpty()) {
                            availableQuests = FabricNetworking.getAvailableQuestsForPlayer(pools, component, player, entity);
                            Set<ResourceLocation> completed = component.getCompletedQuests(playerId);
                            allQuestsCompleted = !availableQuests.isEmpty() && availableQuests.stream()
                                    .allMatch(q -> completed.contains(q.id()));
                        }
                    }

                    Optional<Component> overworldAvailableText = Optional.empty();
                    Optional<Component> overworldFinishedText = Optional.empty();
                    if (hasActiveQuest && isQuestComplete) {
                        overworldFinishedText = resolveOverworldFinishedText(component, player, entity);
                    } else if (!hasActiveQuest && !allQuestsCompleted && !availableQuests.isEmpty()) {
                        overworldAvailableText = OverworldMessageResolver.resolveAvailableText(
                                availableQuests.get(0), component, entity, player.getName().getString());
                    }

                    FabricNetworking.sendSyncEntityQuests(
                            player,
                            entity.getId(),
                            entityUuid,
                            component.questPoolId(),
                            hasActiveQuest,
                            isQuestComplete,
                            allQuestsCompleted,
                            component.isOnCooldown(playerId),
                            overworldAvailableText,
                            overworldFinishedText,
                            resolveMarkerTextureOverride(component, player, component.isOnCooldown(playerId),
                                    hasActiveQuest, isQuestComplete, allQuestsCompleted, availableQuests)
                    );

                    syncedEntities.add(entityUuid);
                    QuestAPI.LOGGER.debug("Sent quest sync for entity {} to player {}, active={}, complete={}",
                            entityUuid, player.getName().getString(), hasActiveQuest, isQuestComplete);
                }
            } else {
                // already synced this window, but the giver's location/name/profession snapshot for the
                // Journal is still worth refreshing every tick this entity stays in range - otherwise a
                // profession change (or any other post-accept entity change) never reaches the Journal
                // for as long as the player stays near the giver without ever leaving sync range
                EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
                if (component != null && !component.isNoQuestMarker() && component.hasActiveQuest(playerId) && playerData != null) {
                    playerData.recordEntityLocation(entity);
                    player.setAttached(PLAYER_QUEST_ATTACHMENT, playerData);
                }

                // bring_item completion is live and can flip back to false, unlike every other task's monotonic progress - resync it every tick
                if (component != null && !component.isNoQuestMarker() && component.hasActiveQuest(playerId)
                        && hasActiveBringItemTask(component, playerId)) {
                    List<QuestPool> refreshPools = component.getAllQuestPools();
                    if (!refreshPools.isEmpty()) {
                        component = FabricNetworking.checkAndUpdateBringItemProgress(player, entity, component, refreshPools.get(0));
                    }

                    boolean isQuestComplete = checkQuestCompletion(player, component);
                    Optional<Component> overworldFinishedText = isQuestComplete
                            ? resolveOverworldFinishedText(component, player, entity)
                            : Optional.empty();

                    FabricNetworking.sendSyncEntityQuests(
                            player,
                            entity.getId(),
                            entityUuid,
                            component.questPoolId(),
                            true,
                            isQuestComplete,
                            false,
                            component.isOnCooldown(playerId),
                            Optional.empty(),
                            overworldFinishedText,
                            resolveMarkerTextureOverride(component, player, component.isOnCooldown(playerId),
                                    true, isQuestComplete, false, List.of())
                    );
                }
            }
        }

        syncedEntities.retainAll(currentlyNearby); // entities no longer nearby get re-synced when they come back
    }

    // true if the player's active quest with this entity has a bring_item task - see the resync branch above for why those need to bypass the already-synced skip
    private static boolean hasActiveBringItemTask(EntityQuestComponent component, UUID playerId) {
        Optional<EntityQuestComponent.ActiveQuestData> activeQuestOpt = component.getActiveQuest(playerId);
        if (activeQuestOpt.isEmpty()) {
            return false;
        }
        ResourceLocation questId = activeQuestOpt.get().questId();
        for (QuestPool pool : component.getAllQuestPools()) {
            Quest quest = findQuestInPool(pool, questId);
            if (quest != null) {
                for (QuestTask task : quest.tasks()) {
                    if (task instanceof BringItemTask) {
                        return true;
                    }
                }
                return false;
            }
        }
        return false;
    }

    // syncs the floating item marker to nearby resolved deliver_item targets - separate from checkNearbyQuestEntities since a delivery target usually isn't a quest giver
    private static void checkDeliveryTargets(ServerPlayer player) {
        PlayerQuestData playerData = player.getAttached(PLAYER_QUEST_ATTACHMENT);
        if (playerData == null || playerData.isEmpty()) {
            return;
        }

        ServerLevel level = player.serverLevel();
        UUID playerId = player.getUUID();
        Set<UUID> synced = SYNCED_DELIVERY_TARGETS_PER_PLAYER.computeIfAbsent(playerId, k -> new HashSet<>());
        Set<UUID> currentlyNearby = new HashSet<>();
        AABB searchBox = player.getBoundingBox().inflate(com.qeapi.config.QuestAPIFunctionalConfig.get().entity_sync_radius);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            List<UUID> pendingTargets = playerData.getPendingDeliveryTargets(entry.getKey());
            if (pendingTargets.isEmpty()) continue;

            QuestProgress progress = entry.getValue();
            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            for (int i = 0; i < questOpt.get().tasks().size(); i++) {
                QuestTask task = questOpt.get().tasks().get(i);
                if (!(task instanceof com.qeapi.quest.task.DeliverItemTask deliverTask)) continue;
                if (progress.getTaskProgress(i) >= deliverTask.getTargetAmount()) continue; // already delivered

                for (UUID targetUuid : pendingTargets) {
                    Entity found = level.getEntity(targetUuid);
                    if (found == null || !searchBox.intersects(found.getBoundingBox())) continue;

                    currentlyNearby.add(targetUuid);
                    if (synced.add(targetUuid)) {
                        FabricNetworking.sendSyncDeliveryTarget(player, found.getId(), targetUuid, true,
                                deliverTask.itemId(), deliverTask.questItem());
                    }
                }
            }
        }

        // also takes the icon off targets of a dismissed or cancelled quest
        synced.removeIf(targetUuid -> {
            if (currentlyNearby.contains(targetUuid)) return false;
            FabricNetworking.sendSyncDeliveryTarget(player, -1, targetUuid, false, Optional.empty(), Optional.empty());
            return true;
        });
    }

    private static boolean checkQuestCompletion(ServerPlayer player, EntityQuestComponent component) {
        Optional<EntityQuestComponent.ActiveQuestData> activeQuestOpt = component.getActiveQuest(player.getUUID());
        if (activeQuestOpt.isEmpty()) {
            return false;
        }

        EntityQuestComponent.ActiveQuestData activeQuest = activeQuestOpt.get();
        QuestProgress progress = activeQuest.progress();

        List<QuestPool> pools = component.getAllQuestPools();
        for (QuestPool pool : pools) {
            for (List<Quest> tierQuests : pool.getQuestsByTier().values()) {
                for (Quest quest : tierQuests) {
                    if (quest.id().equals(activeQuest.questId())) {
                        return quest.isComplete(progress);
                    }
                }
            }
        }

        return false;
    }

    // only called once checkQuestCompletion already confirmed the active quest is done, so getActiveQuest is expected to be present here
    private static Optional<Component> resolveOverworldFinishedText(EntityQuestComponent component, ServerPlayer player, Entity entity) {
        Optional<EntityQuestComponent.ActiveQuestData> activeQuestOpt = component.getActiveQuest(player.getUUID());
        if (activeQuestOpt.isEmpty()) {
            return Optional.empty();
        }
        Optional<Quest> activeQuest = QuestManager.getQuest(activeQuestOpt.get().questId());
        if (activeQuest.isEmpty()) {
            return Optional.empty();
        }
        return OverworldMessageResolver.resolveFinishedText(activeQuest.get(), component, entity, player.getName().getString());
    }

    // same quest-over-assignment priority as the sound/text overrides above - a quest's own
    // override only applies for available/active/ready, since done/enraged aren't tied to one quest
    private static Optional<ResourceLocation> resolveMarkerTextureOverride(EntityQuestComponent component, ServerPlayer player,
                                                                            boolean enraged, boolean hasActiveQuest, boolean isQuestComplete,
                                                                            boolean allQuestsCompleted, List<Quest> availableQuests) {
        Optional<com.qeapi.data.MarkerTextureOverrides> assignmentOverride = component.markerTextureOverride();

        if (enraged) {
            return assignmentOverride.flatMap(com.qeapi.data.MarkerTextureOverrides::enraged);
        }

        if (hasActiveQuest) {
            Optional<Quest> activeQuest = component.getActiveQuest(player.getUUID())
                    .flatMap(data -> QuestManager.getQuest(data.questId()));
            Optional<ResourceLocation> fromQuest = activeQuest.flatMap(q -> q.markerTextureOverride().flatMap(isQuestComplete
                    ? com.qeapi.data.MarkerTextureOverrides::ready : com.qeapi.data.MarkerTextureOverrides::active));
            Optional<ResourceLocation> fromAssignment = assignmentOverride.flatMap(isQuestComplete
                    ? com.qeapi.data.MarkerTextureOverrides::ready : com.qeapi.data.MarkerTextureOverrides::active);
            return fromQuest.or(() -> fromAssignment);
        }

        if (allQuestsCompleted) {
            return assignmentOverride.flatMap(com.qeapi.data.MarkerTextureOverrides::done);
        }

        if (!availableQuests.isEmpty()) {
            Optional<ResourceLocation> fromQuest = availableQuests.get(0).markerTextureOverride()
                    .flatMap(com.qeapi.data.MarkerTextureOverrides::available);
            Optional<ResourceLocation> fromAssignment = assignmentOverride.flatMap(com.qeapi.data.MarkerTextureOverrides::available);
            return fromQuest.or(() -> fromAssignment);
        }

        return Optional.empty();
    }

    private static void registerNetworking() {
        com.qeapi.fabric.network.FabricNetworking.registerServer();

        com.qeapi.command.QuestCommands.QuestGuiOpener.setImpl(
                com.qeapi.fabric.network.FabricNetworking::sendOpenQuestMenu
        );
    }
}
