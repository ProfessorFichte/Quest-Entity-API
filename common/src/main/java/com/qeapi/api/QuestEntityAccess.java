package com.qeapi.api;

import com.qeapi.QuestAPI;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.QuestManager;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestPool;
import com.qeapi.quest.QuestProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Public API for interacting with the Quest Entity system.
 * Use this class to programmatically manage quests.
 */
public final class QuestEntityAccess {

    private QuestEntityAccess() {}

    // set by platform init
    private static Function<Entity, EntityQuestComponent> entityComponentGetter;
    private static BiConsumer<Entity, EntityQuestComponent> entityComponentSetter;
    private static Function<ServerPlayer, PlayerQuestData> playerDataGetter;
    private static BiConsumer<ServerPlayer, PlayerQuestData> playerDataSetter;
    private static Consumer<Entity> nearbyResyncTrigger;
    private static AvailableQuestsResolver availableQuestsResolver;

    public interface AvailableQuestsResolver {
        List<Quest> resolve(List<QuestPool> pools, EntityQuestComponent component, ServerPlayer player, Entity entity);
    }

    // Wires the platform's per-player quest selection; called by platform init code.
    public static void initAvailableQuestsResolver(AvailableQuestsResolver resolver) {
        availableQuestsResolver = resolver;
    }

    /**
     * Quests the player may see in the menu of a giver: what is currently offered to them,
     * or every quest of the pools (including locked ones) for operators.
     */
    public static List<Quest> getVisibleQuests(ServerPlayer player, Entity giver, EntityQuestComponent component, List<QuestPool> pools) {
        if (player.hasPermissions(2) || availableQuestsResolver == null) {
            List<Quest> all = new java.util.ArrayList<>();
            for (QuestPool pool : pools) {
                all.addAll(pool.getAllQuests());
            }
            return all;
        }
        return availableQuestsResolver.resolve(pools, component, player, giver);
    }

    // Wires the platform-specific implementations; called by platform init code.
    public static void init(
            Function<Entity, EntityQuestComponent> entityGetter,
            BiConsumer<Entity, EntityQuestComponent> entitySetter,
            Function<ServerPlayer, PlayerQuestData> playerGetter,
            BiConsumer<ServerPlayer, PlayerQuestData> playerSetter
    ) {
        entityComponentGetter = entityGetter;
        entityComponentSetter = entitySetter;
        playerDataGetter = playerGetter;
        playerDataSetter = playerSetter;
        QuestAPI.LOGGER.debug("QuestEntityAccess initialized with platform-specific implementations");
    }

    // Wires the platform's forceResyncForNearbyPlayers; called by platform init code alongside init() above.
    public static void initNearbyResyncTrigger(Consumer<Entity> resyncTrigger) {
        nearbyResyncTrigger = resyncTrigger;
    }

    // for state changes made from common code, which can't call the platform's own forceResyncForNearbyPlayers directly
    public static void forceResyncNearbyPlayers(Entity entity) {
        if (nearbyResyncTrigger != null) {
            nearbyResyncTrigger.accept(entity);
        }
    }

    /**
     * Opens the quest menu for a player interacting with an entity.
     * Used by {@link QuestEntity#onQuestInteraction} for mod-author-implemented quest entities.
     */
    public static void openQuestMenu(ServerPlayer player, Entity entity) {
        EntityQuestComponent component = getEntityQuestComponent(entity);
        Optional<QuestPool> poolOpt = getQuestPool(entity);
        if (component == null || poolOpt.isEmpty()) {
            QuestAPI.LOGGER.debug("No quest pool found for entity {} when opening quest menu", entity.getId());
            return;
        }

        List<Quest> visible = getVisibleQuests(player, entity, component, component.getAllQuestPools());
        com.qeapi.command.QuestCommands.QuestGuiOpener.open(player, entity.getId(), component, visible);
    }

    /**
     * The entity's component, created from {@link QuestEntity#getQuestPoolId()} the first time
     * a quest entity is seen. Other entities only get what they already have.
     */
    public static EntityQuestComponent getOrCreateComponent(Entity entity) {
        EntityQuestComponent component = getEntityQuestComponent(entity);
        if (component == null && entity instanceof QuestEntity questEntity && questEntity.getQuestPoolId() != null
                && !entity.level().isClientSide()) {
            component = EntityQuestComponent.create(questEntity.getQuestPoolId());
            setEntityQuestComponent(entity, component);
        }
        return component;
    }

    /**
     * Quest pool for an entity, resolved from its quest pool tag.
     */
    public static Optional<QuestPool> getQuestPool(Entity entity) {
        ResourceLocation tagId = getQuestPoolId(entity);
        if (tagId == null) return Optional.empty();

        return QuestManager.getQuestPoolFromTag(tagId);
    }

    /**
     * Quest pool tag ID for an entity, or null if it doesn't have quests.
     */
    public static ResourceLocation getQuestPoolId(Entity entity) {
        if (entity instanceof QuestEntity questEntity) {
            return questEntity.getQuestPoolId();
        }

        EntityQuestComponent component = getEntityQuestComponent(entity);
        return component != null ? component.questPoolId() : null;
    }

    /**
     * The EntityQuestComponent attached to an entity, or null if not present.
     */
    public static EntityQuestComponent getEntityQuestComponent(Entity entity) {
        if (entityComponentGetter != null) {
            return entityComponentGetter.apply(entity);
        }
        return null;
    }

    public static void setEntityQuestComponent(Entity entity, EntityQuestComponent component) {
        if (entityComponentSetter != null) {
            entityComponentSetter.accept(entity, component);
        }
    }

    /**
     * The player's quest data, or a new empty instance if not present.
     */
    public static PlayerQuestData getPlayerData(ServerPlayer player) {
        if (playerDataGetter != null) {
            PlayerQuestData data = playerDataGetter.apply(player);
            return data != null ? data : new PlayerQuestData();
        }
        return new PlayerQuestData();
    }

    public static void setPlayerData(ServerPlayer player, PlayerQuestData data) {
        if (playerDataSetter != null) {
            playerDataSetter.accept(player, data);
        }
    }

    /**
     * Accepts a quest for a player from an entity. Returns false if requirements aren't met,
     * the player already has an active quest with this entity, or a deliver_item target can't be found.
     */
    public static boolean acceptQuest(ServerPlayer player, Entity entity, ResourceLocation questId) {
        Optional<QuestPool> poolOpt = getQuestPool(entity);
        if (poolOpt.isEmpty()) return false;

        Quest quest = findQuestById(poolOpt.get(), questId);
        if (quest == null) return false;

        if (!quest.meetsRequirements(player)) {
            return false;
        }

        PlayerQuestData playerData = getPlayerData(player);
        if (playerData.hasActiveQuestForEntity(entity.getUUID())) {
            return false;
        }
        EntityQuestComponent existing = getEntityQuestComponent(entity);
        if (existing != null && existing.hasActiveQuest(player.getUUID())) {
            return false;
        }

        com.qeapi.quest.QuestProgress started = playerData.startQuest(entity.getUUID(), questId);
        playerData.recordEntityLocation(entity);
        for (int i = 0; i < quest.tasks().size(); i++) {
            quest.tasks().get(i).onAccepted(player, started, i);
        }
        setPlayerData(player, playerData);

        EntityQuestComponent component = getEntityQuestComponent(entity);
        if (component != null) {
            EntityQuestComponent updated = component.withActiveQuest(
                    player.getUUID(),
                    EntityQuestComponent.ActiveQuestData.create(questId)
            );
            setEntityQuestComponent(entity, updated);

            // one-way: once accepted from, this giver is protected from despawning for good, even after every quest with it wraps up
            if (entity instanceof Mob mob) {
                mob.setPersistenceRequired();
            }
        }

        if (!com.qeapi.event.QuestEventHandler.resolveDeliveryTargetIfNeeded(player, entity, quest)) {
            dismissQuest(player, entity);
            return false;
        }
        // no-op unless quest has a provides_map task
        com.qeapi.event.QuestEventHandler.grantStructureMapIfNeeded(player, quest);
        com.qeapi.event.QuestEventHandler.playAcceptSound(player, quest, component);

        QuestAPI.LOGGER.debug("Player {} accepted quest {} from entity {}",
                player.getName().getString(), questId, entity.getId());
        return true;
    }

    /**
     * Dismisses a player's active quest with an entity. Returns false if none was active.
     */
    public static boolean dismissQuest(ServerPlayer player, Entity entity) {
        PlayerQuestData playerData = getPlayerData(player);
        if (!playerData.hasActiveQuestForEntity(entity.getUUID())) {
            return false;
        }

        com.qeapi.event.QuestEventHandler.endQuest(player, playerData, entity.getUUID());
        setPlayerData(player, playerData);

        EntityQuestComponent component = getEntityQuestComponent(entity);
        if (component != null) {
            EntityQuestComponent updated = component.withoutActiveQuest(player.getUUID());
            setEntityQuestComponent(entity, updated);
        }

        QuestAPI.LOGGER.debug("Player {} dismissed quest from entity {}",
                player.getName().getString(), entity.getId());
        return true;
    }

    /**
     * Completes a quest and grants rewards, if the player's active quest for this entity is complete.
     */
    public static boolean completeQuest(ServerPlayer player, Entity entity) {
        PlayerQuestData playerData = getPlayerData(player);
        Optional<ResourceLocation> activeQuestId = playerData.getActiveQuestId(entity.getUUID());

        if (activeQuestId.isEmpty()) return false;

        EntityQuestComponent activeComponent = getEntityQuestComponent(entity);
        Quest quest = null;
        if (activeComponent != null) {
            for (QuestPool pool : activeComponent.getAllQuestPools()) {
                quest = findQuestById(pool, activeQuestId.get());
                if (quest != null) break;
            }
        }
        if (quest == null) return false;

        QuestProgress progress = playerData.getProgressForEntity(entity.getUUID()).orElse(null);
        if (progress == null) return false;

        if (!quest.isComplete(progress)) {
            return false;
        }

        // No reward-choice-pool selection here (that's only made via the GUI claim flow), so pools are left empty.
        java.util.List<java.util.List<Integer>> emptyPoolChoices = quest.rewardChoicePools().stream()
                .map(pool -> java.util.List.<Integer>of())
                .toList();
        com.qeapi.network.ClaimRewardsHelper.consumeBringItemTasks(player, quest, progress, java.util.List.of());
        quest.grantRewards(player, entity, emptyPoolChoices);
        com.qeapi.event.QuestEventHandler.grantVillagerTradeXp(entity, quest.tier());
        EntityQuestComponent component = getEntityQuestComponent(entity);
        com.qeapi.event.QuestEventHandler.playClaimEffects(player, quest, component);

        com.qeapi.event.QuestEventHandler.endQuest(player, playerData, entity.getUUID());
        setPlayerData(player, playerData);

        if (component != null) {
            EntityQuestComponent updated = component.withCompletedQuest(player.getUUID(), activeQuestId.get(),
                    player.serverLevel().getDayTime());
            setEntityQuestComponent(entity, updated);
            recordQuestCompletionHistory(player, entity, quest);
            resolveQuestLineIfNeeded(player, entity, updated, quest);
        }
        com.qeapi.advancement.QuestCompleteTrigger.INSTANCE.trigger(player, activeQuestId.get());

        QuestAPI.LOGGER.debug("Player {} completed quest {} from entity {}",
                player.getName().getString(), activeQuestId.get(), entity.getId());
        return true;
    }

    // Records this completion in the player's Journal history - call alongside every
    // component.withCompletedQuest(...) on the entity's own component (there's no single choke
    // point for that, so this needs to be called explicitly at each claim/force-complete path).
    public static void recordQuestCompletionHistory(ServerPlayer player, Entity entity, Quest quest) {
        PlayerQuestData playerData = getPlayerData(player);
        playerData.recordCompletedQuest(quest.id(), entity.getUUID(),
                PlayerQuestData.QuestGiverLocation.of(entity), quest.tier(), System.currentTimeMillis());
        setPlayerData(player, playerData);
    }

    // the root of a quest line never goes through the normal accept/entityProgress pipeline
    public static boolean isLineRootQuest(Quest quest) {
        return quest.tasks().size() == 1 && quest.tasks().get(0) instanceof com.qeapi.quest.task.QuestLineChoiceTask;
    }

    // Public so command/networking code doesn't need its own duplicate of this search.
    public static Quest findQuestById(QuestPool pool, ResourceLocation questId) {
        for (List<Quest> tierQuests : pool.getQuestsByTier().values()) {
            for (Quest quest : tierQuests) {
                if (quest.id().equals(questId)) {
                    return quest;
                }
            }
        }
        return null;
    }

    // if every other step of this quest's line is now completed too, marks the line resolved - that's what lights up the root's Claim button
    public static void resolveQuestLineIfNeeded(ServerPlayer player, Entity entity,
                                                 EntityQuestComponent postGrantComponent, Quest quest) {
        if (quest.questLine().isEmpty()) return;
        String lineId = quest.questLine().get();

        boolean allStepsComplete = true;
        outer:
        for (QuestPool pool : postGrantComponent.getAllQuestPools()) {
            for (Quest candidate : pool.getAllQuests()) {
                if (candidate.questLine().isPresent() && candidate.questLine().get().equals(lineId)
                        && !postGrantComponent.hasCompletedQuest(player.getUUID(), candidate.id())) {
                    allStepsComplete = false;
                    break outer;
                }
            }
        }

        if (allStepsComplete) {
            PlayerQuestData playerData = getPlayerData(player);
            PlayerQuestData.LineSelectionState state = playerData.getLineSelection(entity.getUUID());
            playerData.setLineSelection(entity.getUUID(), state.withResolvedLine(lineId));
            setPlayerData(player, playerData);
        }
    }
}
