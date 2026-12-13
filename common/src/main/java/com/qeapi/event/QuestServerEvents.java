package com.qeapi.event;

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

// Server-side quest logic shared by both loaders. The loaders forward their events here.
public final class QuestServerEvents {

    private QuestServerEvents() {}

    // entities each player has already received a sync packet for
    private static final Map<UUID, Set<UUID>> SYNCED_ENTITIES_PER_PLAYER = new HashMap<>();

    // same "sync once while nearby" shape as SYNCED_ENTITIES_PER_PLAYER, keyed by the resolved delivery target's UUID instead of a quest giver's
    private static final Map<UUID, Set<UUID>> SYNCED_DELIVERY_TARGETS_PER_PLAYER = new HashMap<>();

    // QuestEntity givers last synced with a hidden marker, per player; a flip forces a re-sync
    private static final Map<UUID, Set<UUID>> MARKER_HIDDEN_PER_PLAYER = new HashMap<>();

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

    // Wires the common handlers. Called once by each loader during init.
    public static void init() {
        // see QuestEventHandler.progressSyncHandler for why this exists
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
        if (server.getTickCount() % 20 != 0) return; // once a second is enough

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            checkNearbyQuestEntities(player);
            checkDeliveryTargets(player);
        }
        com.qeapi.event.QuestWorldTicker.tickSecond(server);
    }

    // structure-distance cache is keyed by chunk coords only, not world seed - clear it on stop so a later world in the same JVM can't reuse stale positions
    public static void onServerStopping() {
        com.qeapi.util.StructureDistanceUtil.clearCache();
        QuestGiverFocus.clear();
        com.qeapi.event.QuestWorldTicker.reset();
    }

    // returns false if the entity must not stay in the level (an orphaned quest mob)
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
    }

    // forces every quest giver to re-sync to this player on the next scan (e.g. after /quest_api reset_all_data)
    public static void forgetSyncedFor(UUID playerUuid) {
        SYNCED_ENTITIES_PER_PLAYER.remove(playerUuid);
    }

    public static void onPlayerDisconnect(UUID playerUuid) {
        SYNCED_ENTITIES_PER_PLAYER.remove(playerUuid);
        MARKER_HIDDEN_PER_PLAYER.remove(playerUuid);
        QuestGiverFocus.releasePlayer(playerUuid);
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
    }

    // never cancels the attack, only applies the hit cooldown
    public static void onAttackEntity(Player player, Entity entity) {
        if (player.level().isClientSide()) {
            return;
        }

        if (!(entity instanceof Villager) && !(entity instanceof WanderingTrader)) {
            return;
        }

        if (!com.qeapi.config.QuestAPIFunctionalConfig.get().hit_cooldown_enabled) {
            return;
        }

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null || component.isNoQuestMarker()) {
            return;
        }

        UUID playerId = player.getGameProfile().getId();

        if (component.isOnCooldown(playerId)) {
            return;
        }

        int cooldownMinutes = com.qeapi.config.QuestAPIFunctionalConfig.get().hit_cooldown_minutes;

        // penalty applies regardless of whether the player had an active quest
        boolean hasActiveQuest = component.hasActiveQuest(playerId);
        EntityQuestComponent updated = component.withCooldown(playerId, cooldownMinutes * 60_000L);
        QuestEntityAccess.setEntityQuestComponent(entity, updated);

        if (player instanceof ServerPlayer serverPlayer) {
            if (hasActiveQuest) {
                PlayerQuestData playerData = QuestEntityAccess.getPlayerData(serverPlayer);
                com.qeapi.event.QuestEventHandler.endQuest(serverPlayer, playerData, entity.getUUID());
                QuestEntityAccess.setPlayerData(serverPlayer, playerData);
            }

            Set<UUID> syncedEntities = SYNCED_ENTITIES_PER_PLAYER.get(playerId);
            if (syncedEntities != null) {
                syncedEntities.remove(entity.getUUID());
            }

            QuestServerNetworking.sendSyncEntityQuests(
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

            QuestEventHandler.sendHudMessage(serverPlayer, Component.translatable(
                    "hud.quest_api.quest_entity_enraged",
                    com.qeapi.util.EntityNameResolver.resolve(entity), cooldownMinutes), 0xFF5555, 10);
        }

        QuestAPI.LOGGER.debug("Player {} hit quest villager - cooldown applied (had active quest: {})",
                player.getName().getString(), hasActiveQuest);
    }

    // PASS lets the vanilla interaction run, SUCCESS consumes it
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
            // unemployed (NONE) and nitwit villagers have no trade GUI, so they open the quest GUI directly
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

        if (player instanceof ServerPlayer serverPlayer && component.isOnCooldown(serverPlayer.getUUID())) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            openQuestGuiForPlayer(serverPlayer, entity, component);
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    // separate from onEntityInteract - fires on any entity, checking whether it's a resolved deliver_item target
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
                PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
                if (playerData != null) {
                    com.qeapi.event.QuestEventHandler.endQuest(player, playerData, entityUuid);
                    QuestEntityAccess.setPlayerData(player, playerData);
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

    // PlayerQuestData holds every active quest, loaded giver or not, so it drives the kill credit.
    // A loaded giver's copy can be ahead of it (or behind, if progress was made while it was unloaded),
    // so both are merged per task before the kill is counted and both get the result.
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

    // true if the kill changed the progress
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
                    // self-heal against a lost item - see ConditionalDropLootSupport.tryGrant. Persisted even
                    // if the drop_chance roll below misses, so it isn't left stale.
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

    // also syncs progress from PlayerQuestData back into EntityQuestComponent for entities returning into range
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
                return true; // villagers can always get a quest assignment
            }
            ResourceLocation entityTypeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            return !EntityQuestAssignmentManager.getAssignmentsForEntity(entityTypeId).isEmpty();
        });

        Set<UUID> currentlyNearby = new HashSet<>();
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        Set<UUID> hiddenMarkers = MARKER_HIDDEN_PER_PLAYER.computeIfAbsent(playerId, k -> new HashSet<>());

        for (Entity entity : nearbyEntities) {
            UUID entityUuid = entity.getUUID();
            currentlyNearby.add(entityUuid);

            // QuestEntity marker visibility can change any time (e.g. day/night); re-sync when it flips
            boolean markerHidden = entity instanceof com.qeapi.api.QuestEntity qe && !qe.shouldShowQuestMarker();
            if (markerHidden != hiddenMarkers.contains(entityUuid)) {
                syncedEntities.remove(entityUuid);
                if (markerHidden) hiddenMarkers.add(entityUuid); else hiddenMarkers.remove(entityUuid);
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
                    // the quest ended while this giver was unloaded (e.g. its delivery target got lost), so the giver drops it too
                    if (component.hasActiveQuest(playerId) && playerData.getProgressForEntity(entityUuid).isEmpty()) {
                        component = component.withoutActiveQuest(playerId);
                        QuestEntityAccess.setEntityQuestComponent(entity, component);
                    }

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
                                    QuestEntityAccess.setEntityQuestComponent(entity, updated);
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
                            component = QuestServerNetworking.checkAndUpdateBringItemProgress(player, entity, component, refreshPools.get(0));
                        }

                        // opportunistic refresh for the Active Quest screen, since this entity is already in range of this proximity scan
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
                // already synced this window, but the giver's location/name/profession snapshot for the
                // Journal is still worth refreshing every tick this entity stays in range - otherwise a
                // profession change (or any other post-accept entity change) never reaches the Journal
                // for as long as the player stays near the giver without ever leaving sync range
                EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
                if (component != null && !component.isNoQuestMarker() && component.hasActiveQuest(playerId) && playerData != null) {
                    playerData.recordEntityLocation(entity);
                    QuestEntityAccess.setPlayerData(player, playerData);
                }

                // bring_item completion is live and can flip back to false, unlike every other task's monotonic progress - resync it every tick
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

        syncedEntities.retainAll(currentlyNearby); // entities no longer nearby get re-synced when they come back
        hiddenMarkers.retainAll(currentlyNearby);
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
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        UUID playerId = player.getUUID();
        Set<UUID> synced = SYNCED_DELIVERY_TARGETS_PER_PLAYER.computeIfAbsent(playerId, k -> new HashSet<>());
        // no quest left: still run the removeIf below, so markers of a just-ended last quest go away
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
                if (progress.getTaskProgress(i) >= deliverTask.getTargetAmount()) continue; // already delivered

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

        // also takes the icon off targets of a dismissed or cancelled quest
        synced.removeIf(targetUuid -> {
            if (currentlyNearby.contains(targetUuid)) return false;
            QuestServerNetworking.sendSyncDeliveryTarget(player, -1, targetUuid, false, Optional.empty(), Optional.empty());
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
    }}
