package com.qeapi.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.block.QuestBlockEntity;
import com.qeapi.block.QuestBlockGiverRegistry;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.EntityQuestTag;
import com.qeapi.data.QuestManager;
import com.qeapi.event.QuestStructurePlacer;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestPool;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.task.FindStructureTask;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class QuestCommands {

    private static final SuggestionProvider<CommandSourceStack> QUEST_IDS = (context, builder) ->
            SharedSuggestionProvider.suggestResource(QuestManager.getAllQuests().stream().map(Quest::id), builder);

    private static final SuggestionProvider<CommandSourceStack> QUEST_TAGS = (context, builder) ->
            SharedSuggestionProvider.suggestResource(QuestManager.getAllEntityQuestTags().stream().map(EntityQuestTag::getId), builder);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("quest_api")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("give_tag")
                        .then(Commands.argument("entity", EntityArgument.entity())
                                .then(Commands.argument("tag", ResourceLocationArgument.id())
                                        .suggests(QUEST_TAGS)
                                        .executes(QuestCommands::giveQuestTag))))
                .then(Commands.literal("spawn")
                        .then(Commands.argument("entity_type", ResourceLocationArgument.id())
                                .suggests(SuggestionProviders.SUMMONABLE_ENTITIES)
                                .then(Commands.argument("tag", ResourceLocationArgument.id())
                                        .suggests(QUEST_TAGS)
                                        .executes(QuestCommands::spawnWithTag))))
                .then(Commands.literal("spawn_quest")
                        .then(Commands.argument("entity_type", ResourceLocationArgument.id())
                                .suggests(SuggestionProviders.SUMMONABLE_ENTITIES)
                                .then(Commands.argument("quest_id", ResourceLocationArgument.id())
                                        .suggests(QUEST_IDS)
                                        .executes(QuestCommands::spawnWithQuest))))
                .then(Commands.literal("place_structure")
                        .then(Commands.argument("structure_id", ResourceLocationArgument.id())
                                .executes(ctx -> placeStructure(ctx, 150, 1))
                                .then(Commands.argument("distance", IntegerArgumentType.integer(48, 10000))
                                        .executes(ctx -> placeStructure(ctx, IntegerArgumentType.getInteger(ctx, "distance"), 1))
                                        .then(Commands.argument("max_pieces", IntegerArgumentType.integer(1, 64))
                                                .executes(ctx -> placeStructure(ctx, IntegerArgumentType.getInteger(ctx, "distance"),
                                                        IntegerArgumentType.getInteger(ctx, "max_pieces")))))))
                .then(Commands.literal("reset")
                        .then(Commands.argument("entity", EntityArgument.entity())
                                .executes(ctx -> resetQuestProgress(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> resetQuestProgress(ctx, EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("track")
                        .then(Commands.argument("entity", EntityArgument.entity())
                                .then(Commands.argument("quest_id", ResourceLocationArgument.id())
                                        .suggests(QUEST_IDS)
                                        .executes(ctx -> trackQuest(ctx, ctx.getSource().getPlayerOrException()))
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .executes(ctx -> trackQuest(ctx, EntityArgument.getPlayer(ctx, "player")))))))
                .then(Commands.literal("untrack")
                        .executes(ctx -> untrackQuest(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> untrackQuest(ctx, EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("reset_all_data")
                        .executes(ctx -> resetAllPlayerData(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> resetAllPlayerData(ctx, EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("force_complete_all")
                        .executes(ctx -> forceCompleteAll(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> forceCompleteAll(ctx, EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("force_complete")
                        .then(Commands.argument("entity", EntityArgument.entity())
                                .then(Commands.argument("quest_id", ResourceLocationArgument.id())
                                        .suggests(QUEST_IDS)
                                        .executes(ctx -> forceCompleteQuest(ctx, ctx.getSource().getPlayerOrException()))
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .executes(ctx -> forceCompleteQuest(ctx, EntityArgument.getPlayer(ctx, "player")))))))
        );
    }

    private static int placeStructure(CommandContext<CommandSourceStack> context, int distance, int maxPieces) {
        CommandSourceStack source = context.getSource();
        ResourceLocation structureId = ResourceLocationArgument.getId(context, "structure_id");
        BlockPos origin = BlockPos.containing(source.getPosition());

        QuestStructurePlacer.request(source.getLevel(), origin, structureId,
                new FindStructureTask.PlaceStructure(true, distance, maxPieces),
                result -> {
                    if (result.isPresent()) {
                        BlockPos center = result.get().center();
                        source.sendSuccess(() -> Component.literal("Placed " + structureId + " at "
                                + center.getX() + " " + center.getY() + " " + center.getZ()), true);
                    } else {
                        source.sendFailure(Component.literal("Could not place " + structureId + ", see the log for the reason"));
                    }
                });
        source.sendSuccess(() -> Component.literal("Looking for a spot for " + structureId + " about " + distance + " blocks away..."), false);
        return 1;
    }

    private static int spawnWithTag(CommandContext<CommandSourceStack> context) {
        ResourceLocation tagId = ResourceLocationArgument.getId(context, "tag");
        if (!QuestManager.hasEntityQuestTag(tagId)) {
            context.getSource().sendFailure(Component.literal("Quest tag not found: " + tagId));
            return 0;
        }
        return spawnGiver(context, tagId, false, "with quest tag '" + tagId + "'");
    }

    private static int spawnWithQuest(CommandContext<CommandSourceStack> context) {
        ResourceLocation questId = ResourceLocationArgument.getId(context, "quest_id");
        Optional<Quest> quest = QuestManager.getQuest(questId);
        if (quest.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Quest not found: " + questId));
            return 0;
        }
        if (!quest.get().isModLoaded()) {
            context.getSource().sendFailure(Component.literal("Quest " + questId + " needs the mod '"
                    + quest.get().requiredMod().orElse("") + "'"));
            return 0;
        }
        if (QuestEntityAccess.isLineRootQuest(quest.get())) {
            context.getSource().sendFailure(Component.literal("Quest " + questId
                    + " starts a quest line and only works with its whole pool, use /quest_api spawn"));
            return 0;
        }
        return spawnGiver(context, QuestManager.singleQuestPoolId(questId), true, "with only quest '" + questId + "'");
    }

    private static int spawnGiver(CommandContext<CommandSourceStack> context, ResourceLocation poolId,
                                  boolean keepAsGiver, String description) {
        try {
            ResourceLocation entityTypeId = ResourceLocationArgument.getId(context, "entity_type");
            Optional<EntityType<?>> entityTypeOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(entityTypeId);
            if (entityTypeOpt.isEmpty()) {
                context.getSource().sendFailure(Component.literal("Unknown entity type: " + entityTypeId));
                return 0;
            }

            ServerLevel level = context.getSource().getLevel();
            BlockPos pos = BlockPos.containing(context.getSource().getPosition());
            Entity entity = entityTypeOpt.get().spawn(level, pos, MobSpawnType.COMMAND);
            if (entity == null) {
                context.getSource().sendFailure(Component.literal("Failed to spawn entity: " + entityTypeId));
                return 0;
            }

            if (keepAsGiver) {
                if (entity instanceof Villager villager) {
                    villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.NITWIT));
                }
                if (entity instanceof Mob mob) mob.setPersistenceRequired();
            }

            setEntityQuestComponent(entity, EntityQuestComponent.create(poolId));
            QuestEntityAccess.forceResyncNearbyPlayers(entity);

            context.getSource().sendSuccess(() ->
                Component.literal("Spawned " + entityTypeId + " (id " + entity.getId() + ") " + description),
                true
            );

            return 1;
        } catch (Exception e) {
            context.getSource().sendFailure(Component.literal("Error: " + e.getMessage()));
            return 0;
        }
    }

    private static int resetQuestProgress(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        try {
            Entity entity = EntityArgument.getEntity(context, "entity");

            EntityQuestComponent component = getEntityQuestComponent(entity);
            if (component == null) {
                context.getSource().sendFailure(Component.literal("Entity has no quest data to reset."));
                return 0;
            }

            EntityQuestComponent updated = component
                    .withoutActiveQuest(player.getUUID())
                    .withoutCompletedQuests(player.getUUID())
                    .withoutChosenQuestGroup(player.getUUID())
                    .withoutCooldown(player.getUUID());
            setEntityQuestComponent(entity, updated);

            PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
            com.qeapi.event.QuestEventHandler.endQuest(player, playerData, entity.getUUID());
            playerData.clearFailedQuests(entity.getUUID());
            QuestEntityAccess.setPlayerData(player, playerData);
            QuestEntityAccess.forceResyncNearbyPlayers(entity);

            context.getSource().sendSuccess(() ->
                Component.literal("Reset quest progress for " + player.getName().getString() + " on entity " + entity.getId()),
                true
            );

            return 1;
        } catch (Exception e) {
            context.getSource().sendFailure(Component.literal("Error: " + e.getMessage()));
            return 0;
        }
    }

    private static int trackQuest(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        try {
            Entity entity = EntityArgument.getEntity(context, "entity");
            ResourceLocation questId = ResourceLocationArgument.getId(context, "quest_id");
            PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
            boolean active = playerData.getProgressForEntity(entity.getUUID())
                    .map(progress -> progress.getQuestId().equals(questId)).orElse(false);
            if (!active) {
                context.getSource().sendFailure(Component.literal(player.getName().getString()
                        + " has no active quest " + questId + " from this entity."));
                return 0;
            }
            playerData.setTrackedQuest(entity.getUUID(), questId);
            QuestEntityAccess.setPlayerData(player, playerData);
            com.qeapi.quest.tracking.QuestTracking.sync(player);
            context.getSource().sendSuccess(() ->
                    Component.literal("Tracking '" + questId + "' for " + player.getName().getString()), true);
            return 1;
        } catch (Exception e) {
            context.getSource().sendFailure(Component.literal("Error: " + e.getMessage()));
            return 0;
        }
    }

    private static int untrackQuest(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        com.qeapi.quest.tracking.QuestTracking.untrack(player);
        context.getSource().sendSuccess(() ->
                Component.literal("Stopped tracking for " + player.getName().getString()), true);
        return 1;
    }

    private static int resetAllPlayerData(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        try {
            PlayerQuestData oldData = QuestEntityAccess.getPlayerData(player);
            for (UUID giverUuid : List.copyOf(oldData.getAllProgress().keySet())) {
                com.qeapi.event.QuestEventHandler.endQuest(player, oldData, giverUuid);
            }
            QuestEntityAccess.setPlayerData(player, new PlayerQuestData());

            for (ServerLevel level : player.server.getAllLevels()) {
                for (Entity entity : level.getAllEntities()) {
                    EntityQuestComponent component = getEntityQuestComponent(entity);
                    if (component != null) setEntityQuestComponent(entity, component.withoutPlayer(player.getUUID()));
                }
            }
            for (QuestBlockEntity block : QuestBlockGiverRegistry.loadedGivers(player.server)) {
                block.forgetPlayer(player.getUUID());
            }
            com.qeapi.event.QuestMenuTracker.close(player);
            com.qeapi.event.QuestServerEvents.forgetSyncedFor(player.getUUID());

            context.getSource().sendSuccess(() ->
                Component.literal("Cleared all quest data for " + player.getName().getString()),
                true
            );

            return 1;
        } catch (Exception e) {
            context.getSource().sendFailure(Component.literal("Error: " + e.getMessage()));
            return 0;
        }
    }

    private static int forceCompleteAll(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        int completed = 0;
        int skipped = 0;
        for (Map.Entry<UUID, QuestProgress> entry : Map.copyOf(QuestEntityAccess.getPlayerData(player).getAllProgress()).entrySet()) {
            UUID giverUuid = entry.getKey();
            try {
                Quest quest = QuestManager.getQuest(entry.getValue().getQuestId()).orElse(null);
                QuestBlockEntity block = QuestBlockGiverRegistry.loadedGivers(player.server).stream()
                        .filter(b -> b.getGiverUuid().equals(giverUuid)).findFirst().orElse(null);
                Entity giver = block != null ? block.createGiverProxy() : findEntity(player, giverUuid);
                EntityQuestComponent component = giver != null ? getEntityQuestComponent(giver) : null;
                if (quest == null || component == null) {
                    skipped++;
                    continue;
                }
                finishQuest(player, giver, component, quest);
                if (block != null) block.flushGiverProxy(giver);
                completed++;
            } catch (Exception e) {
                QuestAPI.LOGGER.error("Error force-completing quest of giver {}", giverUuid, e);
                skipped++;
            }
        }

        if (completed == 0 && skipped == 0) {
            context.getSource().sendFailure(Component.literal(player.getName().getString() + " has no accepted quests."));
            return 0;
        }
        int finalCompleted = completed;
        int finalSkipped = skipped;
        context.getSource().sendSuccess(() ->
            Component.literal("Force-completed " + finalCompleted + " quest(s) for " + player.getName().getString()
                    + " - reward_choice_pools and target-item rewards were skipped"
                    + (finalSkipped > 0 ? ". " + finalSkipped + " left open, their quest givers aren't loaded" : "")),
            true
        );
        return completed;
    }

    private static Entity findEntity(ServerPlayer player, UUID uuid) {
        for (ServerLevel level : player.server.getAllLevels()) {
            Entity entity = level.getEntity(uuid);
            if (entity != null) return entity;
        }
        return null;
    }

    private static void finishQuest(ServerPlayer player, Entity entity, EntityQuestComponent component, Quest quest) {
        List<List<Integer>> emptyPoolChoices = quest.rewardChoicePools().stream()
                .map(pool -> List.<Integer>of())
                .toList();
        quest.grantRewards(player, entity, emptyPoolChoices);
        com.qeapi.event.QuestEventHandler.grantVillagerTradeXp(entity, quest.tier());

        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        com.qeapi.event.QuestEventHandler.endQuest(player, playerData, entity.getUUID());
        QuestEntityAccess.setPlayerData(player, playerData);

        // Re-fetch, an EntityAwareReward may have written its own update during grantRewards.
        EntityQuestComponent postGrantComponent = getEntityQuestComponent(entity);
        if (postGrantComponent == null) {
            postGrantComponent = component;
        }
        EntityQuestComponent updated = postGrantComponent.withCompletedQuest(player.getUUID(), quest.id(),
                player.serverLevel().getDayTime());
        setEntityQuestComponent(entity, updated);
        QuestEntityAccess.recordQuestCompletionHistory(player, entity, quest);
        QuestEntityAccess.resolveQuestLineIfNeeded(player, entity, updated, quest);
        QuestEntityAccess.forceResyncNearbyPlayers(entity);
    }

    private static int forceCompleteQuest(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        try {
            Entity entity = EntityArgument.getEntity(context, "entity");
            ResourceLocation questId = ResourceLocationArgument.getId(context, "quest_id");

            EntityQuestComponent component = getEntityQuestComponent(entity);
            if (component == null) {
                context.getSource().sendFailure(Component.literal("Entity has no quests."));
                return 0;
            }

            Quest quest = null;
            for (QuestPool pool : component.getAllQuestPools()) {
                quest = QuestEntityAccess.findQuestById(pool, questId);
                if (quest != null) break;
            }
            if (quest == null) {
                context.getSource().sendFailure(Component.literal("Quest not found on this entity: " + questId));
                return 0;
            }

            finishQuest(player, entity, component, quest);

            Quest finalQuest = quest;
            context.getSource().sendSuccess(() ->
                Component.literal("Force-completed '" + finalQuest.id() + "' for " + player.getName().getString()
                        + " - reward_choice_pools and target-item rewards were skipped, see other rewards granted above"),
                true
            );

            return 1;
        } catch (Exception e) {
            context.getSource().sendFailure(Component.literal("Error: " + e.getMessage()));
            QuestAPI.LOGGER.error("Error force-completing quest", e);
            return 0;
        }
    }

    private static int giveQuestTag(CommandContext<CommandSourceStack> context) {
        try {
            Entity entity = EntityArgument.getEntity(context, "entity");
            ResourceLocation tagId = ResourceLocationArgument.getId(context, "tag");

            if (!QuestManager.hasEntityQuestTag(tagId)) {
                context.getSource().sendFailure(Component.literal("Quest tag not found: " + tagId));
                var availableTags = QuestManager.getAllEntityQuestTags();
                if (availableTags.isEmpty()) {
                    context.getSource().sendFailure(Component.literal("No tags loaded! Check data/[namespace]/tags/quests/ files."));
                } else {
                    context.getSource().sendFailure(Component.literal("Available tags: " +
                            availableTags.stream().map(t -> t.getId().toString()).reduce((a, b) -> a + ", " + b).orElse("none")));
                }
                return 0;
            }

            EntityQuestComponent component = EntityQuestComponent.create(tagId);
            setEntityQuestComponent(entity, component);
            QuestEntityAccess.forceResyncNearbyPlayers(entity);

            context.getSource().sendSuccess(() ->
                Component.literal("Gave quest tag '" + tagId + "' to entity " + entity.getName().getString()),
                true
            );

            return 1;
        } catch (Exception e) {
            context.getSource().sendFailure(Component.literal("Error: " + e.getMessage()));
            return 0;
        }
    }

    public static void openQuestGui(ServerPlayer player, int entityId,
                                     EntityQuestComponent component, List<Quest> quests) {
        QuestGuiOpener.open(player, entityId, component, quests);
    }

    public interface QuestGuiOpenerImpl {
        void open(ServerPlayer player, int entityId, EntityQuestComponent component, List<Quest> quests);
    }

    public static class QuestGuiOpener {
        private static QuestGuiOpenerImpl impl = (player, entityId, component, quests) -> {
            QuestAPI.LOGGER.warn("Quest GUI opener not initialized!");
        };

        public static void setImpl(QuestGuiOpenerImpl implementation) {
            impl = implementation;
        }

        public static void open(ServerPlayer player, int entityId,
                                EntityQuestComponent component, List<Quest> quests) {
            impl.open(player, entityId, component, quests);
        }
    }

    public static void setEntityQuestComponent(Entity entity, EntityQuestComponent component) {
        QuestEntityAccess.setEntityQuestComponent(entity, component);
    }

    public static EntityQuestComponent getEntityQuestComponent(Entity entity) {
        return QuestEntityAccess.getEntityQuestComponent(entity);
    }
}
