package com.qeapi.event;

import com.qeapi.quest.condition.ConditionEvent;
import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntity;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.command.QuestCommands;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.ChunkAssignmentTracker;
import com.qeapi.data.EntityQuestAssignment;
import com.qeapi.data.EntityQuestAssignmentManager;
import com.qeapi.data.QuestManager;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestPool;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.task.BringItemTask;
import com.qeapi.quest.task.ConditionalDropTask;
import com.qeapi.quest.task.EntityKillTask;
import com.qeapi.quest.task.QuestTask;
import com.qeapi.util.OverworldMessageResolver;
import com.qeapi.network.QuestServerNetworking;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;

public final class QuestServerEvents {

    private QuestServerEvents() {}

    private static final Map<UUID, Set<UUID>> SYNCED_ENTITIES_PER_PLAYER = new HashMap<>();

    private static final Map<UUID, Set<UUID>> SYNCED_DELIVERY_TARGETS_PER_PLAYER = new HashMap<>();

    private static final Map<UUID, Set<UUID>> MARKER_HIDDEN_PER_PLAYER = new HashMap<>();

    private static final Map<UUID, Set<UUID>> ENRAGED_PER_PLAYER = new HashMap<>();

    private static final Map<UUID, Set<UUID>> KILL_TARGETS_PER_PLAYER = new HashMap<>();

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

    public static void init() {
        QuestEventHandler.setProgressSyncHandler((player, entityUuid) -> {
            Set<UUID> synced = SYNCED_ENTITIES_PER_PLAYER.get(player.getUUID());
            if (synced != null) {
                synced.remove(entityUuid);
            }
        });

        QuestEventHandler.setDeliveryClearedHandler((player, target) ->
                QuestServerNetworking.sendSyncDeliveryTarget(player, target.getId(), target.getUUID(), false,
                        java.util.Optional.empty(), java.util.Optional.empty()));

        QuestEntityAccess.initNearbyResyncTrigger(QuestServerEvents::forceResyncForNearbyPlayers);
        QuestEntityAccess.initAvailableQuestsResolver(QuestServerNetworking::getAvailableQuestsForPlayer);
        QuestCommands.QuestGuiOpener.setImpl(QuestServerNetworking::sendOpenQuestMenu);

        if (com.qeapi.compat.SpellEngineCompat.isLoaded()) {
            com.qeapi.compat.SpellEngineCompat.registerCastListener();
            QuestAPI.LOGGER.debug("Spell Engine detected - registered spell cast listener for quest tasks");
        }
    }

    public static void onServerTick(MinecraftServer server) {
        QuestGiverFocus.tick(server);
        QuestMenuTracker.tick(server);
        com.qeapi.quest.tracking.QuestTracking.tick(server);
        if (server.getTickCount() % 20 != 0) return;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            checkNearbyQuestEntities(player);
            checkDeliveryTargets(player);
            checkKillTargets(player);
        }
        com.qeapi.event.QuestWorldTicker.tickSecond(server);
    }

    // The structure-distance cache isn't keyed by world seed, so it is cleared on stop.
    public static void onServerStopping() {
        com.qeapi.util.StructureDistanceUtil.clearCache();
        QuestGiverFocus.clear();
        QuestMenuTracker.clear();
        com.qeapi.event.QuestWorldTicker.reset();
    }

    public static boolean onEntityLoad(Entity entity) {
        if (QuestMobSpawner.isOrphan(entity)) return false;
        QuestEntityAccess.getOrCreateComponent(entity);
        return true;
    }

    public static void onPlayerJoin(ServerPlayer player) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData.pruneEndedQuests()) {
            QuestEntityAccess.setPlayerData(player, playerData);
        }
        com.qeapi.quest.tracking.QuestTracking.sync(player);
    }

    public static void forgetSyncedFor(UUID playerUuid) {
        SYNCED_ENTITIES_PER_PLAYER.remove(playerUuid);
    }

    public static void onPlayerDisconnect(UUID playerUuid) {
        com.qeapi.quest.tracking.QuestTracking.forget(playerUuid);
        SYNCED_ENTITIES_PER_PLAYER.remove(playerUuid);
        MARKER_HIDDEN_PER_PLAYER.remove(playerUuid);
        ENRAGED_PER_PLAYER.remove(playerUuid);
        KILL_TARGETS_PER_PLAYER.remove(playerUuid);
        QuestGiverFocus.releasePlayer(playerUuid);
        QuestMenuTracker.forgetPlayer(playerUuid);
        SYNCED_DELIVERY_TARGETS_PER_PLAYER.remove(playerUuid);
        QuestServerNetworking.forgetPlayer(playerUuid);
        if (com.qeapi.compat.SpellEngineCompat.isLoaded()) com.qeapi.compat.SpellEngineCompat.forgetPlayer(playerUuid);
    }

    public static void onLivingDeath(LivingEntity entity, DamageSource damageSource) {
        String damageType = damageSource.typeHolder().unwrapKey()
                .map(key -> key.location().toString())
                .orElse("unknown");
        QuestAPI.LOGGER.debug("Entity {} died from damage type: {}, attacker: {}, direct: {}",
                BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                damageType,
                damageSource.getEntity() != null ? damageSource.getEntity().getName().getString() : "none",
                damageSource.getDirectEntity() != null ? damageSource.getDirectEntity().getName().getString() : "none");

        EntityQuestComponent questComponent = QuestEntityAccess.getEntityQuestComponent(entity);
        if (questComponent != null && !questComponent.isNoQuestMarker()) {
            handleQuestEntityDeath(entity, questComponent);
        }

        QuestConditionHandler.onEntityDied(entity);
        com.qeapi.event.QuestEventHandler.onDeliveryTargetDied(entity);
        if (entity instanceof ServerPlayer deadPlayer) QuestConditionHandler.post(deadPlayer, new ConditionEvent.Died());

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

        if (entity != player) QuestConditionHandler.post(player, new ConditionEvent.EntityKilled(entity, damageSource));
        QuestConditionHandler.countKill(player, entity, true, () -> handleEntityKill(player, entity, damageSource));

        for (ServerPlayer teammate : findNearbyTeammates(player, entity)) {
            QuestConditionHandler.countKill(teammate, entity, false, () -> handleEntityKill(teammate, entity, damageSource));
        }
    }

    public static void onAttackEntity(Player player, Entity entity) {
        if (player instanceof ServerPlayer serverPlayer) applyHitCooldown(serverPlayer, entity);
    }

    static void applyHitCooldown(ServerPlayer player, Entity entity) {
        com.qeapi.config.QuestAPIFunctionalConfig config = com.qeapi.config.QuestAPIFunctionalConfig.get();
        if (!config.hit_cooldown_enabled || !isHitSensitiveGiver(entity)) {
            return;
        }

        UUID playerId = player.getUUID();
        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component.isOnCooldown(playerId)) {
            return;
        }

        int cooldownMinutes = config.hit_cooldown_minutes;

        boolean hasActiveQuest = component.hasActiveQuest(playerId);
        EntityQuestComponent updated = component.withCooldown(playerId, cooldownMinutes * 60_000L);
        QuestEntityAccess.setEntityQuestComponent(entity, updated);

        if (hasActiveQuest) {
            PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
            com.qeapi.event.QuestEventHandler.endQuest(player, playerData, entity.getUUID());
            QuestEntityAccess.setPlayerData(player, playerData);
        }

        syncEnraged(player, entity, updated);
        QuestEventHandler.sendHudMessage(player, Component.translatable(
                "hud.quest_api.quest_entity_enraged",
                com.qeapi.util.EntityNameResolver.resolve(entity), cooldownMinutes), 0xFF5555, 10);

        if (config.hit_witnesses_enabled) {
            applyWitnessCooldown(player, entity, config.hit_witness_radius, cooldownMinutes);
        }

        QuestAPI.LOGGER.debug("Player {} hit quest villager - cooldown applied (had active quest: {})",
                player.getName().getString(), hasActiveQuest);
    }

    private static boolean isHitSensitiveGiver(Entity entity) {
        if (!(entity instanceof Villager) && !(entity instanceof WanderingTrader)) return false;
        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        return component != null && !component.isNoQuestMarker();
    }

    private static void applyWitnessCooldown(ServerPlayer player, Entity victim, double radius, int cooldownMinutes) {
        List<LivingEntity> witnesses = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                victim.getBoundingBox().inflate(radius), witness -> witness != victim && witness.isAlive()
                        && !witness.isSleeping() && isHitSensitiveGiver(witness) && witness.hasLineOfSight(player));
        int count = 0;
        for (LivingEntity witness : witnesses) {
            EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(witness);
            if (component.isOnCooldown(player.getUUID())) continue;
            EntityQuestComponent updated = component.withCooldown(player.getUUID(), cooldownMinutes * 60_000L, true);
            QuestEntityAccess.setEntityQuestComponent(witness, updated);
            syncEnraged(player, witness, updated);
            count++;
        }
        if (count > 0) {
            QuestEventHandler.sendHudMessage(player, Component.translatable(
                    "hud.quest_api.witnesses_enraged", count, cooldownMinutes), 0xFF5555, 9);
        }
    }

    private static void syncEnraged(ServerPlayer player, Entity entity, EntityQuestComponent component) {
        Set<UUID> syncedEntities = SYNCED_ENTITIES_PER_PLAYER.get(player.getUUID());
        if (syncedEntities != null) {
            syncedEntities.remove(entity.getUUID());
        }

        QuestServerNetworking.sendSyncEntityQuests(
                player,
                entity.getId(),
                entity.getUUID(),
                component.questPoolId(),
                component.hasActiveQuest(player.getUUID()),
                false,
                false,
                true,
                Optional.empty(),
                Optional.empty(),
                resolveMarkerTextureOverride(component, player, true, false, false, false, List.of())
        );
    }

    public static InteractionResult onEntityInteract(Player player, InteractionHand hand, Entity entity) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        if (player.level().isClientSide()) {
            return InteractionResult.PASS;
        }

        if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }

        if (entity instanceof QuestEntity questEntity) {
            if (questEntity.getQuestInteractionPriority() < 0 || !questEntity.canProvideQuests()) {
                return InteractionResult.PASS;
            }
            if (!(player instanceof ServerPlayer serverPlayer) || QuestEntityAccess.getOrCreateComponent(entity) == null) {
                return InteractionResult.PASS;
            }
            questEntity.onQuestInteraction(serverPlayer);
            return InteractionResult.SUCCESS;
        }

        if (entity instanceof WanderingTrader) {
            return InteractionResult.PASS;
        }

        if (entity instanceof Villager villager) {
            VillagerProfession profession = villager.getVillagerData().getProfession();
            if (profession != VillagerProfession.NONE && profession != VillagerProfession.NITWIT) {
                return InteractionResult.PASS;
            }
        }

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);

        if (component != null && component.isNoQuestMarker()) {
            return InteractionResult.PASS;
        }

        if (component == null && player instanceof ServerPlayer serverPlayer) {
            component = tryAssignQuestPool(entity, serverPlayer.serverLevel());
            if (component != null) {
                QuestEntityAccess.setEntityQuestComponent(entity, component);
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

        if (player instanceof ServerPlayer serverPlayer && QuestServerNetworking.refuseWhileOnCooldown(serverPlayer, component)) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            openQuestGuiForPlayer(serverPlayer, entity, component);
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    public static InteractionResult onDeliverItemInteract(Player player, InteractionHand hand, Entity entity) {
        if (hand != InteractionHand.MAIN_HAND || player.level().isClientSide()) {
            return InteractionResult.PASS;
        }

        if (player instanceof ServerPlayer serverPlayer && QuestEventHandler.tryDeliverItem(serverPlayer, entity)) {
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    public static InteractionResult onUseBlock(Player player, InteractionHand hand, Level level, BlockPos pos) {
        if (hand != InteractionHand.MAIN_HAND || level.isClientSide()) {
            return InteractionResult.PASS;
        }

        if (!level.getBlockState(pos).is(Blocks.GRINDSTONE)) {
            return InteractionResult.PASS;
        }

        if (player instanceof ServerPlayer serverPlayer
                && com.qeapi.item.QuestItemRecycling.tryRecycle(serverPlayer, hand, level, pos)) {
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    private static void openQuestGuiForPlayer(ServerPlayer player, Entity entity, EntityQuestComponent component) {
        List<QuestPool> allPools = component.getAllQuestPools();
        if (allPools.isEmpty()) {
            QuestAPI.LOGGER.warn("No quest pools found for entity {} (pool/tag: {})",
                    entity.getId(), component.questPoolId());
            return;
        }

        List<Quest> quests = QuestServerNetworking.getAvailableQuestsForPlayer(allPools, component, player, entity);

        if (quests.isEmpty()) {
            QuestAPI.LOGGER.warn("No quests available for entity {}", entity.getId());
            return;
        }

        QuestServerNetworking.sendOpenQuestMenu(player, entity.getId(), component, quests);
    }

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
                assignment.markerTextureOverride(), assignment.poolBehavior());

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

    private static String getVillagerBiomeType(Villager villager) {
        ResourceLocation typeId = BuiltInRegistries.VILLAGER_TYPE.getKey(villager.getVillagerData().getType());
        return typeId != null ? typeId.getPath() : "plains";
    }

    private static String getVillagerProfessionName(Villager villager) {
        ResourceLocation professionId = BuiltInRegistries.VILLAGER_PROFESSION.getKey(
                villager.getVillagerData().getProfession());
        return professionId != null ? professionId.toString() : "minecraft:none";
    }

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

        cancelQuestsOfGiver(level, entityUuid, activeQuests.keySet(),
                net.minecraft.network.chat.Component.translatable("message.quest_api.quest_entity_died")
                        .withStyle(net.minecraft.ChatFormatting.RED));
    }

    public static void cancelQuestsOfGiver(ServerLevel level, UUID giverUuid, Set<UUID> playerIds,
                                           net.minecraft.network.chat.Component message) {
        for (UUID playerId : playerIds) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(playerId);

            if (player != null) {
                PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
                if (playerData != null) {
                    com.qeapi.event.QuestEventHandler.endQuest(player, playerData, giverUuid);
                    QuestEntityAccess.setPlayerData(player, playerData);
                }

                Set<UUID> syncedEntities = SYNCED_ENTITIES_PER_PLAYER.get(playerId);
                if (syncedEntities != null) {
                    syncedEntities.remove(giverUuid);
                }

                player.sendSystemMessage(message);

                QuestAPI.LOGGER.debug("Removed quest progress for player {} from gone giver {}",
                        player.getName().getString(), giverUuid);
            } else {
                QuestAPI.LOGGER.debug("Player {} is offline, quest progress will be orphaned", playerId);
            }
        }
    }

    private static final double TEAM_KILL_SHARE_RANGE = 32.0;

    private static List<ServerPlayer> findNearbyTeammates(ServerPlayer player, LivingEntity killed) {
        PlayerTeam team = player.getTeam();
        if (team == null) {
            return List.of();
        }

        AABB searchBox = killed.getBoundingBox().inflate(TEAM_KILL_SHARE_RANGE);
        return player.serverLevel().getEntitiesOfClass(ServerPlayer.class, searchBox,
                other -> other != player && team.equals(other.getTeam()));
    }

    // PlayerQuestData holds every active quest, loaded giver or not. A loaded giver's copy can be ahead or behind,
    // so both are merged per task before the kill is counted.
    private static void handleEntityKill(ServerPlayer player, LivingEntity killed, DamageSource damageSource) {
        ServerLevel level = player.serverLevel();
        UUID playerId = player.getUUID();

        String actualDamageType = damageSource.typeHolder().unwrapKey()
                .map(key -> key.location().toString())
                .orElse("unknown");
        QuestAPI.LOGGER.debug("Entity {} killed by player {} with damage type: {}",
                BuiltInRegistries.ENTITY_TYPE.getKey(killed.getType()), player.getName().getString(), actualDamageType);

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData.isEmpty()) return;

        record Updated(UUID giverUuid, Quest quest, QuestProgress progress) {}
        List<Updated> updated = new ArrayList<>();

        for (Map.Entry<UUID, QuestProgress> entry : new ArrayList<>(playerData.getAllProgress().entrySet())) {
            if (entry.getValue().isPaused()) continue;
            UUID giverUuid = entry.getKey();
            QuestProgress progress = entry.getValue().copy();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) {
                QuestAPI.LOGGER.debug("Quest {} not found in QuestManager for giver {}", progress.getQuestId(), giverUuid);
                continue;
            }
            Quest quest = questOpt.get();

            Entity giver = level.getEntity(giverUuid);
            EntityQuestComponent component = giver != null ? QuestEntityAccess.getEntityQuestComponent(giver) : null;
            if (component != null) {
                component.getActiveQuest(playerId)
                        .filter(active -> active.questId().equals(quest.id()))
                        .ifPresent(active -> mergeHigherProgress(progress, active.progress()));
            }

            if (!applyKillToProgress(player, killed, damageSource, level, quest, progress)) continue;

            playerData.setProgressForEntity(giverUuid, progress);
            if (component != null && component.hasActiveQuest(playerId)) {
                QuestEntityAccess.setEntityQuestComponent(giver, component.withUpdatedProgress(playerId, progress));
            }
            updated.add(new Updated(giverUuid, quest, progress));
            QuestAPI.LOGGER.debug("Updated kill progress for player {} on quest {} (giver {} {})",
                    player.getName().getString(), quest.id(), giverUuid, giver != null ? "loaded" : "unloaded");
        }

        if (updated.isEmpty()) return;
        QuestEntityAccess.setPlayerData(player, playerData);

        for (Updated u : updated) {
            QuestEventHandler.syncProgressToClient(player, u.giverUuid(), u.progress());
            QuestEventHandler.checkQuestCompletion(player, u.giverUuid(), u.quest(), u.progress());
        }
    }

    private static void mergeHigherProgress(QuestProgress target, QuestProgress other) {
        for (Map.Entry<Integer, Integer> e : other.getAllTaskProgress().entrySet()) {
            if (e.getValue() > target.getTaskProgress(e.getKey())) {
                target.setTaskProgress(e.getKey(), e.getValue());
            }
        }
    }

    private static boolean applyKillToProgress(ServerPlayer player, LivingEntity killed, DamageSource damageSource,
                                               ServerLevel level, Quest quest, QuestProgress progress) {
        boolean progressUpdated = false;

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
                if (dropTask.matchesKill(killed, damageSource, level) && quest.isTaskUnlocked(progress, i)) {
                    int currentProgress = progress.getTaskProgress(i);
                    int heldCount = dropTask.countHeldOrNearby(player);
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

        return progressUpdated;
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

    private static void checkNearbyQuestEntities(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        UUID playerId = player.getUUID();

        Set<UUID> syncedEntities = SYNCED_ENTITIES_PER_PLAYER.computeIfAbsent(playerId, k -> new HashSet<>());

        AABB searchBox = player.getBoundingBox().inflate(com.qeapi.config.QuestAPIFunctionalConfig.get().entity_sync_radius);
        List<Entity> nearbyEntities = level.getEntities(player, searchBox, entity -> {
            EntityQuestComponent component = QuestEntityAccess.getOrCreateComponent(entity);
            if (component != null) {
                return true;
            }
            if (entity instanceof Villager) {
                return true;
            }
            ResourceLocation entityTypeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            return !EntityQuestAssignmentManager.getAssignmentsForEntity(entityTypeId).isEmpty();
        });

        Set<UUID> currentlyNearby = new HashSet<>();
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        Set<UUID> hiddenMarkers = MARKER_HIDDEN_PER_PLAYER.computeIfAbsent(playerId, k -> new HashSet<>());
        Set<UUID> enragedGivers = ENRAGED_PER_PLAYER.computeIfAbsent(playerId, k -> new HashSet<>());

        for (Entity entity : nearbyEntities) {
            UUID entityUuid = entity.getUUID();
            currentlyNearby.add(entityUuid);

            boolean markerHidden = entity instanceof com.qeapi.api.QuestEntity qe && !qe.shouldShowQuestMarker();
            if (markerHidden != hiddenMarkers.contains(entityUuid)) {
                syncedEntities.remove(entityUuid);
                if (markerHidden) hiddenMarkers.add(entityUuid); else hiddenMarkers.remove(entityUuid);
            }

            EntityQuestComponent currentComponent = QuestEntityAccess.getEntityQuestComponent(entity);
            boolean enraged = currentComponent != null && currentComponent.isOnCooldown(playerId);
            if (enraged != enragedGivers.contains(entityUuid)) {
                syncedEntities.remove(entityUuid);
                if (enraged) enragedGivers.add(entityUuid); else enragedGivers.remove(entityUuid);
            }

            if (!syncedEntities.contains(entityUuid)) {
                EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);

                if (component != null && component.isNoQuestMarker()) {
                    syncedEntities.add(entityUuid);
                    continue;
                }

                if (component == null) {
                    component = tryAssignQuestPool(entity, level);
                    if (component != null) {
                        QuestEntityAccess.setEntityQuestComponent(entity, component);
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
                    component = forgetUnknownCompletions(entity, component, playerId, playerData);

                    if (component.hasActiveQuest(playerId) && playerData.getProgressForEntity(entityUuid).isEmpty()) {
                        component = component.withoutActiveQuest(playerId);
                        QuestEntityAccess.setEntityQuestComponent(entity, component);
                    }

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
                                    QuestEntityAccess.setEntityQuestComponent(entity, updated);
                                    component = updated;
                                    QuestAPI.LOGGER.debug("Synced progress from PlayerQuestData to EntityQuestComponent for entity {}",
                                            entityUuid);
                                }
                            }
                        }
                    }

                    boolean hasActiveQuest = component.hasActiveQuest(playerId);

                    // Bring-item progress isn't tracked incrementally, refresh it or completion reads stale progress.
                    if (hasActiveQuest) {
                        List<QuestPool> refreshPools = component.getAllQuestPools();
                        if (!refreshPools.isEmpty()) {
                            component = QuestServerNetworking.checkAndUpdateBringItemProgress(player, entity, component, refreshPools.get(0));
                        }

                        if (playerData != null) {
                            playerData.recordEntityLocation(entity);
                            QuestEntityAccess.setPlayerData(player, playerData);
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
                            availableQuests = QuestServerNetworking.getAvailableQuestsForPlayer(pools, component, player, entity);
                            Set<ResourceLocation> settled = QuestEntityAccess.getSettledQuests(player, entity.getUUID(), component);
                            allQuestsCompleted = !availableQuests.isEmpty() && availableQuests.stream()
                                    .allMatch(q -> settled.contains(q.id()));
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

                    QuestServerNetworking.sendSyncEntityQuests(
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
                                    hasActiveQuest, isQuestComplete, allQuestsCompleted, availableQuests),
                            markerHidden
                    );

                    syncedEntities.add(entityUuid);
                    QuestAPI.LOGGER.debug("Sent quest sync for entity {} to player {}, active={}, complete={}",
                            entityUuid, player.getName().getString(), hasActiveQuest, isQuestComplete);
                }
            } else {
                EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
                if (component != null && !component.isNoQuestMarker() && component.hasActiveQuest(playerId) && playerData != null) {
                    playerData.recordEntityLocation(entity);
                    QuestEntityAccess.setPlayerData(player, playerData);
                }

                // bring_item completion is live and can flip back to false, so it is resynced every tick.
                if (component != null && !component.isNoQuestMarker() && component.hasActiveQuest(playerId)
                        && hasActiveBringItemTask(component, playerId)) {
                    List<QuestPool> refreshPools = component.getAllQuestPools();
                    if (!refreshPools.isEmpty()) {
                        component = QuestServerNetworking.checkAndUpdateBringItemProgress(player, entity, component, refreshPools.get(0));
                    }

                    boolean isQuestComplete = checkQuestCompletion(player, component);
                    Optional<Component> overworldFinishedText = isQuestComplete
                            ? resolveOverworldFinishedText(component, player, entity)
                            : Optional.empty();

                    QuestServerNetworking.sendSyncEntityQuests(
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
                                    true, isQuestComplete, false, List.of()),
                            markerHidden
                    );
                }
            }
        }

        syncedEntities.retainAll(currentlyNearby);
        hiddenMarkers.retainAll(currentlyNearby);
        enragedGivers.retainAll(currentlyNearby);
    }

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

    private static void checkDeliveryTargets(ServerPlayer player) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        UUID playerId = player.getUUID();
        Set<UUID> synced = SYNCED_DELIVERY_TARGETS_PER_PLAYER.computeIfAbsent(playerId, k -> new HashSet<>());
        if ((playerData == null || playerData.isEmpty()) && synced.isEmpty()) {
            return;
        }

        ServerLevel level = player.serverLevel();
        Set<UUID> currentlyNearby = new HashSet<>();
        AABB searchBox = player.getBoundingBox().inflate(com.qeapi.config.QuestAPIFunctionalConfig.get().entity_sync_radius);

        if (playerData != null) for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            List<UUID> pendingTargets = playerData.getPendingDeliveryTargets(entry.getKey());
            if (pendingTargets.isEmpty()) continue;

            QuestProgress progress = entry.getValue();
            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            for (int i = 0; i < questOpt.get().tasks().size(); i++) {
                QuestTask task = questOpt.get().tasks().get(i);
                if (!(task instanceof com.qeapi.quest.task.DeliverItemTask deliverTask)) continue;
                if (progress.getTaskProgress(i) >= deliverTask.getTargetAmount()) continue;

                for (UUID targetUuid : pendingTargets) {
                    Entity found = level.getEntity(targetUuid);
                    if (found == null || !searchBox.intersects(found.getBoundingBox())) continue;

                    currentlyNearby.add(targetUuid);
                    if (synced.add(targetUuid)) {
                        QuestServerNetworking.sendSyncDeliveryTarget(player, found.getId(), targetUuid, true,
                                deliverTask.itemId(), deliverTask.questItem());
                    }
                }
            }
        }

        synced.removeIf(targetUuid -> {
            if (currentlyNearby.contains(targetUuid)) return false;
            QuestServerNetworking.sendSyncDeliveryTarget(player, -1, targetUuid, false, Optional.empty(), Optional.empty());
            return true;
        });
    }

    private static EntityQuestComponent forgetUnknownCompletions(Entity entity, EntityQuestComponent component,
                                                                 UUID playerId, PlayerQuestData playerData) {
        if (component.getCompletedQuests(playerId).stream().allMatch(playerData::hasClaimedQuest)) return component;
        EntityQuestComponent updated = component.withoutCompletedQuests(playerId).withoutChosenQuestGroup(playerId);
        QuestEntityAccess.setEntityQuestComponent(entity, updated);
        return updated;
    }

    private static final int MAX_KILL_TARGETS = 64;

    private static void checkKillTargets(ServerPlayer player) {
        List<EntityKillTask> openTasks = new ArrayList<>();
        for (QuestProgress progress : QuestEntityAccess.getPlayerData(player).getAllProgress().values()) {
            Quest quest = QuestManager.getQuest(progress.getQuestId()).orElse(null);
            if (quest == null || quest.isComplete(progress)) continue;
            for (int i = 0; i < quest.tasks().size(); i++) {
                if (quest.tasks().get(i) instanceof EntityKillTask killTask
                        && progress.getTaskProgress(i) < killTask.getTargetAmount()
                        && quest.isTaskUnlocked(progress, i)) {
                    openTasks.add(killTask);
                }
            }
        }

        Set<UUID> previous = KILL_TARGETS_PER_PLAYER.getOrDefault(player.getUUID(), Set.of());
        Set<UUID> targets = new HashSet<>();
        if (!openTasks.isEmpty()) {
            ServerLevel level = player.serverLevel();
            AABB searchBox = player.getBoundingBox().inflate(com.qeapi.config.QuestAPIFunctionalConfig.get().entity_sync_radius);
            level.getEntitiesOfClass(LivingEntity.class, searchBox, mob -> !(mob instanceof Player) && mob.isAlive()).stream()
                    .sorted(Comparator.comparingDouble((LivingEntity mob) -> player.distanceToSqr(mob)))
                    .filter(mob -> openTasks.stream().anyMatch(task -> task.matchesTarget(mob, level)))
                    .limit(MAX_KILL_TARGETS)
                    .forEach(mob -> targets.add(mob.getUUID()));
        }
        if (targets.equals(previous)) return;
        KILL_TARGETS_PER_PLAYER.put(player.getUUID(), targets);
        QuestServerNetworking.send(player, new com.qeapi.network.packet.SyncKillTargetsPacket(List.copyOf(targets)));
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
    }}
