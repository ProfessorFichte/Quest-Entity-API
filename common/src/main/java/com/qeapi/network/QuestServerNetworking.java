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

// Server-side packet handling shared by both loaders.
// The loaders only register payloads and forward to the handle* methods here.
public final class QuestServerNetworking {

    private QuestServerNetworking() {}

    private static BiConsumer<ServerPlayer, CustomPacketPayload> sender;

    // set by the loader during init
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
        if (!com.qeapi.event.QuestEventHandler.isInGiverRange(player, entity)) return;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) {
            QuestAPI.LOGGER.warn("Entity {} has no quest component attached", packet.entityId());
            return;
        }

        UUID playerId = player.getUUID();
        UUID entityId = entity.getUUID();

        if (component.isOnCooldown(playerId)) {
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

        // a quest_line_choice root never occupies the giver's entityProgress/active-quest slot (see QuestLineChoiceTask's javadoc) - accepting it only flips its acceptedRoots flag,
        // which is what gates the line picker becoming interactive in QuestScreen
        if (com.qeapi.api.QuestEntityAccess.isLineRootQuest(quest)) {
            PlayerQuestData rootPlayerData = QuestEntityAccess.getPlayerData(player);
            PlayerQuestData.LineSelectionState lineState = rootPlayerData.getLineSelection(entityId);
            if (!lineState.acceptedRoots().contains(quest.id())) {
                rootPlayerData.setLineSelection(entityId, lineState.withAcceptedRoot(quest.id()));
                QuestEntityAccess.setPlayerData(player, rootPlayerData);
            }

            sendOpenQuestMenu(player, packet.entityId(), component, getAvailableQuestsForPlayer(allPools, component, player, entity));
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

        // resolves deliver_item's target selector to one concrete entity; refuses the quest if there is none
        if (!com.qeapi.event.QuestEventHandler.resolveDeliveryTargetIfNeeded(player, entity, quest)) {
            com.qeapi.api.QuestEntityAccess.dismissQuest(player, entity);
            player.sendSystemMessage(Component.translatable("message.quest_api.no_delivery_target")
                    .withStyle(ChatFormatting.RED));
            sendOpenQuestMenu(player, packet.entityId(), component, getAvailableQuestsForPlayer(allPools, component, player, entity));
            return;
        }
        // grants a one-time structure map if this quest has a provides_map task
        com.qeapi.event.QuestEventHandler.grantStructureMapIfNeeded(player, quest);
        com.qeapi.event.QuestEventHandler.playAcceptSound(player, quest, component);

        QuestPool primaryPool = allPools.get(0);
        EntityQuestComponent finalComponent = checkAndUpdateBringItemProgress(player, entity, updatedComponent, primaryPool);

        sendOpenQuestMenu(player, packet.entityId(), finalComponent, getAvailableQuestsForPlayer(allPools, finalComponent, player, entity));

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
        if (!com.qeapi.event.QuestEventHandler.isInGiverRange(player, entity)) return;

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
            sendOpenQuestMenu(player, packet.entityId(), updatedComponent, getAvailableQuestsForPlayer(allPools, updatedComponent, player, entity));
        }

        QuestAPI.LOGGER.debug("Player {} dismissed quest from entity {}",
                player.getName().getString(), packet.entityId());
    }

    // Same effect as handleDismissQuest, but resolved by UUID+dimension instead of a client-visible
    // int entity id, since the Journal can list givers the player isn't currently near. Only works for
    // real entities (see DismissJournalQuestPacket) - quest block givers aren't resolvable this way.
    // Deliberately doesn't require the giver entity to be loaded (or even alive) - PlayerQuestData is
    // the player-side source of truth for "do I have this quest active", so it alone is enough to
    // cancel. If the entity IS reachable, its own component gets cleared too for consistency; if not,
    // that part is just skipped (logged, not shown to the player - a dead/unloaded giver isn't
    // something they did wrong) since there's nothing left there to clean up anyway.
    public static void handleDismissJournalQuest(ServerPlayer player, DismissJournalQuestPacket packet) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData == null || !playerData.hasActiveQuestForEntity(packet.entityUuid())) {
            return;
        }

        Optional<ResourceLocation> dismissedQuestId = playerData.getActiveQuestId(packet.entityUuid());

        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimKey =
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, packet.dimension());
        net.minecraft.server.level.ServerLevel level = player.getServer().getLevel(dimKey);
        Entity entity = level != null ? level.getEntity(packet.entityUuid()) : null;

        if (entity != null) {
            EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
            if (component != null) {
                QuestEntityAccess.setEntityQuestComponent(entity, component.withoutActiveQuest(player.getUUID()));
            }
        } else {
            QuestAPI.LOGGER.debug("Journal cancel for entity {} - giver not loaded, clearing player-side progress only",
                    packet.entityUuid());
        }

        com.qeapi.event.QuestEventHandler.endQuest(player, playerData, packet.entityUuid());

        Optional<Quest> dismissedQuest = dismissedQuestId.flatMap(QuestManager::getQuest);
        if (dismissedQuest.isPresent() && dismissedQuest.get().questLine().isPresent()) {
            UUID entityUuid = packet.entityUuid();
            playerData.setLineSelection(entityUuid, playerData.getLineSelection(entityUuid).withoutActiveLine());
        }

        QuestEntityAccess.setPlayerData(player, playerData);

        handleRequestJournal(player);

        QuestAPI.LOGGER.debug("Player {} dismissed quest from entity {} via the Journal",
                player.getName().getString(), packet.entityUuid());
    }

    public static void handleToggleFavoriteQuest(ServerPlayer player, ToggleFavoriteQuestPacket packet) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData == null) {
            playerData = new PlayerQuestData();
        }
        playerData.toggleFavoriteQuest(packet.entityUuid(), packet.questId());
        QuestEntityAccess.setPlayerData(player, playerData);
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
        if (!com.qeapi.event.QuestEventHandler.isInGiverRange(player, entity)) return;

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

        EntityQuestComponent.ActiveQuestData activeQuest = activeQuestOpt.get();

        QuestAPI.LOGGER.debug("Claim rewards: Active quest {} with entity progress {}",
                activeQuest.questId(), activeQuest.progress().getAllTaskProgress());

        // Sync progress from player data - handles the entity having been unloaded while progress updated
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
                // locked (see Quest.isTaskUnlocked) reads as 0 regardless of what's held, same as the periodic sync in checkAndUpdateBringItemProgress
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

        // re-fetch rather than reusing the pre-grant `component` - an EntityAwareReward (e.g. SetQuestGroupReward) may have already written its own update during grantRewards above
        EntityQuestComponent postGrantComponent = QuestEntityAccess.getEntityQuestComponent(entity);
        if (postGrantComponent == null) {
            postGrantComponent = component;
        }
        EntityQuestComponent updatedComponent = postGrantComponent.withCompletedQuest(playerId, activeQuest.questId(),
                player.serverLevel().getDayTime());
        QuestEntityAccess.setEntityQuestComponent(entity, updatedComponent);
        com.qeapi.api.QuestEntityAccess.recordQuestCompletionHistory(player, entity, quest);
        com.qeapi.api.QuestEntityAccess.resolveQuestLineIfNeeded(player, entity, updatedComponent, quest);

        // checkNearbyQuestEntities only syncs an entity once per continuous presence in range, so without forcing this the marker won't refresh after claiming
        QuestEntityAccess.forceResyncNearbyPlayers(entity);

        com.qeapi.advancement.QuestCompleteTrigger.INSTANCE.trigger(player, activeQuest.questId());

        // Re-fetch playerData - may have changed during the sync above
        playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData != null) {
            com.qeapi.event.QuestEventHandler.endQuest(player, playerData, entity.getUUID());
            QuestEntityAccess.setPlayerData(player, playerData);
        }


        sendOpenQuestMenu(player, packet.entityId(), updatedComponent, getAvailableQuestsForPlayer(allPools, updatedComponent, player, entity));

        QuestAPI.LOGGER.debug("Player {} claimed rewards for quest {} from entity {}",
                player.getName().getString(), activeQuest.questId(), packet.entityId());
    }

    public static void handleChooseQuestLine(ServerPlayer player, ChooseQuestLinePacket packet) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) return;
        if (!com.qeapi.event.QuestEventHandler.isInGiverRange(player, entity)) return;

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

        // a quest_line-tagged step quest must be authored with follow_quest_order: false (see the README) - it unlocks off the active line matching, not the root's tier completion
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (!validateLineRoot(player, entity, component, allPools, root, playerData.getLineSelection(entityUuid))) return;
        playerData.setLineSelection(entityUuid, playerData.getLineSelection(entityUuid).withActiveLine(packet.lineId()));
        QuestEntityAccess.setPlayerData(player, playerData);

        sendOpenQuestMenu(player, packet.entityId(), component, getAvailableQuestsForPlayer(allPools, component, player, entity));
        QuestEntityAccess.forceResyncNearbyPlayers(entity);

        QuestAPI.LOGGER.debug("Player {} chose line {} for quest_line_choice root {}",
                player.getName().getString(), packet.lineId(), packet.rootQuestId());
    }

    public static void handleClaimQuestLineRoot(ServerPlayer player, ClaimQuestLineRootPacket packet) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) return;
        if (!com.qeapi.event.QuestEventHandler.isInGiverRange(player, entity)) return;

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

        // marked completed only on the real claim, once every line is resolved, so follow_quest_order for a sibling root only unlocks once this one is genuinely done
        EntityQuestComponent updatedComponent = component.withCompletedQuest(player.getUUID(), root.id(), player.serverLevel().getDayTime());
        QuestEntityAccess.setEntityQuestComponent(entity, updatedComponent);

        // inlined onto the already-loaded playerData (rather than QuestEntityAccess.recordQuestCompletionHistory's
        // own get/set) since it's saved together with the line-selection update right below
        playerData.recordCompletedQuest(root.id(), entity.getUUID(),
                com.qeapi.component.PlayerQuestData.QuestGiverLocation.of(entity), root.tier(), System.currentTimeMillis());
        playerData.setLineSelection(entityUuid, lineState.withClaimedRoot(root.id()));
        QuestEntityAccess.setPlayerData(player, playerData);


        sendOpenQuestMenu(player, packet.entityId(), updatedComponent, getAvailableQuestsForPlayer(allPools, updatedComponent, player, entity));
        QuestEntityAccess.forceResyncNearbyPlayers(entity);

        QuestAPI.LOGGER.debug("Player {} claimed quest_line_choice root reward {}",
                player.getName().getString(), packet.rootQuestId());
    }

    // cancels the player's active line for a quest_line_choice root; also clears entityProgress/the active quest if it happens to be a step of the canceled line
    public static void handleCancelQuestLine(ServerPlayer player, CancelQuestLinePacket packet) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) return;
        if (!com.qeapi.event.QuestEventHandler.isInGiverRange(player, entity)) return;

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


        sendOpenQuestMenu(player, packet.entityId(), updatedComponent, getAvailableQuestsForPlayer(allPools, updatedComponent, player, entity));
        QuestEntityAccess.forceResyncNearbyPlayers(entity);

        QuestAPI.LOGGER.debug("Player {} canceled line {} for quest_line_choice root {}",
                player.getName().getString(), packet.lineId(), packet.rootQuestId());
    }

    // un-accepts an already-accepted, not-yet-claimed quest_line_choice root; clears activeLine/acceptedRoots and, via the same clearActiveLineStep helper
    // handleCancelQuestLine uses, the active quest if it's a step of the line that was active - never touches resolvedLines/claimedRoots, so claimed steps stay claimed
    public static void handleDismissQuestLineRoot(ServerPlayer player, DismissQuestLineRootPacket packet) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) return;
        if (!com.qeapi.event.QuestEventHandler.isInGiverRange(player, entity)) return;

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


        sendOpenQuestMenu(player, packet.entityId(), updatedComponent, getAvailableQuestsForPlayer(allPools, updatedComponent, player, entity));
        QuestEntityAccess.forceResyncNearbyPlayers(entity);

        QuestAPI.LOGGER.debug("Player {} dismissed quest_line_choice root {}",
                player.getName().getString(), packet.rootQuestId());
    }

    // clears the giver's active quest + entityProgress if the current in-progress step belongs to lineId; shared by handleCancelQuestLine and handleDismissQuestLineRoot,
    // never touches completedQuests so already-claimed steps stay claimed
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

    // building the menu runs the whole quest selection, so spamming the packet is throttled
    private static final int MENU_REQUEST_COOLDOWN_TICKS = 10;
    private static final Map<UUID, Long> LAST_MENU_REQUEST = new java.util.HashMap<>();

    public static void forgetPlayer(UUID playerUuid) {
        LAST_MENU_REQUEST.remove(playerUuid);
    }

    public static void handleRequestQuestMenu(ServerPlayer player, RequestQuestMenuPacket packet) {
        QuestAPI.LOGGER.debug("Player {} requesting quest menu for entity {}",
                player.getName().getString(), packet.entityId());

        long now = player.server.getTickCount();
        Long last = LAST_MENU_REQUEST.get(player.getUUID());
        if (last != null && now - last < MENU_REQUEST_COOLDOWN_TICKS && now >= last) return;
        LAST_MENU_REQUEST.put(player.getUUID(), now);

        // Close any open container first (e.g. merchant screen) so the player can reinteract with the villager
        player.closeContainer();

        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) {
            QuestAPI.LOGGER.warn("Entity {} not found for quest menu request", packet.entityId());
            return;
        }
        if (!com.qeapi.event.QuestEventHandler.isInGiverRange(player, entity)) return;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) {
            QuestAPI.LOGGER.debug("Entity {} has no quest component", packet.entityId());
            player.sendSystemMessage(Component.translatable("message.quest_api.no_quests_available")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }

        List<QuestPool> allPools = component.getAllQuestPools();
        if (allPools.isEmpty()) {
            QuestAPI.LOGGER.debug("No quest pools found for entity {}", packet.entityId());
            player.sendSystemMessage(Component.translatable("message.quest_api.no_quests_available")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }

        List<Quest> availableQuests = getAvailableQuestsForPlayer(allPools, component, player, entity);

        sendOpenQuestMenu(player, packet.entityId(), component, availableQuests);

        QuestAPI.LOGGER.debug("Sent quest menu to player {} for entity {}",
                player.getName().getString(), packet.entityId());
    }

    public static void handleRequestMerchantMenu(ServerPlayer player, RequestMerchantMenuPacket packet) {
        QuestAPI.LOGGER.debug("Player {} requesting merchant menu for entity {}",
                player.getName().getString(), packet.entityId());

        Entity entity = com.qeapi.block.QuestBlockGiverAccess.resolveGiver(player, packet.entityId());
        if (entity == null) {
            QuestAPI.LOGGER.warn("Entity {} not found for merchant menu request", packet.entityId());
            return;
        }
        if (!com.qeapi.event.QuestEventHandler.isInGiverRange(player, entity)) return;

        // AbstractVillager covers both villagers and wandering traders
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

    // visible at all only once the feature's enabled (or we're in a dev workspace, which forces every
    // Journal button on for testing); once visible, actually usable only once the quest's tasks and
    // requirements are all met, unless dev/creative bypasses that too - see the config's own comment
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

    // gathers every quest the player has active or has ever completed, across every quest-giver,
    // using only PlayerQuestData - no world/entity scan (see QuestGiverLocation for how positions stay fresh)
    public static void handleRequestJournal(ServerPlayer player) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        List<JournalEntry> entries = new java.util.ArrayList<>();

        if (playerData != null) {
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
                        JournalEntry.Status.ACTIVE, Optional.of(progress), 0L, favorited, teleportAvailable));
            }

            // history is oldest first: keep only the newest ones (favorites always), then list them in the usual order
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
                        JournalEntry.Status.COMPLETED, Optional.empty(), record.completedAtMillis(), favorited, false));
            }
        }

        QuestServerNetworking.send(player, new JournalPacket(entries));
    }


    // Syncs progress from player data and updates BringItemTask progress before sending the menu.
    public static void sendOpenQuestMenu(ServerPlayer player, int entityId,
                                          EntityQuestComponent component, List<Quest> quests) {
        Entity entity = com.qeapi.block.QuestBlockGiverAccess.currentGiver(player, entityId);
        if (entity != null && component.hasActiveQuest(player.getUUID())) {
            // Sync progress from player data - handles the player completing tasks while far from the quest entity
            PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
            if (playerData != null) {
                Optional<QuestProgress> playerProgress = playerData.getProgressForEntity(entity.getUUID());
                if (playerProgress.isPresent()) {
                    QuestProgress pp = playerProgress.get();
                    Optional<EntityQuestComponent.ActiveQuestData> activeQuestOpt = component.getActiveQuest(player.getUUID());

                    if (activeQuestOpt.isPresent()) {
                        Map<Integer, Integer> entityTaskProgress = activeQuestOpt.get().progress().getAllTaskProgress();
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

        List<ResourceLocation> lockedQuests = List.of();
        List<ResourceLocation> notOfferedQuests = List.of();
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
                    .filter(id -> !offeredIds.contains(id) && !locked.contains(id))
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
                List.copyOf(lineState.acceptedRoots()), lockedQuests, notOfferedQuests, metRequirements);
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

    // picks one quest per tier, weighted-random and seeded by entity UUID for stable selection; respects followQuestOrder, questGroup (see SetQuestGroupReward),
    // and questLine (see PlayerQuestData.LineSelectionState) gating - a quest with none of those set is always a candidate
    public static List<Quest> getAvailableQuestsForPlayer(List<QuestPool> pools, EntityQuestComponent component, ServerPlayer player, Entity entity) {
        UUID playerId = player.getUUID();
        UUID entityUuid = entity.getUUID();
        java.util.Set<ResourceLocation> completedQuests = component.getCompletedQuests(playerId);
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
        java.util.Random random = new java.util.Random(seed);

        java.util.List<Integer> tiers = new java.util.ArrayList<>(questsByTier.keySet());
        java.util.Collections.sort(tiers);

        for (int tier : tiers) {
            java.util.List<Quest> tierQuests = questsByTier.get(tier);
            if (tierQuests.isEmpty()) continue;

            // Always show the player's active quest for this tier, if any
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

            // otherwise the most recently completed quest in this tier, since shuffle_refreshing_quests can leave more than one distinct id completed across repeat cycles
            Quest completedInTier = null;
            long completedInTierAt = -1;
            for (Quest q : tierQuests) {
                if (completedQuests.contains(q.id())) {
                    long completedAt = component.getCompletionDayTime(playerId, q.id());
                    if (completedAt > completedInTierAt) {
                        completedInTier = q;
                        completedInTierAt = completedAt;
                    }
                }
            }
            if (completedInTier != null) {
                completedInTier = applyShuffleIfDue(completedInTier, completedInTierAt, tierQuests, entityUuid, player);
                available.add(completedInTier);
                continue;
            }

            // otherwise pick randomly by weight, skipping quests geographically ineligible (see isQuestGeographicallyEligible) - an already accepted/completed quest is never re-filtered this way
            List<Quest> eligibleQuests = tierQuests.stream()
                    .filter(q -> isQuestGeographicallyEligible(q, entity))
                    .toList();
            if (eligibleQuests.isEmpty()) {
                continue;
            }

            int totalWeight = eligibleQuests.stream().mapToInt(Quest::weight).sum();
            if (totalWeight <= 0) {
                // Fallback: all weights <= 0
                available.add(eligibleQuests.get(random.nextInt(eligibleQuests.size())));
                continue;
            }

            int roll = random.nextInt(totalWeight);
            int cumulative = 0;
            Quest selectedQuest = eligibleQuests.get(0);

            for (Quest quest : eligibleQuests) {
                cumulative += quest.weight();
                if (roll < cumulative) {
                    selectedQuest = quest;
                    break;
                }
            }

            available.add(selectedQuest);
        }

        return available;
    }

    // selection all / random_n / rotating. Locked quests never take a slot here.
    // The active quest always stays and takes one of the count slots.
    // random_n refills freed slots right away, rotating keeps its set for the whole refresh window:
    // completions inside the window don't change it, only the next window rolls a new set.
    private static List<Quest> selectMany(List<QuestPool> pools, java.util.Map<Integer, java.util.List<Quest>> questsByTier,
                                          com.qeapi.quest.PoolBehavior behavior, EntityQuestComponent component,
                                          ServerPlayer player, Entity entity,
                                          Optional<String> chosenGroup, Optional<String> activeLine) {
        UUID playerId = player.getUUID();
        long dayTime = player.serverLevel().getDayTime();
        Set<ResourceLocation> completed = component.getCompletedQuests(playerId);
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

        // rotating judges completion and locks as they were when the window started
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
            // mixed hash, since java.util.Random gives near-identical first values for close seeds
            long mixed = mix64(finalSeed * 0x9E3779B97F4A7C15L + q.id().hashCode());
            double roll = ((mixed >>> 11) + 1) * 0x1.0p-53;
            scores.put(q.id(), Math.pow(roll, 1.0 / Math.max(1, q.weight())));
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

    private static long mix64(long x) {
        x ^= x >>> 33;
        x *= 0xff51afd7ed558ccdL;
        x ^= x >>> 33;
        x *= 0xc4ceb9fe1a85ec53L;
        return x ^ (x >>> 33);
    }

    // if due for repeat and opted into shuffle_refreshing_quests, weighted-randomly swaps in a different repeatable quest from the tier, falling back to previousQuest otherwise;
    // seeded off (entityUuid, previousQuest's completion day-time) instead of stored, so the pick stays stable across GUI reopens until actually completed again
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

    // a quest with a find_structure task is only offerable if the nearest match is within its max_distance (see FindStructureTask.maxDistance);
    // lookups are cached (see StructureDistanceUtil), so this is cheap after the first check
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

    // diffs the player's inventory against originalProgress (not mutated) and returns an updated component, or null if nothing changed
    private static EntityQuestComponent updateBringItemProgress(ServerPlayer player, Quest quest,
            EntityQuestComponent component, QuestProgress originalProgress) {
        boolean changed = false;

        // Copy - avoid mutating the original during serialization
        QuestProgress progress = originalProgress.copy();

        for (int i = 0; i < quest.tasks().size(); i++) {
            QuestTask task = quest.tasks().get(i);
            if (task instanceof BringItemTask bringTask) {
                // locked (see Quest.isTaskUnlocked) reads as 0 regardless of what's held, so it can't complete out of order just by having the item already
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

    // updates BringItemTask progress for the active quest across entity and player data; searches all pools associated with the component (supports tags)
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
            // Fall back to searching all pools - entity may have multiple via tags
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
