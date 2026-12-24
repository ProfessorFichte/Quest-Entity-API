package com.qeapi.event;

import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.config.QuestAPIFunctionalConfig;
import com.qeapi.data.QuestManager;
import com.qeapi.quest.condition.ConditionEvent;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.task.*;
import com.qeapi.compat.SpellEngineCompat;
import com.qeapi.mixin.VillagerXpAccessor;
import com.qeapi.util.StructureMapUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import it.unimi.dsi.fastutil.ints.IntList;

import java.util.*;
import java.util.function.BiConsumer;

public final class QuestEventHandler {

    private QuestEventHandler() {}

    private static BiConsumer<ServerPlayer, UUID> progressSyncHandler;

    public static void setProgressSyncHandler(BiConsumer<ServerPlayer, UUID> handler) {
        progressSyncHandler = handler;
    }

    private static java.util.function.BiConsumer<ServerPlayer, Entity> deliveryClearedHandler;

    public static void setDeliveryClearedHandler(java.util.function.BiConsumer<ServerPlayer, Entity> handler) {
        deliveryClearedHandler = handler;
    }

    // setVillagerXp is a plain setter, VillagerXpAccessor replicates the private level-up check so it applies immediately.
    public static void grantVillagerTradeXp(Entity entity, int tier) {
        if (!(entity instanceof Villager villager)) return;
        if (!QuestAPIFunctionalConfig.get().villager_trade_xp_enabled) return;

        int xpAmount = tier * QuestAPIFunctionalConfig.get().villager_trade_xp_per_tier;
        villager.setVillagerXp(villager.getVillagerXp() + xpAmount);

        VillagerXpAccessor accessor = (VillagerXpAccessor) villager;
        if (accessor.quest_api$shouldIncreaseLevel()) {
            accessor.quest_api$increaseMerchantCareer();
        }

        QuestAPI.LOGGER.debug("Granted {} trade XP (tier {}) to villager {}",
                xpAmount, tier, villager.getUUID());
    }

    // Raw variable-range SoundEvent, so resource-pack-only sounds work.
    // Priority lowest to highest: config default, EntityQuestAssignment override, the quest's own override.
    public static void playAcceptSound(ServerPlayer player, Quest quest, EntityQuestComponent component) {
        ResourceLocation configDefault = ResourceLocation.parse(QuestAPIFunctionalConfig.get().accept_quest_sound);
        Optional<ResourceLocation> assignmentOverride = component != null ? component.acceptQuestSoundOverride() : Optional.empty();
        playQuestSound(player, quest.acceptQuestSoundOverride().or(() -> assignmentOverride).orElse(configDefault));
    }

    public static void playClaimEffects(ServerPlayer player, Quest quest, EntityQuestComponent component) {
        ResourceLocation configDefault = ResourceLocation.parse(QuestAPIFunctionalConfig.get().finish_quest_sound);
        Optional<ResourceLocation> assignmentOverride = component != null ? component.finishQuestSoundOverride() : Optional.empty();
        playQuestSound(player, quest.finishQuestSoundOverride().or(() -> assignmentOverride).orElse(configDefault));

        if (QuestAPIFunctionalConfig.get().finish_quest_fireworks_enabled) {
            spawnClaimFirework(player);
        }
    }

    private static void playQuestSound(ServerPlayer player, ResourceLocation soundId) {
        Holder<SoundEvent> soundHolder = Holder.direct(SoundEvent.createVariableRangeEvent(soundId));
        ((ServerLevel) player.level()).playSound(null, player.blockPosition(), soundHolder.value(),
                SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static void spawnClaimFirework(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        RandomSource random = level.getRandom();
        DyeColor[] colors = DyeColor.values();

        int explosionCount = 1 + random.nextInt(2);
        List<FireworkExplosion> explosions = new ArrayList<>(explosionCount);
        for (int i = 0; i < explosionCount; i++) {
            int color = colors[random.nextInt(colors.length)].getFireworkColor();
            explosions.add(new FireworkExplosion(FireworkExplosion.Shape.LARGE_BALL, IntList.of(color), IntList.of(), false, false));
        }

        ItemStack fireworkStack = new ItemStack(Items.FIREWORK_ROCKET);
        fireworkStack.set(DataComponents.FIREWORKS, new Fireworks(0, explosions));

        FireworkRocketEntity firework = new FireworkRocketEntity(level, player.getX(), player.getY(), player.getZ(), fireworkStack);
        // purely decorative - a real firework entity otherwise deals proximity explosion damage on detonation
        com.qeapi.util.NoDamageFireworks.mark(firework);
        level.addFreshEntity(firework);
    }

    // Not cleared with the rest of the per-entity progress, so a map is never granted twice for the same quest and task.
    public static void grantStructureMapIfNeeded(ServerPlayer player, Quest quest) {
        ServerLevel level = player.serverLevel();
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        boolean dataChanged = false;

        for (int i = 0; i < quest.tasks().size(); i++) {
            QuestTask task = quest.tasks().get(i);
            ResourceLocation structureId = null;
            boolean providesMap = false;
            int maxDistance = com.qeapi.util.StructureDistanceUtil.DEFAULT_MAX_DISTANCE;

            if (task instanceof FindStructureTask findTask) {
                if (findTask.placesStructure()) continue;
                structureId = findTask.structureId();
                providesMap = findTask.providesMap();
                maxDistance = findTask.filters().maxDistance();
            } else if (task instanceof EntityKillTask killTask && killTask.filters().inStructure().isPresent()) {
                structureId = killTask.filters().inStructure().get();
                providesMap = killTask.providesMap();
            }

            if (!providesMap || structureId == null) continue;

            String taskKey = quest.id() + "#" + i;
            if (playerData.hasMapBeenGranted(taskKey)) continue;

            Optional<ItemStack> mapStack = StructureMapUtil.createMapToStructure(
                    level, player.blockPosition(), structureId, maxDistance);
            if (mapStack.isEmpty()) continue;

            if (!player.getInventory().add(mapStack.get())) {
                player.drop(mapStack.get(), false);
            }
            playerData.markMapGranted(taskKey);
            dataChanged = true;

            QuestAPI.LOGGER.debug("Granted structure map ({}) to player {} for quest {} task {}",
                    structureId, player.getName().getString(), quest.id(), i);
        }

        if (dataChanged) {
            QuestEntityAccess.setPlayerData(player, playerData);
        }
    }

    private static final double DELIVERY_TARGET_SEARCH_RADIUS = 64.0;

    public static boolean resolveDeliveryTargetIfNeeded(ServerPlayer player, Entity giver, Quest quest) {
        if (!(giver.level() instanceof ServerLevel level)) return true;

        for (QuestTask task : quest.tasks()) {
            if (!(task instanceof DeliverItemTask deliverTask)) continue;
            int resolved = 0;
            while (resolved < deliverTask.targetCount()
                    && resolveAndRecordDeliveryTarget(player, giver.getUUID(), level, giver.position(), giver, deliverTask, quest.id())) {
                resolved++;
            }
            if (resolved < deliverTask.targetCount()) {
                QuestAPI.LOGGER.debug("deliver_item for quest {} found only {}/{} targets, refusing it",
                        quest.id(), resolved, deliverTask.targetCount());
                PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
                for (UUID target : playerData.getPendingDeliveryTargets(giver.getUUID())) {
                    releaseQuestEntity(level.getEntity(target));
                }
                playerData.clearDeliveryTargets(giver.getUUID());
                QuestEntityAccess.setPlayerData(player, playerData);
                return false;
            }
            return true;
        }
        return true;
    }

    private static boolean resolveAndRecordDeliveryTarget(ServerPlayer player, UUID giverUuid, ServerLevel level, Vec3 origin,
                                                          Entity giver, DeliverItemTask deliverTask, ResourceLocation questId) {
        return resolveAndRecordDeliveryTarget(player, giverUuid, level, origin, giver, deliverTask, questId, null);
    }

    private static boolean resolveAndRecordDeliveryTarget(ServerPlayer player, UUID giverUuid, ServerLevel level, Vec3 origin,
                                                          Entity giver, DeliverItemTask deliverTask, ResourceLocation questId,
                                                          UUID excluded) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        Entity target = findNearestDeliveryTarget(giverUuid, giver, level, origin, deliverTask, playerData, excluded);
        if (target == null && deliverTask.spawnEntity().map(DeliverItemTask.SpawnEntityHelper::nearQuest).orElse(false)) {
            target = spawnDeliveryTarget(giverUuid, level, BlockPos.containing(origin), deliverTask);
        }

        if (target == null) {
            QuestAPI.LOGGER.warn("No deliver_item target found near {} for quest {}", giverUuid, questId);
            return false;
        }

        playerData.addDeliveryTarget(giverUuid, target.getUUID());
        QuestEntityAccess.setPlayerData(player, playerData);

        com.qeapi.util.QuestPersistence.hold(target);

        QuestAPI.LOGGER.debug("Resolved deliver_item target {} for player {} on quest {}",
                target.getUUID(), player.getName().getString(), questId);
        return true;
    }

    private static Entity findNearestDeliveryTarget(UUID giverUuid, Entity giver, ServerLevel level, Vec3 origin,
                                                    DeliverItemTask deliverTask, PlayerQuestData playerData, UUID excluded) {
        AABB searchBox = AABB.ofSize(origin,
                DELIVERY_TARGET_SEARCH_RADIUS * 2, DELIVERY_TARGET_SEARCH_RADIUS * 2, DELIVERY_TARGET_SEARCH_RADIUS * 2);
        Entity nearest = null;
        double nearestDistSq = Double.MAX_VALUE;
        for (Entity candidate : level.getEntities(giver, searchBox, c -> isLiveDeliveryCandidate(c)
                && !c.getUUID().equals(giverUuid)
                && !c.getUUID().equals(excluded)
                && isFreeDeliveryCandidate(c, playerData)
                && !playerData.isDeliveryTargetKnown(giverUuid, c.getUUID()) && deliverTask.matchesTargetSelector(c))) {
            double distSq = candidate.position().distanceToSqr(origin);
            if (distSq < nearestDistSq) {
                nearestDistSq = distSq;
                nearest = candidate;
            }
        }
        return nearest;
    }

    // A dying target is still in getEntities() until next tick, a portal target until setRemoved ran.
    private static boolean isLiveDeliveryCandidate(Entity candidate) {
        return candidate.isAlive() && !candidate.isRemoved() && !(candidate instanceof LivingEntity le && le.isDeadOrDying());
    }

    private static boolean isFreeDeliveryCandidate(Entity candidate, PlayerQuestData playerData) {
        return !playerData.hasDeliveryTargetValue(candidate.getUUID())
                && !candidate.getTags().contains(DELIVERY_TARGET_TAG);
    }

    public static final String DELIVERY_TARGET_TAG = "quest_api_delivery_target";

    private static Entity spawnDeliveryTarget(UUID giverUuid, ServerLevel level, BlockPos origin, DeliverItemTask deliverTask) {
        DeliverItemTask.SpawnEntityHelper helper = deliverTask.spawnEntity().orElseThrow();
        net.minecraft.world.entity.EntityType<?> type = pickSpawnType(deliverTask, level.random);
        if (type == null) {
            QuestAPI.LOGGER.warn("deliver_item spawn helper: no spawnable entity type in the target list for quest at {}", giverUuid);
            return null;
        }

        BlockPos spot = com.qeapi.util.SafeSpawnUtil.findSafeSpawn(
                level, origin, helper.blockDistance(), helper.yLevel(), level.random)
                .orElseGet(() -> {
                    QuestAPI.LOGGER.debug("deliver_item spawn helper found no safe spot near {} - falling back to the origin", giverUuid);
                    return origin;
                });

        Entity spawned = type.spawn(level, spot, net.minecraft.world.entity.MobSpawnType.EVENT);
        if (spawned == null) return null;
        if (spawned instanceof net.minecraft.world.entity.npc.Villager villager) {
            deliverTask.villagerFilter().applyTo(villager, level.random);
        }
        helper.entityTemplate().apply(spawned);
        spawned.addTag(DELIVERY_TARGET_TAG);
        return spawned;
    }

    private static net.minecraft.world.entity.EntityType<?> pickSpawnType(DeliverItemTask deliverTask, RandomSource random) {
        if (!deliverTask.targetEntityIds().isEmpty()) {
            ResourceLocation id = deliverTask.targetEntityIds().get(random.nextInt(deliverTask.targetEntityIds().size()));
            return BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        }
        for (var tag : deliverTask.targetEntityTags()) {
            var entries = BuiltInRegistries.ENTITY_TYPE.getTag(tag).orElse(null);
            if (entries != null && entries.size() > 0) {
                return entries.get(random.nextInt(entries.size())).value();
            }
        }
        return null;
    }

    public static void releaseDeliveryTargets(ServerLevel level, PlayerQuestData playerData, UUID giverUuid) {
        for (UUID target : playerData.getPendingDeliveryTargets(giverUuid)) {
            releaseQuestEntity(level.getEntity(target));
        }
        for (UUID target : playerData.getDeliveredTargets(giverUuid)) {
            releaseQuestEntity(level.getEntity(target));
        }
    }

    public static void endQuest(ServerPlayer player, PlayerQuestData playerData, UUID giverUuid) {
        endQuest(player, player.serverLevel(), playerData, giverUuid);
    }

    private static void endQuest(ServerPlayer player, ServerLevel level, PlayerQuestData playerData, UUID giverUuid) {
        List<Entity> targets = new ArrayList<>();
        for (UUID uuid : playerData.getPendingDeliveryTargets(giverUuid)) {
            Entity e = level.getEntity(uuid);
            if (e != null) targets.add(e);
        }
        for (UUID uuid : playerData.getDeliveredTargets(giverUuid)) {
            Entity e = level.getEntity(uuid);
            if (e != null && !targets.contains(e)) targets.add(e);
        }
        releaseDeliveryTargets(level, playerData, giverUuid);
        playerData.clearEntityProgress(giverUuid);
        if (progressSyncHandler != null) {
            progressSyncHandler.accept(player, giverUuid);
        }

        for (Entity target : targets) {
            if (deliveryClearedHandler != null && !playerData.hasDeliveryTargetValue(target.getUUID())) {
                deliveryClearedHandler.accept(player, target);
            }
            if (target.getTags().contains(DELIVERY_TARGET_TAG)) {
                target.discard();
            }
        }
    }

    // Works without the giver being loaded, PlayerQuestData is the source of truth.
    public static boolean abandonQuest(ServerPlayer player, UUID giverUuid) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        Optional<ResourceLocation> questId = playerData.getActiveQuestId(giverUuid);
        if (questId.isEmpty()) return false;

        Entity giver = null;
        for (ServerLevel level : player.server.getAllLevels()) {
            giver = level.getEntity(giverUuid);
            if (giver != null) break;
        }
        if (giver != null) {
            EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(giver);
            if (component != null) {
                QuestEntityAccess.setEntityQuestComponent(giver, component.withoutActiveQuest(player.getUUID()));
            }
        } else {
            com.qeapi.block.QuestBlockGiverRegistry.loadedGivers(player.server).stream()
                    .filter(block -> block.getGiverUuid().equals(giverUuid) && block.getQuestComponent() != null)
                    .forEach(block -> block.setQuestComponent(block.getQuestComponent().withoutActiveQuest(player.getUUID())));
        }

        endQuest(player, playerData, giverUuid);
        if (questId.flatMap(QuestManager::getQuest).flatMap(Quest::questLine).isPresent()) {
            playerData.setLineSelection(giverUuid, playerData.getLineSelection(giverUuid).withoutActiveLine());
        }
        QuestEntityAccess.setPlayerData(player, playerData);
        return true;
    }

    private static void releaseQuestEntity(Entity entity) {
        if (entity != null) com.qeapi.util.QuestPersistence.release(entity);
    }

    public static boolean hasDeliveryTargetNearby(Entity giver, DeliverItemTask deliverTask) {
        if (deliverTask.spawnEntity().map(DeliverItemTask.SpawnEntityHelper::nearQuest).orElse(false)) {
            return true;
        }
        if (!(giver.level() instanceof ServerLevel level)) return false;
        AABB searchBox = AABB.ofSize(giver.position(),
                DELIVERY_TARGET_SEARCH_RADIUS * 2, DELIVERY_TARGET_SEARCH_RADIUS * 2, DELIVERY_TARGET_SEARCH_RADIUS * 2);
        return level.getEntities(giver, searchBox, c -> deliverTask.matchesTargetSelector(c)
                && !c.getTags().contains(DELIVERY_TARGET_TAG)).size() >= deliverTask.targetCount();
    }

    // Runs on every mob death, keep the common case cheap.
    public static void onDeliveryTargetDied(LivingEntity dead) {
        if (!(dead instanceof net.minecraft.world.entity.Mob mob) || !mob.isPersistenceRequired()) return;
        if (!(dead.level() instanceof ServerLevel level)) return;

        UUID deadUuid = dead.getUUID();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
            if (!playerData.hasDeliveryTargetValue(deadUuid)) continue;

            for (UUID giverUuid : playerData.giversWaitingOn(deadUuid)) {
                handleDeliveryTargetLost(player, giverUuid, deadUuid, level, dead.position());
            }
        }
    }

    public static void onPersistentMobRemoved(Entity entity, Entity.RemovalReason reason) {
        if (!(entity.level() instanceof ServerLevel level)) return;

        UUID uuid = entity.getUUID();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
            if (!playerData.hasDeliveryTargetValue(uuid)) continue;
            for (UUID giverUuid : playerData.giversWaitingOn(uuid)) {
                handleDeliveryTargetLost(player, giverUuid, uuid, level, entity.position());
            }
        }

        if (reason == Entity.RemovalReason.DISCARDED) {
            onQuestEntityRemoved(entity);
        }
    }

    private static void handleDeliveryTargetLost(ServerPlayer player, UUID giverUuid, UUID lostTargetUuid, ServerLevel level, Vec3 lostPos) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        playerData.removeDeliveryTarget(giverUuid, lostTargetUuid);
        QuestEntityAccess.setPlayerData(player, playerData);

        QuestProgress progress = playerData.getAllProgress().get(giverUuid);
        if (progress == null) return;

        Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
        if (questOpt.isEmpty()) return;
        Quest quest = questOpt.get();

        DeliverItemTask deliverTask = quest.tasks().stream()
                .filter(DeliverItemTask.class::isInstance).map(DeliverItemTask.class::cast)
                .findFirst().orElse(null);
        if (deliverTask == null) return;

        Entity giver = level.getEntity(giverUuid);
        boolean reResolved = false;
        if (deliverTask.onTargetLost() == DeliverItemTask.OnTargetLost.RESOLVE_NEXT) {
            Vec3 origin = giver != null ? giver.position() : lostPos;
            reResolved = resolveAndRecordDeliveryTarget(player, giverUuid, level, origin, giver, deliverTask, quest.id(), lostTargetUuid);
        }

        if (!reResolved) {
            if (giver == null || !QuestEntityAccess.dismissQuest(player, giver)) {
                playerData = QuestEntityAccess.getPlayerData(player);
                endQuest(player, level, playerData, giverUuid);
                QuestEntityAccess.setPlayerData(player, playerData);
            }
            player.sendSystemMessage(net.minecraft.network.chat.Component
                    .translatable("message.quest_api.delivery_target_lost")
                    .withStyle(net.minecraft.ChatFormatting.RED));
        }
    }

    private static void consumeDeliveredItems(ServerPlayer player, DeliverItemTask deliverTask) {
        int remaining = deliverTask.amount();
        List<ItemStack> items = player.getInventory().items;
        ItemStack held = player.getMainHandItem();
        if (deliverTask.matches(held)) {
            int taken = Math.min(held.getCount(), remaining);
            held.shrink(taken);
            remaining -= taken;
        }
        for (int slot = 0; slot < items.size() && remaining > 0; slot++) {
            ItemStack stack = items.get(slot);
            if (!deliverTask.matches(stack)) continue;
            int taken = Math.min(stack.getCount(), remaining);
            stack.shrink(taken);
            remaining -= taken;
        }
        player.containerMenu.broadcastChanges();
    }

    public static boolean tryDeliverItem(ServerPlayer player, Entity targetEntity) {
        UUID targetUuid = targetEntity.getUUID();
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        boolean delivered = false;

        for (Map.Entry<UUID, QuestProgress> entry : new HashMap<>(playerData.getAllProgress()).entrySet()) {
            UUID giverUuid = entry.getKey();
            if (!playerData.getPendingDeliveryTargets(giverUuid).contains(targetUuid)) continue;

            QuestProgress progress = entry.getValue();
            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;
            Quest quest = questOpt.get();

            boolean firstDeliverTask = true;
            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (!(task instanceof DeliverItemTask deliverTask)) continue;
                boolean targetAlreadyPicked = firstDeliverTask;
                firstDeliverTask = false;
                if (progress.getTaskProgress(i) >= deliverTask.getTargetAmount()) continue;
                if (!quest.isTaskUnlocked(progress, i)) continue;
                if (!targetAlreadyPicked && !deliverTask.matchesTargetSelector(targetEntity)) continue;

                int have = deliverTask.countMatchingItems(player.getInventory().items);
                if (have < deliverTask.amount()) continue;
                consumeDeliveredItems(player, deliverTask);

                progress.setTaskProgress(i, Math.min(deliverTask.getTargetAmount(), progress.getTaskProgress(i) + deliverTask.amount()));
                playerData.markDelivered(giverUuid, targetUuid);
                delivered = true;
                com.qeapi.util.QuestPersistence.release(targetEntity);

                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, giverUuid, progress);
                syncProgressToClient(player, giverUuid, progress);
                checkQuestCompletion(player, giverUuid, quest, progress);

                if (deliveryClearedHandler != null) {
                    deliveryClearedHandler.accept(player, targetEntity);
                }

                player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                        "message.quest_api.item_delivered", deliverTask.getItemDisplayName()));

                QuestAPI.LOGGER.debug("Player {} delivered {}x {} to {} for quest {}",
                        player.getName().getString(), deliverTask.amount(), deliverTask.getItemDisplayName(),
                        targetUuid, quest.id());
            }
        }

        return delivered;
    }

public static void onPlayerMove(ServerPlayer player, Vec3 from, Vec3 to, double accumulatedDistance) {
        if (accumulatedDistance < 0.01) return;

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        boolean anyUpdated = false;

        if (playerData.getAllProgress().isEmpty()) {
            QuestAPI.LOGGER.debug("Player {} has no active quests for movement tracking", player.getName().getString());
            return;
        }

        QuestAPI.LOGGER.debug("Player {} has {} active quest(s), checking for BlocksTraveledTask",
                player.getName().getString(), playerData.getAllProgress().size());

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof BlocksTraveledTask && quest.isTaskUnlocked(progress, i)) {
                    int previousProgress = progress.getTaskProgress(i);
                    progress.addTaskProgress(i, (int) Math.floor(accumulatedDistance));
                    updated = true;

                    QuestAPI.LOGGER.debug("Player {} traveled {} blocks for quest task ({}/{})",
                            player.getName().getString(),
                            (int) Math.floor(accumulatedDistance),
                            progress.getTaskProgress(i),
                            ((BlocksTraveledTask) task).distance());
                }
            }

            if (updated) {
                anyUpdated = true;
                updateEntityComponent(player, entityUuid, progress);
                int currentProgress = progress.getTaskProgress(0);
                if (currentProgress % 10 == 0 || currentProgress % 10 > (currentProgress - (int) Math.floor(accumulatedDistance)) % 10) {
                    syncProgressToClient(player, entityUuid, progress);
                }
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }

        if (anyUpdated) {
            QuestEntityAccess.setPlayerData(player, playerData);
        }
    }

    public static void onPlayerMove(ServerPlayer player, Vec3 from, Vec3 to) {
        double distance = from.distanceTo(to);
        onPlayerMove(player, from, to, distance);
    }

    public static void onItemUsed(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof ItemUsedTask useTask) {
                    if (useTask.matches(stack) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} used {} for quest task ({}/{})",
                                player.getName().getString(),
                                BuiltInRegistries.ITEM.getKey(stack.getItem()),
                                progress.getTaskProgress(i),
                                useTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onSpellCast(ServerPlayer player, ResourceLocation spellId) {
        QuestConditionHandler.post(player, new ConditionEvent.SpellCast(spellId));
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof SpellCastTask castTask) {
                    if (castTask.matches(player.serverLevel(), spellId) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} cast spell {} for quest task ({}/{})",
                                player.getName().getString(), spellId,
                                progress.getTaskProgress(i), castTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onPotionBrewed(ServerPlayer player, ItemStack potionStack) {
        if (potionStack.isEmpty()) return;

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof BrewPotionTask brewTask) {
                    if (brewTask.matches(potionStack) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} brewed a potion for quest task ({}/{})",
                                player.getName().getString(),
                                progress.getTaskProgress(i),
                                brewTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onBlockMined(ServerPlayer player, BlockState minedState, BlockPos pos) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof MineBlockTask mineTask) {
                    if (mineTask.matches(minedState) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} mined {} for quest task ({}/{})",
                                player.getName().getString(),
                                BuiltInRegistries.BLOCK.getKey(minedState.getBlock()),
                                progress.getTaskProgress(i), mineTask.amount());
                    }
                } else if (task instanceof HarvestCropsTask harvestTask) {
                    if (harvestTask.matches(minedState, player.serverLevel(), pos) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} harvested {} for quest task ({}/{})",
                                player.getName().getString(),
                                BuiltInRegistries.BLOCK.getKey(minedState.getBlock()),
                                progress.getTaskProgress(i), harvestTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onBlockPlaced(ServerPlayer player, BlockState placed, BlockPos pos) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            QuestProgress progress = entry.getValue();
            Quest quest = QuestManager.getQuest(progress.getQuestId()).orElse(null);
            if (quest == null) continue;

            boolean updated = false;
            for (int i = 0; i < quest.tasks().size(); i++) {
                if (quest.tasks().get(i) instanceof com.qeapi.quest.task.PlantCropsTask plantTask
                        && plantTask.matches(placed, player.serverLevel(), pos) && quest.isTaskUnlocked(progress, i)) {
                    progress.incrementTaskProgress(i);
                    updated = true;
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entry.getKey(), progress);
                syncProgressToClient(player, entry.getKey(), progress);
                checkQuestCompletion(player, entry.getKey(), quest, progress);
            }
        }
    }

    public static void onFishCaught(ServerPlayer player, Collection<ItemStack> caughtItems, FishingHook hookEntity) {
        if (caughtItems.isEmpty()) return;
        if (!(hookEntity.level() instanceof ServerLevel level)) return;
        BlockPos bobberPos = hookEntity.blockPosition();

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof FishingTask fishingTask) {
                    for (ItemStack caught : caughtItems) {
                        if (fishingTask.matches(caught, level, bobberPos) && quest.isTaskUnlocked(progress, i)) {
                            progress.incrementTaskProgress(i);
                            updated = true;

                            QuestAPI.LOGGER.debug("Player {} caught {} for quest task ({}/{})",
                                    player.getName().getString(),
                                    BuiltInRegistries.ITEM.getKey(caught.getItem()),
                                    progress.getTaskProgress(i), fishingTask.amount());
                        }
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onAnvilUsed(ServerPlayer player, ItemStack before, ItemStack after) {
        if (after.isEmpty()) return;

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof AnvilTask anvilTask) {
                    if (anvilTask.matches(before, after) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} repaired {} at an anvil for quest task ({}/{})",
                                player.getName().getString(),
                                BuiltInRegistries.ITEM.getKey(after.getItem()),
                                progress.getTaskProgress(i), anvilTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onItemSmithed(ServerPlayer player, ItemStack result) {
        if (result.isEmpty()) return;

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof SmithingTask smithingTask) {
                    if (smithingTask.matches(result) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} smithed {} for quest task ({}/{})",
                                player.getName().getString(),
                                BuiltInRegistries.ITEM.getKey(result.getItem()),
                                progress.getTaskProgress(i), smithingTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onItemCrafted(ServerPlayer player, ItemStack result) {
        if (result.isEmpty()) return;

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof CraftingTask craftingTask) {
                    if (craftingTask.matches(result) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} crafted {} for quest task ({}/{})",
                                player.getName().getString(),
                                BuiltInRegistries.ITEM.getKey(result.getItem()),
                                progress.getTaskProgress(i), craftingTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onItemEnchanted(ServerPlayer player, ItemStack enchantedItem) {
        if (enchantedItem.isEmpty()) return;

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof EnchantingTask enchantingTask) {
                    if (enchantingTask.matches(player.serverLevel(), enchantedItem) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} enchanted {} for quest task ({}/{})",
                                player.getName().getString(),
                                BuiltInRegistries.ITEM.getKey(enchantedItem.getItem()),
                                progress.getTaskProgress(i), enchantingTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onSpellBound(ServerPlayer player, ResourceLocation spellId, ResourceLocation spellPoolId, boolean isComplete) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof SpellBindTask spellBindTask) {
                    if (spellBindTask.matches(spellId, spellPoolId) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} bound a spell (pool {}) for quest task ({}/{})",
                                player.getName().getString(), spellPoolId,
                                progress.getTaskProgress(i), spellBindTask.amount());
                    }
                } else if (isComplete && task instanceof SpellPoolCompleteTask poolCompleteTask) {
                    if (poolCompleteTask.matches(spellPoolId) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} completed spell pool {} for quest task ({}/{})",
                                player.getName().getString(), spellPoolId,
                                progress.getTaskProgress(i), poolCompleteTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onSpellPoolCompleted(ServerPlayer player, ResourceLocation spellPoolId) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof SpellPoolCompleteTask poolCompleteTask) {
                    if (poolCompleteTask.matches(spellPoolId) && quest.isTaskUnlocked(progress, i)) {
                        progress.incrementTaskProgress(i);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} created a spellbook for pool {} for quest task ({}/{})",
                                player.getName().getString(), spellPoolId,
                                progress.getTaskProgress(i), poolCompleteTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void completeFindStructureTask(ServerPlayer player, UUID giverUuid, int taskIndex) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        QuestProgress progress = playerData.getAllProgress().get(giverUuid);
        if (progress == null) return;

        Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
        if (questOpt.isEmpty()) return;

        progress.setTaskProgress(taskIndex, 1);
        QuestEntityAccess.setPlayerData(player, playerData);
        updateEntityComponent(player, giverUuid, progress);
        syncProgressToClient(player, giverUuid, progress);
        checkQuestCompletion(player, giverUuid, questOpt.get(), progress);
    }

    public static void onStructureEntered(ServerPlayer player, ResourceLocation structureId) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof FindStructureTask findTask) {
                    if (findTask.structureId().equals(structureId)
                            && progress.getTaskProgress(i) < 1
                            && findTask.matchesPowerLevel(player.serverLevel(), player.blockPosition())
                            && quest.isTaskUnlocked(progress, i)) {
                        progress.setTaskProgress(i, 1);
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} found structure {} for quest task",
                                player.getName().getString(), structureId);
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onEffectApplied(LivingEntity target, MobEffectInstance instance, Entity source) {
        if (target.level().isClientSide) return;
        if (target instanceof ServerPlayer receiver) {
            QuestConditionHandler.post(receiver, new ConditionEvent.EffectReceived(instance, source));
        }
        if (!(source instanceof ServerPlayer player)) return;

        boolean isSelf = target == source;

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof ApplyStatusEffectTask effectTask && effectTask.matches(instance, isSelf, player, target.level())
                        && quest.isTaskUnlocked(progress, i)) {
                    progress.incrementTaskProgress(i);
                    updated = true;

                    QuestAPI.LOGGER.debug("Player {} applied effect {} for quest task ({}/{})",
                            player.getName().getString(), BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect().value()),
                            progress.getTaskProgress(i), effectTask.amount());
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onDamageDealt(LivingEntity target, DamageSource source, float amount) {
        if (target.level().isClientSide) return;
        if (amount <= 0) return;

        ServerPlayer player = null;
        if (source.getEntity() instanceof ServerPlayer direct) {
            player = direct;
        } else if (source.getDirectEntity() instanceof ServerPlayer indirect) {
            player = indirect;
        }
        if (player == null) return;

        QuestServerEvents.applyHitCooldown(player, target);
        QuestConditionHandler.recordAttacker(target, player);
        QuestConditionHandler.post(player, new ConditionEvent.DamageDealt(target, amount));

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        Level level = target.level();

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof DealDamageAmountTask damageTask
                        && damageTask.matches(target, source, level, player)
                        && quest.isTaskUnlocked(progress, i)) {
                    progress.addTaskProgress(i, Math.round(amount));
                    updated = true;

                    QuestAPI.LOGGER.debug("Player {} dealt {} damage for quest task ({}/{})",
                            player.getName().getString(), amount, progress.getTaskProgress(i), damageTask.getTargetAmount());
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    private static final double HEAL_ATTRIBUTION_RANGE = 32.0;

    public static void onEntityHealed(LivingEntity healed, float amount) {
        if (healed.level().isClientSide) return;
        if (amount <= 0) return;
        if (!(healed.level() instanceof ServerLevel level)) return;

        if (healed instanceof ServerPlayer selfHealer) {
            creditHealingAmount(selfHealer, healed, amount, true, Optional.empty(), level);
        }

        if (!SpellEngineCompat.isLoaded()) return;

        long currentTick = level.getGameTime();
        AABB searchBox = AABB.ofSize(healed.position(),
                HEAL_ATTRIBUTION_RANGE * 2, HEAL_ATTRIBUTION_RANGE * 2, HEAL_ATTRIBUTION_RANGE * 2);
        for (ServerPlayer candidate : level.players()) {
            if (candidate == healed || !searchBox.intersects(candidate.getBoundingBox())) continue;
            Optional<ResourceLocation> recentSpell = SpellEngineCompat.recentCastSpellId(candidate.getUUID(), currentTick);
            if (recentSpell.isEmpty()) continue;
            creditHealingAmount(candidate, healed, amount, false, recentSpell, level);
        }
    }

    private static void creditHealingAmount(ServerPlayer player, LivingEntity healed, float amount, boolean isSelf,
                                             Optional<ResourceLocation> castSpellId, ServerLevel level) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof DoHealingAmountTask healTask
                        && healTask.matches(healed, isSelf, castSpellId, level)
                        && quest.isTaskUnlocked(progress, i)) {
                    progress.addTaskProgress(i, Math.round(amount));
                    updated = true;

                    QuestAPI.LOGGER.debug("Player {} healed {} for quest task ({}/{})",
                            player.getName().getString(), amount, progress.getTaskProgress(i), healTask.getTargetAmount());
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onBiomeEntered(ServerPlayer player, ResourceLocation biomeId) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof VisitBiomeTask visitTask && quest.isTaskUnlocked(progress, i)) {
                    Optional<ResourceLocation> matched = visitTask.matchedBiomeAt(level, pos);
                    if (matched.isPresent() && playerData.recordVisitedBiome(entityUuid, i, matched.get())) {
                        int distinctCount = playerData.getVisitedBiomes(entityUuid, i).size();
                        progress.setTaskProgress(i, Math.min(distinctCount, visitTask.amount()));
                        updated = true;

                        QuestAPI.LOGGER.debug("Player {} visited new biome {} for quest task ({}/{})",
                                player.getName().getString(), matched.get(), distinctCount, visitTask.amount());
                    }
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void onQuestEntityRemoved(Entity entity) {
        if (entity.level().isClientSide) return;

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(entity);
        if (component == null) return;

        ServerLevel level = (ServerLevel) entity.level();
        UUID entityUuid = entity.getUUID();

        for (UUID playerId : component.activeQuests().keySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(playerId);
            if (player != null) {
                PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
                endQuest(player, playerData, entityUuid);
                QuestEntityAccess.setPlayerData(player, playerData);

                player.sendSystemMessage(
                        net.minecraft.network.chat.Component.translatable("message.quest_api.quest_cancelled")
                );

                QuestAPI.LOGGER.debug("Quest cancelled for player {} (entity {} removed)",
                        player.getName().getString(), entityUuid);
            }
        }
    }

    private static final double RAID_TRIAL_CREDIT_RANGE = 32.0;

    public static void onRaidComplete(ServerLevel level, net.minecraft.core.BlockPos center, int raidLevel) {
        AABB searchBox = AABB.ofSize(net.minecraft.world.phys.Vec3.atCenterOf(center),
                RAID_TRIAL_CREDIT_RANGE * 2, RAID_TRIAL_CREDIT_RANGE * 2, RAID_TRIAL_CREDIT_RANGE * 2);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, searchBox)) {
            creditRaidComplete(player, raidLevel);
        }
    }

    private static void creditRaidComplete(ServerPlayer player, int raidLevel) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof RaidCompleteTask raidTask && raidTask.matches(raidLevel)
                        && quest.isTaskUnlocked(progress, i)) {
                    progress.incrementTaskProgress(i);
                    updated = true;

                    QuestAPI.LOGGER.debug("Player {} credited for raid completion (level {}) for quest task ({}/{})",
                            player.getName().getString(), raidLevel, progress.getTaskProgress(i), raidTask.amount());
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    // Vanilla ejects one reward per detected player, so without dedup N players would each be credited N times.
    private static final Map<String, Long> lastTrialSpawnerCredit = new HashMap<>();
    private static final long TRIAL_SPAWNER_CREDIT_WINDOW_TICKS = 400;

    public static void onTrialSpawnerComplete(ServerLevel level, net.minecraft.core.BlockPos pos, boolean isOminous) {
        String key = level.dimension().location() + "@" + pos;
        long now = level.getGameTime();
        lastTrialSpawnerCredit.values().removeIf(tick -> now - tick >= TRIAL_SPAWNER_CREDIT_WINDOW_TICKS);
        Long last = lastTrialSpawnerCredit.get(key);
        if (last != null && now - last < TRIAL_SPAWNER_CREDIT_WINDOW_TICKS) {
            return;
        }
        lastTrialSpawnerCredit.put(key, now);

        AABB searchBox = AABB.ofSize(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                RAID_TRIAL_CREDIT_RANGE * 2, RAID_TRIAL_CREDIT_RANGE * 2, RAID_TRIAL_CREDIT_RANGE * 2);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, searchBox)) {
            creditTrialSpawnerComplete(player, isOminous);
        }
    }

    private static void creditTrialSpawnerComplete(ServerPlayer player, boolean isOminous) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            UUID entityUuid = entry.getKey();
            QuestProgress progress = entry.getValue();

            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;

            Quest quest = questOpt.get();
            boolean updated = false;

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (task instanceof TrialSpawnerCompleteTask trialTask && trialTask.matches(isOminous)
                        && quest.isTaskUnlocked(progress, i)) {
                    progress.incrementTaskProgress(i);
                    updated = true;

                    QuestAPI.LOGGER.debug("Player {} credited for trial spawner completion (ominous={}) for quest task ({}/{})",
                            player.getName().getString(), isOminous, progress.getTaskProgress(i), trialTask.amount());
                }
            }

            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                updateEntityComponent(player, entityUuid, progress);
                syncProgressToClient(player, entityUuid, progress);
                checkQuestCompletion(player, entityUuid, quest, progress);
            }
        }
    }

    public static void checkQuestCompletion(ServerPlayer player, UUID entityUuid,
                                              Quest quest, QuestProgress progress) {
        if (quest.isComplete(progress)) {
            Entity questEntity = resolveQuestEntity(player, entityUuid);
            String entityName = com.qeapi.util.EntityNameResolver.resolve(questEntity);
            sendHudMessage(player, net.minecraft.network.chat.Component.translatable(
                    "hud.quest_api.all_tasks_completed", quest.getDisplayName(), entityName));

            QuestAPI.LOGGER.debug("Player {} completed quest {}",
                    player.getName().getString(), quest.id());
        }
    }

    private static Entity resolveQuestEntity(ServerPlayer player, UUID entityUuid) {
        return player.serverLevel().getEntity(entityUuid);
    }

    public static boolean isInGiverRange(ServerPlayer player, Entity giver) {
        double range = com.qeapi.config.QuestAPIFunctionalConfig.get().interaction_range;
        return player.level() == giver.level() && player.distanceToSqr(giver) <= range * range;
    }

    public static boolean isTierLocked(List<com.qeapi.quest.QuestPool> pools, com.qeapi.component.EntityQuestComponent component,
                                       net.minecraft.server.level.ServerPlayer player, java.util.UUID giverUuid, Quest quest) {
        return component.poolBehavior().isLocked(pools, quest,
                com.qeapi.api.QuestEntityAccess.getSettledQuests(player, giverUuid, component),
                component.getChosenQuestGroup(player.getUUID()),
                com.qeapi.api.QuestEntityAccess.getPlayerData(player).getLineSelection(giverUuid).activeLine());
    }

    @Deprecated
    public static boolean isTierLocked(List<com.qeapi.quest.QuestPool> pools, Quest quest, Set<ResourceLocation> completedQuests) {
        return com.qeapi.quest.PoolBehavior.DEFAULT.isLocked(pools, quest, completedQuests, java.util.Optional.empty(), java.util.Optional.empty());
    }

    public static final ResourceLocation HUD_SOURCE = QuestAPI.id("messages");

    public static void sendHudMessage(ServerPlayer player, net.minecraft.network.chat.Component message) {
        sendHudMessage(player, message, 0xFFFFFF, 0);
    }

    public static void sendHudMessage(ServerPlayer player, net.minecraft.network.chat.Component message, int color, int priority) {
        com.mrpg_lib.api.hud.RpgHudServer.sendText(player, com.mrpg_lib.api.hud.HudText.builder(HUD_SOURCE, message)
                .animation(com.mrpg_lib.api.hud.HudPresets.FADE, com.mrpg_lib.api.hud.HudPresets.FADE_OUT)
                .timing(5, 60, 20)
                .scale(1.25f)
                .color(color)
                .priority(priority)
                .build());
    }

    public static void updateEntityComponent(ServerPlayer player, UUID entityUuid, QuestProgress progress) {
        Entity questEntity = resolveQuestEntity(player, entityUuid);
        if (questEntity == null) {
            QuestAPI.LOGGER.debug("Quest entity {} not found for progress update - entity may be unloaded", entityUuid);
            return;
        }

        EntityQuestComponent component = QuestEntityAccess.getEntityQuestComponent(questEntity);
        if (component == null) {
            QuestAPI.LOGGER.warn("Entity {} has no quest component attached", entityUuid);
            return;
        }

        if (!component.hasActiveQuest(player.getUUID())) {
            QuestAPI.LOGGER.warn("Entity {} has no active quest for player {}", entityUuid, player.getName().getString());
            return;
        }

        EntityQuestComponent updated = component.withUpdatedProgress(player.getUUID(), progress);
        QuestEntityAccess.setEntityQuestComponent(questEntity, updated);

        QuestAPI.LOGGER.debug("Updated entity {} quest component - task progress: {}",
                entityUuid, progress.getAllTaskProgress());
    }

    public static void syncProgressToClient(ServerPlayer player, UUID entityUuid, QuestProgress progress) {
        if (progressSyncHandler != null) {
            progressSyncHandler.accept(player, entityUuid);
        }
        com.qeapi.quest.tracking.QuestTracking.onProgress(player, entityUuid, progress);
    }
}
