package com.qeapi.network;

import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.QuestManager;
import com.qeapi.network.packet.*;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestPool;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.task.BringItemTask;
import com.qeapi.quest.task.FindStructureTask;
import com.qeapi.quest.task.QuestLineChoiceTask;
import com.qeapi.quest.task.QuestTask;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.AbstractVillager;

public final class QuestServerNetworking {

    private QuestServerNetworking() {}

    private static BiConsumer<ServerPlayer, CustomPacketPayload> sender;

    public static void setSender(BiConsumer<ServerPlayer, CustomPacketPayload> packetSender) {
        sender = packetSender;
    }

    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (sender != null) sender.accept(player, payload);
    }

    public static void handleAcceptQuest(ServerPlayer player, AcceptQuestPacket packet) {
        QuestAPI.LOGGER.debug("Player {} accepting quest {} from entity {}",
                player.getName().getString(), packet.questId(), packet.entityId());

        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) {
            QuestAPI.LOGGER.warn("Entity {} not found for quest accept", packet.entityId());
            return;
        }
        if (!checkInRange(player, entity)) return;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) {
            QuestAPI.LOGGER.warn("Entity {} has no quest component attached", packet.entityId());
            return;
        }

        UUID playerId = player.getUUID();
        UUID entityId = entity.getUUID();

        if (refuseWhileOnCooldown(player, component)) {
            return;
        }

        if (component.hasActiveQuest(playerId)) {
            player.sendSystemMessage(Component.translatable("message.quest_api.already_has_quest")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        List<QuestPool> allPools = component.getAllQuestPools();
        if (allPools.isEmpty()) {
            QuestAPI.LOGGER.warn("No quest pools found for {}", component.questPoolId());
            return;
        }

        Quest quest = null;
        for (QuestPool pool : allPools) {
            quest = findQuestInPool(pool, packet.questId());
            if (quest != null) break;
        }
        if (quest == null) {
            QuestAPI.LOGGER.warn("Quest {} not found in pools for {}", packet.questId(), component.questPoolId());
            return;
        }

        if (!quest.meetsRequirements(player)) {
            player.sendSystemMessage(Component.translatable("message.quest_api.requirements_not_met")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        ResourceLocation requestedQuest = quest.id();
        boolean offered = getAvailableQuestsForPlayer(allPools, component, player, entity).stream()
                .anyMatch(available -> available.id().equals(requestedQuest));
        if (!offered) {
            player.sendSystemMessage(Component.translatable("message.quest_api.not_offered")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (com.qeapi.event.QuestEventHandler.isTierLocked(allPools, component, player, entity.getUUID(), quest)) {
            player.sendSystemMessage(Component.translatable("message.quest_api.requirements_not_met")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        if (QuestEntityAccess.getPlayerData(player).getFailedQuestIds(entityId).contains(requestedQuest)) {
            player.sendSystemMessage(Component.translatable("message.quest_api.already_failed")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        if (com.qeapi.api.QuestEntityAccess.isLineRootQuest(quest)) {
            PlayerQuestData rootPlayerData = QuestEntityAccess.getPlayerData(player);
            PlayerQuestData.LineSelectionState lineState = rootPlayerData.getLineSelection(entityId);
            if (!lineState.acceptedRoots().contains(quest.id())) {
                rootPlayerData.setLineSelection(entityId, lineState.withAcceptedRoot(quest.id()));
                QuestEntityAccess.setPlayerData(player, rootPlayerData);
            }

            refreshQuestMenu(player, packet.entityId(), component, allPools, entity);
            return;
        }

        if (component.hasCompletedQuest(playerId, packet.questId())) {
            long completedAt = component.getCompletionDayTime(playerId, packet.questId());
            long currentDayTime = player.serverLevel().getDayTime();
            if (!quest.isDueForRepeat(completedAt, currentDayTime)) {
                player.sendSystemMessage(Component.translatable("message.quest_api.already_completed")
                        .withStyle(ChatFormatting.YELLOW));
                return;
            }
        }

        EntityQuestComponent updatedComponent = component.withActiveQuest(
                playerId,
                EntityQuestComponent.ActiveQuestData.create(packet.questId())
        );
        QuestEntityAccess.setEntityQuestComponent(entity, updatedComponent);

        // one-way: once accepted from, this giver is protected from despawning for good, even after every quest with it wraps up
        if (entity instanceof net.minecraft.world.entity.Mob mob) {
            mob.setPersistenceRequired();
        }

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        playerData.startQuest(entity.getUUID(), packet.questId());
        playerData.recordEntityLocation(entity);
        QuestEntityAccess.setPlayerData(player, playerData);

        if (!com.qeapi.event.QuestEventHandler.resolveDeliveryTargetIfNeeded(player, entity, quest)) {
            com.qeapi.api.QuestEntityAccess.dismissQuest(player, entity);
            player.sendSystemMessage(Component.translatable("message.quest_api.no_delivery_target")
                    .withStyle(ChatFormatting.RED));
            refreshQuestMenu(player, packet.entityId(), component, allPools, entity);
            return;
        }
        com.qeapi.event.QuestEventHandler.grantStructureMapIfNeeded(player, quest);
        com.qeapi.event.QuestEventHandler.playAcceptSound(player, quest, component);

        QuestPool primaryPool = allPools.get(0);
        EntityQuestComponent finalComponent = checkAndUpdateBringItemProgress(player, entity, updatedComponent, primaryPool);

        refreshQuestMenu(player, packet.entityId(), finalComponent, allPools, entity);

        QuestAPI.LOGGER.debug("Player {} accepted quest {} from entity {}",
                player.getName().getString(), packet.questId(), packet.entityId());
    }

    public static void handleDismissQuest(ServerPlayer player, DismissQuestPacket packet) {
        QuestAPI.LOGGER.debug("Player {} dismissing quest from entity {}",
                player.getName().getString(), packet.entityId());

        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) {
            QuestAPI.LOGGER.warn("Entity {} not found for quest dismiss", packet.entityId());
            return;
        }
        if (!checkInRange(player, entity)) return;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) {
            return;
        }

        UUID playerId = player.getUUID();
        UUID entityId = entity.getUUID();

        if (!component.hasActiveQuest(playerId)) {
            return;
        }

        Optional<ResourceLocation> dismissedQuestId = component.getActiveQuest(playerId).map(EntityQuestComponent.ActiveQuestData::questId);

        EntityQuestComponent updatedComponent = component.withoutActiveQuest(playerId);
        QuestEntityAccess.setEntityQuestComponent(entity, updatedComponent);

        List<QuestPool> allPools = component.getAllQuestPools();

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData != null) {
            com.qeapi.event.QuestEventHandler.endQuest(player, playerData, entity.getUUID());

            Quest dismissedQuest = null;
            for (QuestPool pool : allPools) {
                dismissedQuest = findQuestInPool(pool, dismissedQuestId.orElse(null));
                if (dismissedQuest != null) break;
            }
            if (dismissedQuest != null && dismissedQuest.questLine().isPresent()) {
                UUID entityUuid = entity.getUUID();
                playerData.setLineSelection(entityUuid, playerData.getLineSelection(entityUuid).withoutActiveLine());
            }

            QuestEntityAccess.setPlayerData(player, playerData);
        }


        if (!allPools.isEmpty()) {
            refreshQuestMenu(player, packet.entityId(), updatedComponent, allPools, entity);
        }

        QuestAPI.LOGGER.debug("Player {} dismissed quest from entity {}",
                player.getName().getString(), packet.entityId());
    }

    public static void handleDismissJournalQuest(ServerPlayer player, DismissJournalQuestPacket packet) {
        if (!com.qeapi.event.QuestEventHandler.abandonQuest(player, packet.entityUuid())) return;

        handleRequestJournal(player);

        QuestAPI.LOGGER.debug("Player {} dismissed quest from entity {} via the Journal",
                player.getName().getString(), packet.entityUuid());
    }

    public static void handleToggleFavoriteQuest(ServerPlayer player, ToggleFavoriteQuestPacket packet) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData == null) {
            playerData = new PlayerQuestData();
        }
        playerData.pruneFavorites(id -> QuestManager.getQuest(id).isPresent());
        int max = Math.max(0, com.qeapi.config.QuestAPIFunctionalConfig.get().journal_max_favorites);
        if (!playerData.toggleFavoriteQuest(packet.entityUuid(), packet.questId(), max)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component
                    .translatable("message.quest_api.favorite_limit_reached")
                    .withStyle(net.minecraft.ChatFormatting.RED));
        }
        QuestEntityAccess.setPlayerData(player, playerData);
        handleRequestJournal(player);
    }

    public static void handleToggleTrackQuest(ServerPlayer player, com.qeapi.network.packet.ToggleTrackQuestPacket packet) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData == null) {
            playerData = new PlayerQuestData();
        }
        if (playerData.isTrackedQuest(packet.entityUuid(), packet.questId())) {
            playerData.clearTrackedQuest();
        } else if (playerData.getProgressForEntity(packet.entityUuid())
                .map(progress -> progress.getQuestId().equals(packet.questId())).orElse(false)) {
            playerData.setTrackedQuest(packet.entityUuid(), packet.questId());
        }
        QuestEntityAccess.setPlayerData(player, playerData);
        com.qeapi.quest.tracking.QuestTracking.sync(player);
        handleRequestJournal(player);
    }

    public static void handleTeleportToJournalGiver(ServerPlayer player, TeleportToJournalGiverPacket packet) {
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimKey =
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, packet.dimension());
        net.minecraft.server.level.ServerLevel level = player.getServer().getLevel(dimKey);
        if (level == null) {
            QuestAPI.LOGGER.debug("Journal teleport for entity {} failed - dimension not loaded", packet.entityUuid());
            return;
        }

        Entity entity = level.getEntity(packet.entityUuid());
        if (entity == null) {
            QuestAPI.LOGGER.debug("Journal teleport for entity {} failed - giver not loaded", packet.entityUuid());
            return;
        }

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData == null) {
            return;
        }

        // re-validate server-side - never trust the client's decision to show the button as the only gate
        Optional<ResourceLocation> activeQuestId = playerData.getActiveQuestId(entity.getUUID());
        if (activeQuestId.isEmpty()) {
            return;
        }
        Optional<Quest> questOpt = QuestManager.getQuest(activeQuestId.get());
        Optional<QuestProgress> progress = playerData.getProgressForEntity(entity.getUUID());
        if (questOpt.isEmpty() || progress.isEmpty()) {
            return;
        }
        if (!computeTeleportAvailable(player, questOpt.get(), progress.get())) {
            return;
        }

        Optional<com.qeapi.util.EntityTeleportUtil.TeleportSpot> spot =
                com.qeapi.util.EntityTeleportUtil.findSafeSpotNearEntity(level, entity);
        if (spot.isEmpty()) {
            QuestAPI.LOGGER.debug("Journal teleport for entity {} failed - no safe spot found nearby", packet.entityUuid());
            return;
        }

        BlockPos pos = spot.get().pos();
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                java.util.Set.of(), spot.get().yaw(), player.getXRot());
    }

    public static void handleClaimRewards(ServerPlayer player, ClaimRewardsPacket packet) {
        QuestAPI.LOGGER.debug("Player {} claiming rewards from entity {}",
                player.getName().getString(), packet.entityId());

        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) {
            QuestAPI.LOGGER.warn("Entity {} not found for reward claim", packet.entityId());
            return;
        }
        if (!checkInRange(player, entity)) return;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) {
            return;
        }

        UUID playerId = player.getUUID();
        UUID entityId = entity.getUUID();

        Optional<EntityQuestComponent.ActiveQuestData> activeQuestOpt = component.getActiveQuest(playerId);
        if (activeQuestOpt.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.quest_api.no_active_quest")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        if (refuseWhileOnCooldown(player, component)) {
            return;
        }

        EntityQuestComponent.ActiveQuestData activeQuest = activeQuestOpt.get();

        QuestAPI.LOGGER.debug("Claim rewards: Active quest {} with entity progress {}",
                activeQuest.questId(), activeQuest.progress().getAllTaskProgress());

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData != null) {
            Optional<QuestProgress> playerProgress = playerData.getProgressForEntity(entity.getUUID());
            if (playerProgress.isPresent()) {
                QuestProgress pp = playerProgress.get();
                QuestAPI.LOGGER.debug("Player data has progress: {}", pp.getAllTaskProgress());

                Map<Integer, Integer> entityTaskProgress = activeQuest.progress().getAllTaskProgress();
                Map<Integer, Integer> playerTaskProgress = pp.getAllTaskProgress();

                boolean needsSync = false;
                for (Map.Entry<Integer, Integer> e : playerTaskProgress.entrySet()) {
                    int entityValue = entityTaskProgress.getOrDefault(e.getKey(), 0);
                    if (e.getValue() > entityValue) {
                        needsSync = true;
                        break;
                    }
                }

                if (needsSync) {
                    QuestAPI.LOGGER.debug("Syncing player progress to entity component");
                    EntityQuestComponent updatedComponent = component.withUpdatedProgress(playerId, pp);
                    QuestEntityAccess.setEntityQuestComponent(entity, updatedComponent);
                    component = updatedComponent;
                    activeQuest = component.getActiveQuest(playerId).orElse(activeQuest);
                }
            }
        }

        List<QuestPool> allPools = component.getAllQuestPools();
        if (allPools.isEmpty()) {
            QuestAPI.LOGGER.warn("No quest pools found for claim");
            return;
        }

        Quest quest = null;
        QuestPool questPool = null;
        for (QuestPool pool : allPools) {
            quest = findQuestInPool(pool, activeQuest.questId());
            if (quest != null) {
                questPool = pool;
                break;
            }
        }
        if (quest == null) {
            QuestAPI.LOGGER.warn("Quest {} not found in pools", activeQuest.questId());
            return;
        }

        QuestProgress progress = activeQuest.progress().copy();
        QuestAPI.LOGGER.debug("Progress copy before BringItem check: {}", progress.getAllTaskProgress());

        for (int i = 0; i < quest.tasks().size(); i++) {
            QuestTask task = quest.tasks().get(i);
            if (task instanceof BringItemTask bringTask) {
                int count = quest.isTaskUnlocked(progress, i)
                        ? bringTask.countMatchingItems(player.getInventory().items) : 0;
                progress.setTaskProgress(i, count);
            }
        }

        QuestAPI.LOGGER.debug("Progress after BringItem check: {}", progress.getAllTaskProgress());

        if (!quest.isComplete(progress)) {
            QuestAPI.LOGGER.warn("Quest not complete - cannot claim rewards");
            player.sendSystemMessage(Component.translatable("message.quest_api.quest_not_complete")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        if (!quest.isValidPoolChoice(packet.poolChoices())) {
            QuestAPI.LOGGER.warn("Invalid reward pool choice from player {} for quest {}",
                    player.getName().getString(), quest.id());
            return;
        }

        if (!quest.hasValidTargetSlots(player, packet.rewardTargetSlots())
                || !quest.hasValidPoolTargetSlots(player, packet.poolChoices(), packet.poolTargetSlots())) {
            player.sendSystemMessage(Component.translatable("message.quest_api.invalid_reward_target")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        // mutates real inventory - must come after every other check, or a failed claim eats items for nothing
        com.qeapi.network.ClaimRewardsHelper.consumeBringItemTasks(player, quest, progress, packet.bringItemSlots());
        quest.grantRewards(player, entity, packet.poolChoices(), packet.rewardTargetSlots(), packet.poolTargetSlots());
        com.qeapi.event.QuestEventHandler.grantVillagerTradeXp(entity, quest.tier());
        com.qeapi.event.QuestEventHandler.playClaimEffects(player, quest, component);

        // Re-fetch, an EntityAwareReward may have written its own update during grantRewards.
        EntityQuestComponent postGrantComponent = QuestEntityAccess.getEntityQuestComponent(entity);
        if (postGrantComponent == null) {
            postGrantComponent = component;
        }
        EntityQuestComponent updatedComponent = postGrantComponent.withCompletedQuest(playerId, activeQuest.questId(),
                player.serverLevel().getDayTime());
        QuestEntityAccess.setEntityQuestComponent(entity, updatedComponent);
        com.qeapi.api.QuestEntityAccess.recordQuestCompletionHistory(player, entity, quest);
        com.qeapi.api.QuestEntityAccess.resolveQuestLineIfNeeded(player, entity, updatedComponent, quest);

        // checkNearbyQuestEntities only syncs once per presence in range, so the marker needs this to refresh after claiming.
        QuestEntityAccess.forceResyncNearbyPlayers(entity);

        com.qeapi.advancement.QuestCompleteTrigger.INSTANCE.trigger(player, activeQuest.questId());

        playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData != null) {
            com.qeapi.event.QuestEventHandler.endQuest(player, playerData, entity.getUUID());
            QuestEntityAccess.setPlayerData(player, playerData);
        }


        refreshQuestMenu(player, packet.entityId(), updatedComponent, allPools, entity);

        QuestAPI.LOGGER.debug("Player {} claimed rewards for quest {} from entity {}",
                player.getName().getString(), activeQuest.questId(), packet.entityId());
    }

    public static void handleChooseQuestLine(ServerPlayer player, ChooseQuestLinePacket packet) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) return;
        if (!checkInRange(player, entity)) return;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) return;

        List<QuestPool> allPools = component.getAllQuestPools();
        Quest root = null;
        for (QuestPool pool : allPools) {
            root = findQuestInPool(pool, packet.rootQuestId());
            if (root != null) break;
        }
        if (root == null || root.tasks().size() != 1
                || !(root.tasks().get(0) instanceof QuestLineChoiceTask lineChoiceTask)) {
            QuestAPI.LOGGER.warn("Quest {} is not a quest_line_choice root", packet.rootQuestId());
            return;
        }

        Optional<QuestLineChoiceTask.LineOption> lineOption = lineChoiceTask.findLine(packet.lineId());
        if (lineOption.isEmpty() || !lineOption.get().isAvailable()) {
            QuestAPI.LOGGER.warn("Line {} is not a valid/available choice on {}", packet.lineId(), packet.rootQuestId());
            return;
        }

        UUID entityUuid = entity.getUUID();

        // A quest_line step must use follow_quest_order: false, it unlocks off the active line, not the root's tier.
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (!validateLineRoot(player, entity, component, allPools, root, playerData.getLineSelection(entityUuid))) return;
        playerData.setLineSelection(entityUuid, playerData.getLineSelection(entityUuid).withActiveLine(packet.lineId()));
        QuestEntityAccess.setPlayerData(player, playerData);
        // If the last open step failed for good, nothing is left to claim that would resolve the line.
        QuestEntityAccess.resolveQuestLineIfDone(player, entity, component, packet.lineId());

        refreshQuestMenu(player, packet.entityId(), component, allPools, entity);
        QuestEntityAccess.forceResyncNearbyPlayers(entity);

        QuestAPI.LOGGER.debug("Player {} chose line {} for quest_line_choice root {}",
                player.getName().getString(), packet.lineId(), packet.rootQuestId());
    }

    public static void handleClaimQuestLineRoot(ServerPlayer player, ClaimQuestLineRootPacket packet) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) return;
        if (!checkInRange(player, entity)) return;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) return;

        List<QuestPool> allPools = component.getAllQuestPools();
        Quest root = null;
        for (QuestPool pool : allPools) {
            root = findQuestInPool(pool, packet.rootQuestId());
            if (root != null) break;
        }
        if (root == null || root.tasks().size() != 1
                || !(root.tasks().get(0) instanceof QuestLineChoiceTask lineChoiceTask)) {
            QuestAPI.LOGGER.warn("Quest {} is not a quest_line_choice root", packet.rootQuestId());
            return;
        }

        UUID entityUuid = entity.getUUID();
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        PlayerQuestData.LineSelectionState lineState = playerData.getLineSelection(entityUuid);

        if (lineState.claimedRoots().contains(root.id()) || !lineChoiceTask.isResolved(lineState.resolvedLines())) {
            return;
        }
        if (!validateLineRoot(player, entity, component, allPools, root, lineState)) return;

        root.grantRewards(player, entity, List.of());
        com.qeapi.event.QuestEventHandler.grantVillagerTradeXp(entity, root.tier());
        com.qeapi.event.QuestEventHandler.playClaimEffects(player, root, component);

        // Marked completed only on the real claim, so a sibling root's follow_quest_order unlocks only when this one is done.
        EntityQuestComponent updatedComponent = component.withCompletedQuest(player.getUUID(), root.id(), player.serverLevel().getDayTime());
        QuestEntityAccess.setEntityQuestComponent(entity, updatedComponent);

        playerData.recordCompletedQuest(root.id(), entity.getUUID(),
                com.qeapi.component.PlayerQuestData.QuestGiverLocation.of(entity), root.tier(), System.currentTimeMillis());
        playerData.setLineSelection(entityUuid, lineState.withClaimedRoot(root.id()));
        QuestEntityAccess.setPlayerData(player, playerData);


        refreshQuestMenu(player, packet.entityId(), updatedComponent, allPools, entity);
        QuestEntityAccess.forceResyncNearbyPlayers(entity);

        QuestAPI.LOGGER.debug("Player {} claimed quest_line_choice root reward {}",
                player.getName().getString(), packet.rootQuestId());
    }

    public static void handleCancelQuestLine(ServerPlayer player, CancelQuestLinePacket packet) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) return;
        if (!checkInRange(player, entity)) return;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) return;

        List<QuestPool> allPools = component.getAllQuestPools();
        Quest root = null;
        for (QuestPool pool : allPools) {
            root = findQuestInPool(pool, packet.rootQuestId());
            if (root != null) break;
        }
        if (root == null || root.tasks().size() != 1
                || !(root.tasks().get(0) instanceof QuestLineChoiceTask)) {
            QuestAPI.LOGGER.warn("Quest {} is not a quest_line_choice root", packet.rootQuestId());
            return;
        }

        UUID entityUuid = entity.getUUID();

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        PlayerQuestData.LineSelectionState lineState = playerData.getLineSelection(entityUuid);

        if (lineState.activeLine().isEmpty() || !lineState.activeLine().get().equals(packet.lineId())) {
            return;
        }

        playerData.setLineSelection(entityUuid, lineState.withoutActiveLine());

        EntityQuestComponent updatedComponent = clearActiveLineStep(component, allPools, player, entity, playerData, packet.lineId());

        QuestEntityAccess.setPlayerData(player, playerData);


        refreshQuestMenu(player, packet.entityId(), updatedComponent, allPools, entity);
        QuestEntityAccess.forceResyncNearbyPlayers(entity);

        QuestAPI.LOGGER.debug("Player {} canceled line {} for quest_line_choice root {}",
                player.getName().getString(), packet.lineId(), packet.rootQuestId());
    }

    public static void handleDismissQuestLineRoot(ServerPlayer player, DismissQuestLineRootPacket packet) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) return;
        if (!checkInRange(player, entity)) return;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) return;

        List<QuestPool> allPools = component.getAllQuestPools();
        Quest root = null;
        for (QuestPool pool : allPools) {
            root = findQuestInPool(pool, packet.rootQuestId());
            if (root != null) break;
        }
        if (root == null || root.tasks().size() != 1
                || !(root.tasks().get(0) instanceof QuestLineChoiceTask)) {
            QuestAPI.LOGGER.warn("Quest {} is not a quest_line_choice root", packet.rootQuestId());
            return;
        }

        UUID entityUuid = entity.getUUID();

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        PlayerQuestData.LineSelectionState lineState = playerData.getLineSelection(entityUuid);

        if (!lineState.acceptedRoots().contains(root.id()) || lineState.claimedRoots().contains(root.id())) {
            return;
        }

        EntityQuestComponent updatedComponent = component;
        if (lineState.activeLine().isPresent()) {
            updatedComponent = clearActiveLineStep(component, allPools, player, entity, playerData, lineState.activeLine().get());
        }

        playerData.setLineSelection(entityUuid, lineState.withoutActiveLine().withoutAcceptedRoot(root.id()));
        QuestEntityAccess.setPlayerData(player, playerData);


        refreshQuestMenu(player, packet.entityId(), updatedComponent, allPools, entity);
        QuestEntityAccess.forceResyncNearbyPlayers(entity);

        QuestAPI.LOGGER.debug("Player {} dismissed quest_line_choice root {}",
                player.getName().getString(), packet.rootQuestId());
    }

    private static EntityQuestComponent clearActiveLineStep(EntityQuestComponent component, List<QuestPool> allPools,
                                                              ServerPlayer player, Entity entity,
                                                              PlayerQuestData playerData, String lineId) {
        UUID playerId = player.getUUID();
        if (!component.hasActiveQuest(playerId)) return component;

        Optional<ResourceLocation> activeQuestId = component.getActiveQuest(playerId)
                .map(EntityQuestComponent.ActiveQuestData::questId);
        Quest activeStepQuest = null;
        for (QuestPool pool : allPools) {
            activeStepQuest = findQuestInPool(pool, activeQuestId.orElse(null));
            if (activeStepQuest != null) break;
        }
        if (activeStepQuest == null || activeStepQuest.questLine().isEmpty()
                || !activeStepQuest.questLine().get().equals(lineId)) {
            return component;
        }

        EntityQuestComponent updatedComponent = component.withoutActiveQuest(playerId);
        QuestEntityAccess.setEntityQuestComponent(entity, updatedComponent);
        com.qeapi.event.QuestEventHandler.endQuest(player, playerData, entity.getUUID());
        return updatedComponent;
    }

    // Building the menu runs the whole quest selection, so the packet is throttled.
    private static final int MENU_REQUEST_COOLDOWN_TICKS = 10;
    private static final Map<UUID, Long> LAST_MENU_REQUEST = new java.util.HashMap<>();

    public static void forgetPlayer(UUID playerUuid) {
        LAST_MENU_REQUEST.remove(playerUuid);
    }

    private static boolean checkInRange(ServerPlayer player, Entity entity) {
        if (com.qeapi.event.QuestEventHandler.isInGiverRange(player, entity)) return true;
        com.qeapi.event.QuestMenuTracker.close(player);
        player.displayClientMessage(Component.translatable("message.quest_api.too_far_away"), true);
        return false;
    }

    public static boolean refuseWhileOnCooldown(ServerPlayer player, EntityQuestComponent component) {
        long remainingMs = component.getRemainingCooldownMs(player.getUUID());
        if (remainingMs <= 0) return false;
        com.qeapi.event.QuestMenuTracker.close(player);
        player.displayClientMessage(Component.translatable("message.quest_api.cooldown_active",
                (int) Math.ceil(remainingMs / 60_000.0)), true);
        return true;
    }

    public static void handleRequestQuestMenu(ServerPlayer player, RequestQuestMenuPacket packet) {
        QuestAPI.LOGGER.debug("Player {} requesting quest menu for entity {}",
                player.getName().getString(), packet.entityId());

        long now = player.server.getTickCount();
        Long last = LAST_MENU_REQUEST.get(player.getUUID());
        if (last != null && now - last < MENU_REQUEST_COOLDOWN_TICKS && now >= last) return;
        LAST_MENU_REQUEST.put(player.getUUID(), now);

        // No close packet on success: the client keeps the trade screen until the quest screen replaces it.
        int openMenuId = player.containerMenu.containerId;
        player.doCloseContainer();
        if (!openRequestedQuestMenu(player, packet)) {
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerClosePacket(openMenuId));
        }
    }

    private static boolean openRequestedQuestMenu(ServerPlayer player, RequestQuestMenuPacket packet) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) {
            QuestAPI.LOGGER.warn("Entity {} not found for quest menu request", packet.entityId());
            return false;
        }
        if (!checkInRange(player, entity)) return false;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) {
            QuestAPI.LOGGER.debug("Entity {} has no quest component", packet.entityId());
            player.sendSystemMessage(Component.translatable("message.quest_api.no_quests_available")
                    .withStyle(ChatFormatting.GRAY));
            return false;
        }

        List<QuestPool> allPools = component.getAllQuestPools();
        if (allPools.isEmpty()) {
            QuestAPI.LOGGER.debug("No quest pools found for entity {}", packet.entityId());
            player.sendSystemMessage(Component.translatable("message.quest_api.no_quests_available")
                    .withStyle(ChatFormatting.GRAY));
            return false;
        }

        if (refuseWhileOnCooldown(player, component)) return false;

        List<Quest> availableQuests = getAvailableQuestsForPlayer(allPools, component, player, entity);

        sendOpenQuestMenu(player, packet.entityId(), component, availableQuests);

        QuestAPI.LOGGER.debug("Sent quest menu to player {} for entity {}",
                player.getName().getString(), packet.entityId());
        return true;
    }

    public static void handleRequestMerchantMenu(ServerPlayer player, RequestMerchantMenuPacket packet) {
        QuestAPI.LOGGER.debug("Player {} requesting merchant menu for entity {}",
                player.getName().getString(), packet.entityId());

        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) {
            QuestAPI.LOGGER.warn("Entity {} not found for merchant menu request", packet.entityId());
            return;
        }
        if (!checkInRange(player, entity)) return;

        if (!(entity instanceof AbstractVillager villager)) {
            QuestAPI.LOGGER.warn("Entity {} is not a merchant", packet.entityId());
            return;
        }

        if ((villager.isTrading() && villager.getTradingPlayer() != player) || villager.isBaby() || villager.isSleeping()) {
            return;
        }
        com.qeapi.event.QuestGiverFocus.release(villager.getUUID());

        villager.setTradingPlayer(player);

        java.util.OptionalInt containerId = player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (id, playerInventory, playerEntity) ->
                    new net.minecraft.world.inventory.MerchantMenu(id, playerInventory, villager),
                villager.getDisplayName()
        ));

        if (containerId.isPresent()) {
            int villagerLevel = 1;
            int villagerXp = 0;
            boolean showProgressBar = false;
            boolean canRestock = false;

            if (villager instanceof net.minecraft.world.entity.npc.Villager v) {
                villagerLevel = v.getVillagerData().getLevel();
                villagerXp = v.getVillagerXp();
                showProgressBar = true;
                canRestock = true;
            }

            player.sendMerchantOffers(
                    containerId.getAsInt(),
                    villager.getOffers(),
                    villagerLevel,
                    villagerXp,
                    showProgressBar,
                    canRestock
            );
        }

        QuestAPI.LOGGER.debug("Opened merchant menu for player {} with entity {}",
                player.getName().getString(), packet.entityId());
    }

    private static boolean computeTeleportAvailable(ServerPlayer player, Quest quest, QuestProgress progress) {
        boolean devEnv = com.qeapi.compat.ModCompatUtil.isDevelopmentEnvironment();
        if (!devEnv && !com.qeapi.config.QuestAPIFunctionalConfig.get().teleport_to_quest_entity_enabled) {
            return false;
        }
        if (devEnv || player.isCreative()) {
            return true;
        }
        if (!quest.isComplete(progress)) {
            return false;
        }
        for (com.qeapi.quest.requirement.QuestRequirement requirement : quest.requirements()) {
            if (!requirement.isMet(player)) {
                return false;
            }
        }
        return true;
    }

    public static void handleRequestJournal(ServerPlayer player) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        List<JournalEntry> entries = new java.util.ArrayList<>();

        if (playerData != null) {
            if (playerData.pruneFavorites(id -> QuestManager.getQuest(id).isPresent())) {
                QuestEntityAccess.setPlayerData(player, playerData);
            }
            boolean showCoords = com.qeapi.config.QuestAPIFunctionalConfig.get().show_quest_coordinates || player.isCreative();

            for (Map.Entry<UUID, QuestProgress> e : playerData.getAllProgress().entrySet()) {
                UUID entityUuid = e.getKey();
                QuestProgress progress = e.getValue();

                Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
                if (questOpt.isEmpty()) continue;

                Optional<PlayerQuestData.QuestGiverLocation> locOpt = playerData.getEntityLocation(entityUuid);
                JournalEntry.GiverLocation location = locOpt
                        .map(loc -> new JournalEntry.GiverLocation(loc.entityType(), loc.dimension(), loc.pos(),
                                showCoords, loc.displayName(), loc.villagerProfession()))
                        .orElseGet(() -> new JournalEntry.GiverLocation(
                                ResourceLocation.withDefaultNamespace("villager"),
                                player.level().dimension().location(), player.blockPosition(), false, "", Optional.empty()));

                boolean favorited = playerData.isFavoriteQuest(entityUuid, progress.getQuestId());
                boolean teleportAvailable = computeTeleportAvailable(player, questOpt.get(), progress);

                entries.add(new JournalEntry(entityUuid, location, questOpt.get(),
                        JournalEntry.Status.ACTIVE, Optional.of(progress), 0L, favorited, teleportAvailable,
                        playerData.isTrackedQuest(entityUuid, progress.getQuestId())));
            }

            List<PlayerQuestData.CompletedQuestRecord> history = new java.util.ArrayList<>(playerData.getCompletedQuestHistory());
            int completedLeft = Math.max(0, com.qeapi.config.QuestAPIFunctionalConfig.get().journal_max_completed_entries);
            List<PlayerQuestData.CompletedQuestRecord> listed = new java.util.ArrayList<>();
            for (int i = history.size() - 1; i >= 0; i--) {
                PlayerQuestData.CompletedQuestRecord record = history.get(i);
                boolean favorite = playerData.isFavoriteQuest(record.giverUuid(), record.questId());
                if (completedLeft <= 0 && !favorite) continue;
                if (!favorite) completedLeft--;
                listed.add(record);
            }
            java.util.Collections.reverse(listed);
            for (PlayerQuestData.CompletedQuestRecord record : listed) {
                Optional<Quest> questOpt = QuestManager.getQuest(record.questId());
                if (questOpt.isEmpty()) continue;

                PlayerQuestData.QuestGiverLocation loc = record.giverLocation();
                JournalEntry.GiverLocation location = new JournalEntry.GiverLocation(
                        loc.entityType(), loc.dimension(), loc.pos(), showCoords, loc.displayName(), loc.villagerProfession());

                boolean favorited = playerData.isFavoriteQuest(record.giverUuid(), record.questId());

                entries.add(new JournalEntry(record.giverUuid(), location, questOpt.get(),
                        JournalEntry.Status.COMPLETED, Optional.empty(), record.completedAtMillis(), favorited, false, false));
            }

            for (PlayerQuestData.CompletedQuestRecord record : playerData.getFailedQuests()) {
                Optional<Quest> questOpt = QuestManager.getQuest(record.questId());
                if (questOpt.isEmpty()) continue;

                PlayerQuestData.QuestGiverLocation loc = record.giverLocation();
                entries.add(new JournalEntry(record.giverUuid(),
                        new JournalEntry.GiverLocation(loc.entityType(), loc.dimension(), loc.pos(), showCoords,
                                loc.displayName(), loc.villagerProfession()),
                        questOpt.get(), JournalEntry.Status.FAILED, Optional.empty(), record.completedAtMillis(),
                        playerData.isFavoriteQuest(record.giverUuid(), record.questId()), false, false));
            }
        }

        QuestServerNetworking.send(player, new JournalPacket(entries));
    }


    private static void refreshQuestMenu(ServerPlayer player, int entityId, EntityQuestComponent component,
                                         List<QuestPool> pools, Entity entity) {
        sendOpenQuestMenu(player, entityId, component,
                getAvailableQuestsForPlayer(pools, component, player, entity));
    }

    public static void sendOpenQuestMenu(ServerPlayer player, int entityId,
                                          EntityQuestComponent component, List<Quest> quests) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.currentGiver(player, entityId);
        if (entity != null && component.hasActiveQuest(player.getUUID())) {
            PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
            if (playerData != null) {
                Optional<QuestProgress> playerProgress = playerData.getProgressForEntity(entity.getUUID());
                if (playerProgress.isPresent()) {
                    QuestProgress pp = playerProgress.get();
                    Optional<EntityQuestComponent.ActiveQuestData> activeQuestOpt = component.getActiveQuest(player.getUUID());

                    if (activeQuestOpt.isPresent()) {
                        Map<Integer, Integer> entityTaskProgress = activeQuestOpt.get().progress().getAllTaskProgress();
                        Map<Integer, Integer> playerTaskProgress = pp.getAllTaskProgress();

                        boolean needsSync = !pp.hasSameConditionState(activeQuestOpt.get().progress());
                        for (Map.Entry<Integer, Integer> e : playerTaskProgress.entrySet()) {
                            int entityValue = entityTaskProgress.getOrDefault(e.getKey(), 0);
                            if (e.getValue() > entityValue) {
                                needsSync = true;
                                break;
                            }
                        }

                        if (needsSync) {
                            QuestAPI.LOGGER.debug("Syncing player progress to entity component when opening menu");
                            component = component.withUpdatedProgress(player.getUUID(), pp);
                            QuestEntityAccess.setEntityQuestComponent(entity, component);
                        }
                    }
                }
            }

            List<QuestPool> allPools = component.getAllQuestPools();
            if (!allPools.isEmpty()) {
                component = checkAndUpdateBringItemProgress(player, entity, component, allPools.get(0));
            }
        }

        PlayerQuestData.LineSelectionState lineState = entity != null
                ? com.qeapi.api.QuestEntityAccess.getPlayerData(player).getLineSelection(entity.getUUID())
                : PlayerQuestData.LineSelectionState.empty();

        if (entity != null) com.qeapi.event.QuestGiverFocus.start(player, entity);
        com.qeapi.event.QuestMenuTracker.start(player, entityId);

        List<ResourceLocation> lockedQuests = List.of();
        List<ResourceLocation> notOfferedQuests = List.of();
        Set<ResourceLocation> failedQuests = entity != null
                ? QuestEntityAccess.getPlayerData(player).getFailedQuestIds(entity.getUUID()) : Set.of();
        if (entity != null && component != null) {
            List<QuestPool> pools = component.getAllQuestPools();
            final EntityQuestComponent lockComponent = component;
            lockedQuests = quests.stream()
                    .filter(q -> com.qeapi.event.QuestEventHandler.isTierLocked(pools, lockComponent, player, entity.getUUID(), q))
                    .map(Quest::id)
                    .toList();

            Set<ResourceLocation> offeredIds = getAvailableQuestsForPlayer(pools, lockComponent, player, entity).stream()
                    .map(Quest::id)
                    .collect(java.util.stream.Collectors.toSet());
            List<ResourceLocation> locked = lockedQuests;
            notOfferedQuests = quests.stream()
                    .map(Quest::id)
                    .filter(id -> !offeredIds.contains(id) && !locked.contains(id) && !failedQuests.contains(id))
                    .toList();
        }

        List<String> metRequirements = new java.util.ArrayList<>();
        for (Quest quest : quests) {
            for (int i = 0; i < quest.requirements().size(); i++) {
                com.qeapi.quest.requirement.QuestRequirement requirement = quest.requirements().get(i);
                if (!requirement.canCheckClientSide() && requirement.isMet(player)) {
                    metRequirements.add(OpenQuestMenuPacket.requirementKey(quest.id(), i));
                }
            }
        }

        OpenQuestMenuPacket packet = new OpenQuestMenuPacket(entityId, component, quests,
                lineState.activeLine().map(List::of).orElse(List.of()),
                List.copyOf(lineState.resolvedLines()), List.copyOf(lineState.claimedRoots()),
                List.copyOf(lineState.acceptedRoots()), lockedQuests, notOfferedQuests, List.copyOf(failedQuests),
                metRequirements);
        QuestServerNetworking.send(player, packet);
    }

    public static void sendQuestProgress(ServerPlayer player, int entityId,
                                          net.minecraft.resources.ResourceLocation questId,
                                          java.util.Map<Integer, Integer> taskProgress) {
        QuestProgressPacket packet = new QuestProgressPacket(entityId, questId, taskProgress);
        QuestServerNetworking.send(player, packet);
    }

    public static void sendSyncEntityQuests(ServerPlayer player, int entityId, UUID entityUuid,
                                             ResourceLocation questPoolId, boolean hasActiveQuest, boolean isQuestComplete,
                                             boolean allQuestsCompleted, boolean enraged,
                                             Optional<net.minecraft.network.chat.Component> overworldAvailableText,
                                             Optional<net.minecraft.network.chat.Component> overworldFinishedText,
                                             Optional<ResourceLocation> markerTextureOverride) {
        sendSyncEntityQuests(player, entityId, entityUuid, questPoolId, hasActiveQuest, isQuestComplete, allQuestsCompleted,
                enraged, overworldAvailableText, overworldFinishedText, markerTextureOverride, false);
    }

    public static void sendSyncEntityQuests(ServerPlayer player, int entityId, UUID entityUuid,
                                             ResourceLocation questPoolId, boolean hasActiveQuest, boolean isQuestComplete,
                                             boolean allQuestsCompleted, boolean enraged,
                                             Optional<net.minecraft.network.chat.Component> overworldAvailableText,
                                             Optional<net.minecraft.network.chat.Component> overworldFinishedText,
                                             Optional<ResourceLocation> markerTextureOverride, boolean markerHidden) {
        SyncEntityQuestsPacket packet = new SyncEntityQuestsPacket(entityId, entityUuid, questPoolId, hasActiveQuest, isQuestComplete,
                allQuestsCompleted, enraged, overworldAvailableText, overworldFinishedText, markerTextureOverride, markerHidden);
        QuestServerNetworking.send(player, packet);
    }

    public static void sendSyncDeliveryTarget(ServerPlayer player, int entityId, UUID entityUuid, boolean active,
                                                Optional<ResourceLocation> itemId, Optional<com.qeapi.item.QuestItemDefinition> questItem) {
        QuestServerNetworking.send(player, new SyncDeliveryTargetPacket(entityId, entityUuid, active, itemId, questItem));
    }


    private static boolean validateLineRoot(ServerPlayer player, Entity entity, EntityQuestComponent component,
                                            List<QuestPool> allPools, Quest root, PlayerQuestData.LineSelectionState lineState) {
        boolean offered = getAvailableQuestsForPlayer(allPools, component, player, entity).stream()
                .anyMatch(available -> available.id().equals(root.id()));
        if (!offered) {
            player.sendSystemMessage(Component.translatable("message.quest_api.not_offered")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (!lineState.acceptedRoots().contains(root.id())
                || com.qeapi.event.QuestEventHandler.isTierLocked(allPools, component, player, entity.getUUID(), root)
                || !root.meetsRequirements(player)) {
            player.sendSystemMessage(Component.translatable("message.quest_api.requirements_not_met")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        return true;
    }

    private static Quest findQuestInPool(QuestPool pool, ResourceLocation questId) {
        for (List<Quest> tierQuests : pool.getQuestsByTier().values()) {
            for (Quest quest : tierQuests) {
                if (quest.id().equals(questId)) {
                    return quest;
                }
            }
        }
        return null;
    }

    public static List<Quest> getAvailableQuestsForPlayer(List<QuestPool> pools, EntityQuestComponent component, ServerPlayer player, Entity entity) {
        UUID playerId = player.getUUID();
        UUID entityUuid = entity.getUUID();
        java.util.Set<ResourceLocation> completedQuests = com.qeapi.api.QuestEntityAccess.getSettledQuests(player, entityUuid, component);
        java.util.Set<ResourceLocation> failedQuests = com.qeapi.api.QuestEntityAccess.getPlayerData(player).getFailedQuestIds(entityUuid);
        Optional<String> activeLine = com.qeapi.api.QuestEntityAccess.getPlayerData(player)
                .getLineSelection(entityUuid).activeLine();

        com.qeapi.quest.PoolBehavior behavior = component.poolBehavior();
        Optional<String> chosenGroup = component.getChosenQuestGroup(playerId);
        java.util.Map<Integer, java.util.List<Quest>> questsByTier = new java.util.HashMap<>();

        for (QuestPool pool : pools) {
            for (int tier : pool.getAvailableTiers()) {
                List<Quest> tierQuests = pool.getQuestsForTier(tier);

                for (Quest quest : tierQuests) {
                    if (behavior.isLocked(List.of(pool), quest, completedQuests, chosenGroup, activeLine)
                            && !com.qeapi.config.QuestAPIFunctionalConfig.get().show_all_quests) {
                        continue;
                    }

                    if (quest.questGroup().isPresent()) {
                        if (chosenGroup.isEmpty() || !chosenGroup.get().equals(quest.questGroup().get())) {
                            continue;
                        }
                    }

                    if (quest.questLine().isPresent()) {
                        if (activeLine.isEmpty() || !activeLine.get().equals(quest.questLine().get())) {
                            continue;
                        }
                        boolean priorStepsComplete = true;
                        for (Quest sibling : pool.getAllQuests()) {
                            if (sibling.questLine().isPresent() && sibling.questLine().get().equals(quest.questLine().get())
                                    && sibling.tier() < quest.tier() && !completedQuests.contains(sibling.id())) {
                                priorStepsComplete = false;
                                break;
                            }
                        }
                        if (!priorStepsComplete) {
                            continue;
                        }
                    }

                    questsByTier.computeIfAbsent(tier, k -> new java.util.ArrayList<>()).add(quest);
                }
            }
        }

        if (behavior.selection() != com.qeapi.quest.PoolBehavior.Selection.ONE_PER_TIER) {
            return selectMany(pools, questsByTier, behavior, component, player, entity, chosenGroup, activeLine);
        }

        java.util.List<Quest> available = new java.util.ArrayList<>();
        long seed = entityUuid.hashCode();
        boolean singleQuest = QuestManager.isSingleQuestPool(component.questPoolId());

        java.util.List<Integer> tiers = new java.util.ArrayList<>(questsByTier.keySet());
        java.util.Collections.sort(tiers);

        for (int tier : tiers) {
            java.util.List<Quest> tierQuests = questsByTier.get(tier);
            if (tierQuests.isEmpty()) continue;

            Optional<EntityQuestComponent.ActiveQuestData> activeQuest = component.getActiveQuest(playerId);
            if (activeQuest.isPresent()) {
                Quest activeInTier = null;
                for (Quest q : tierQuests) {
                    if (q.id().equals(activeQuest.get().questId())) {
                        activeInTier = q;
                        break;
                    }
                }
                if (activeInTier != null) {
                    available.add(activeInTier);
                    continue;
                }
            }

            // shuffle_refreshing_quests can leave more than one completed id per tier across repeat cycles.
            Quest completedInTier = null;
            long completedInTierAt = -1;
            for (Quest q : tierQuests) {
                if (completedQuests.contains(q.id()) && !failedQuests.contains(q.id())) {
                    long completedAt = component.getCompletionDayTime(playerId, q.id());
                    if (completedAt > completedInTierAt) {
                        completedInTier = q;
                        completedInTierAt = completedAt;
                    }
                }
            }
            if (completedInTier != null) {
                java.util.List<Quest> shuffleOptions = tierQuests.stream().filter(q -> !failedQuests.contains(q.id())).toList();
                completedInTier = applyShuffleIfDue(completedInTier, completedInTierAt, shuffleOptions, entityUuid, player);
                available.add(completedInTier);
                continue;
            }
            Optional<Quest> failedInTier = tierQuests.stream().filter(q -> failedQuests.contains(q.id())).findFirst();
            if (failedInTier.isPresent()) {
                available.add(failedInTier.get());
                continue;
            }

            tierQuests.stream()
                    .filter(q -> singleQuest || isQuestGeographicallyEligible(q, entity))
                    .max(java.util.Comparator.comparingDouble(q -> weightedRoll(seed, q)))
                    .ifPresent(available::add);
        }

        return available;
    }

    // all / random_n / rotating: the active quest always takes a slot, random_n refills freed slots,
    // rotating keeps its set for the whole refresh window.
    private static List<Quest> selectMany(List<QuestPool> pools, java.util.Map<Integer, java.util.List<Quest>> questsByTier,
                                          com.qeapi.quest.PoolBehavior behavior, EntityQuestComponent component,
                                          ServerPlayer player, Entity entity,
                                          Optional<String> chosenGroup, Optional<String> activeLine) {
        UUID playerId = player.getUUID();
        long dayTime = player.serverLevel().getDayTime();
        Set<ResourceLocation> completed = com.qeapi.api.QuestEntityAccess.getSettledQuests(player, entity.getUUID(), component);
        Set<ResourceLocation> failed = com.qeapi.api.QuestEntityAccess.getPlayerData(player).getFailedQuestIds(entity.getUUID());
        Optional<ResourceLocation> activeId = component.getActiveQuest(playerId).map(EntityQuestComponent.ActiveQuestData::questId);
        java.util.function.Predicate<Quest> isActive = q -> activeId.filter(q.id()::equals).isPresent();

        List<Quest> candidates = questsByTier.keySet().stream().sorted()
                .flatMap(tier -> questsByTier.get(tier).stream())
                .toList();

        if (behavior.selection() == com.qeapi.quest.PoolBehavior.Selection.ALL) {
            return candidates.stream()
                    .filter(q -> isActive.test(q) || completed.contains(q.id()) || isQuestGeographicallyEligible(q, entity))
                    .toList();
        }

        boolean rotating = behavior.selection() == com.qeapi.quest.PoolBehavior.Selection.ROTATING;
        long windowTicks = behavior.refreshDays() * 24000L;
        long window = dayTime / windowTicks;
        long windowStart = window * windowTicks;

        Set<ResourceLocation> completedBefore = rotating
                ? completed.stream()
                        .filter(id -> component.getCompletionDayTime(playerId, id) < windowStart)
                        .collect(java.util.stream.Collectors.toSet())
                : completed;
        long referenceTime = rotating ? windowStart : dayTime;

        long seed = entity.getUUID().hashCode();
        if (rotating) {
            seed = seed * 31L + window;
        }
        final long finalSeed = seed;
        java.util.Map<ResourceLocation, Double> scores = new java.util.HashMap<>();
        for (Quest q : candidates) {
            scores.put(q.id(), weightedRoll(finalSeed, q));
        }
        java.util.Comparator<Quest> byScore = java.util.Comparator.comparingDouble((Quest q) -> scores.get(q.id())).reversed();

        int count = behavior.countOrDefault();
        List<Quest> picked = new java.util.ArrayList<>();
        candidates.stream().filter(isActive).findFirst().ifPresent(picked::add);

        List<Quest> unlocked = candidates.stream()
                .filter(q -> !picked.contains(q))
                .filter(q -> !behavior.isLocked(pools, q, completedBefore, chosenGroup, activeLine))
                .toList();

        unlocked.stream()
                .filter(q -> !failed.contains(q.id()))
                .filter(q -> !completedBefore.contains(q.id())
                        || q.isDueForRepeat(component.getCompletionDayTime(playerId, q.id()), referenceTime))
                .filter(q -> isQuestGeographicallyEligible(q, entity))
                .sorted(byScore)
                .limit(Math.max(0, count - picked.size()))
                .forEach(picked::add);

        unlocked.stream()
                .filter(q -> !picked.contains(q) && completed.contains(q.id()))
                .sorted(byScore)
                .limit(Math.max(0, count - picked.size()))
                .forEach(picked::add);

        return picked.stream()
                .sorted(java.util.Comparator.comparingInt(Quest::tier).thenComparing(byScore))
                .toList();
    }

    // mixed hash, since java.util.Random gives near-identical first values for close seeds
    private static double weightedRoll(long seed, Quest quest) {
        long mixed = mix64(seed * 0x9E3779B97F4A7C15L + quest.id().hashCode());
        double roll = ((mixed >>> 11) + 1) * 0x1.0p-53;
        return Math.pow(roll, 1.0 / Math.max(1, quest.weight()));
    }

    private static long mix64(long x) {
        x ^= x >>> 33;
        x *= 0xff51afd7ed558ccdL;
        x ^= x >>> 33;
        x *= 0xc4ceb9fe1a85ec53L;
        return x ^ (x >>> 33);
    }

    private static Quest applyShuffleIfDue(Quest previousQuest, long completedAtDayTime, List<Quest> tierQuests,
                                            UUID entityUuid, ServerPlayer player) {
        if (!previousQuest.shuffleRefreshingQuests()) return previousQuest;
        long currentDayTime = player.serverLevel().getDayTime();
        if (!previousQuest.isDueForRepeat(completedAtDayTime, currentDayTime)) return previousQuest;

        List<Quest> shuffleOptions = tierQuests.stream()
                .filter(q -> q.repeatAfterDays().isPresent() && !q.id().equals(previousQuest.id()))
                .toList();
        if (shuffleOptions.isEmpty()) return previousQuest;

        int totalWeight = shuffleOptions.stream().mapToInt(Quest::weight).sum();
        if (totalWeight <= 0) return previousQuest;

        java.util.Random shuffleRandom = new java.util.Random(entityUuid.hashCode() * 31L + completedAtDayTime);
        int roll = shuffleRandom.nextInt(totalWeight);
        int cumulative = 0;
        for (Quest candidate : shuffleOptions) {
            cumulative += candidate.weight();
            if (roll < cumulative) return candidate;
        }
        return previousQuest;
    }

    private static boolean isQuestGeographicallyEligible(Quest quest, Entity entity) {
        if (!(entity.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            return true;
        }
        for (QuestTask task : quest.tasks()) {
            if (task instanceof FindStructureTask findTask
                    && !findTask.isAvailableNear(serverLevel, entity.blockPosition())) {
                return false;
            }
            if (task instanceof com.qeapi.quest.task.DeliverItemTask deliverTask
                    && !com.qeapi.event.QuestEventHandler.hasDeliveryTargetNearby(entity, deliverTask)) {
                return false;
            }
        }
        return true;
    }

    private static EntityQuestComponent updateBringItemProgress(ServerPlayer player, Quest quest,
            EntityQuestComponent component, QuestProgress originalProgress) {
        boolean changed = false;

        QuestProgress progress = originalProgress.copy();

        for (int i = 0; i < quest.tasks().size(); i++) {
            QuestTask task = quest.tasks().get(i);
            if (task instanceof BringItemTask bringTask) {
                int count = quest.isTaskUnlocked(progress, i)
                        ? bringTask.countMatchingItems(player.getInventory().items) : 0;
                int currentProgress = progress.getTaskProgress(i);

                if (count != currentProgress) {
                    progress.setTaskProgress(i, count);
                    changed = true;
                }
            }
        }

        if (changed) {
            return component.withUpdatedProgress(player.getUUID(), progress);
        }
        return null;
    }

    public static EntityQuestComponent checkAndUpdateBringItemProgress(ServerPlayer player, Entity entity,
            EntityQuestComponent component, QuestPool pool) {
        UUID playerId = player.getUUID();

        Optional<EntityQuestComponent.ActiveQuestData> activeQuestOpt = component.getActiveQuest(playerId);
        if (activeQuestOpt.isEmpty()) {
            return component;
        }

        EntityQuestComponent.ActiveQuestData activeQuest = activeQuestOpt.get();

        Quest quest = findQuestInPool(pool, activeQuest.questId());
        if (quest == null) {
            for (QuestPool p : component.getAllQuestPools()) {
                quest = findQuestInPool(p, activeQuest.questId());
                if (quest != null) break;
            }
        }
        if (quest == null) {
            return component;
        }

        boolean hasBringItemTask = quest.tasks().stream().anyMatch(t -> t instanceof BringItemTask);
        if (!hasBringItemTask) {
            return component;
        }

        QuestProgress progress = activeQuest.progress();
        EntityQuestComponent updated = updateBringItemProgress(player, quest, component, progress);

        if (updated != null) {
            QuestEntityAccess.setEntityQuestComponent(entity, updated);

            PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
            if (playerData != null) {
                QuestProgress updatedProgress = updated.getActiveQuest(playerId)
                    .map(EntityQuestComponent.ActiveQuestData::progress).orElse(progress);
            playerData.setProgressForEntity(entity.getUUID(), updatedProgress.copy());
                QuestEntityAccess.setPlayerData(player, playerData);
            }

            return updated;
        }

        return component;
    }
}
