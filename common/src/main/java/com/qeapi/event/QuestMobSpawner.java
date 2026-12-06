package com.qeapi.event;

import com.qeapi.api.QuestEntityAccess;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.QuestManager;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.task.EntityKillTask;
import com.qeapi.quest.task.QuestTask;
import com.qeapi.util.LocationMatchUtil;
import com.qeapi.util.SafeSpawnUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// entity_kill's spawn_while_active: keeps a few matching mobs around while a player with the quest is at the task's structure or biome
public final class QuestMobSpawner {

    private QuestMobSpawner() {}

    public static final String SPAWNED_TAG = "quest_api_spawned";

    private static final int SPOT_ATTEMPTS = 12;
    private static final int FIT_ATTEMPTS = 6;
    private static final int BIOME_SPAWN_RADIUS = 32;
    private static final double MIN_PLAYER_DISTANCE_SQ = 6.0 * 6.0;
    private static final double MAX_PLAYER_DISTANCE_SQ = 64.0 * 64.0;
    private static final int UNCATEGORIZED_CAP = 70;

    private record SpawnerKey(UUID playerId, UUID giverUuid, int taskIndex) {}

    private record Tracked(UUID entityUuid, ResourceKey<Level> dimension, MobCategory category) {}

    // a failed spawn attempt (no spot, no structure nearby) waits at least this long before the next search
    private static final int FAILED_ATTEMPT_BACKOFF_TICKS = 100;

    private static final Map<SpawnerKey, List<Tracked>> SPAWNED = new HashMap<>();
    private static final Map<SpawnerKey, Integer> NEXT_SPAWN_TICK = new HashMap<>();
    private static final Set<UUID> TRACKED_UUIDS = new HashSet<>();

    public static void reset() {
        SPAWNED.clear();
        NEXT_SPAWN_TICK.clear();
        TRACKED_UUIDS.clear();
    }

    public static void tick(MinecraftServer server) {
        Set<SpawnerKey> active = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(server, player, active);
        }
        removeLeftovers(server, active);
    }

    private static void tickPlayer(MinecraftServer server, ServerPlayer player, Set<SpawnerKey> active) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData.isEmpty()) return;

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            QuestProgress progress = entry.getValue();
            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;
            Quest quest = questOpt.get();

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (!(task instanceof EntityKillTask killTask) || killTask.spawnWhileActive().isEmpty()) continue;
                if (progress.getTaskProgress(i) >= killTask.amount() || !quest.isTaskUnlocked(progress, i)) continue;

                SpawnerKey key = new SpawnerKey(player.getUUID(), entry.getKey(), i);
                active.add(key);
                trySpawn(server, player, key, killTask);
            }
        }
    }

    private static void trySpawn(MinecraftServer server, ServerPlayer player, SpawnerKey key, EntityKillTask killTask) {
        if (player.isSpectator() || !player.isAlive()) return;
        if (server.getTickCount() < NEXT_SPAWN_TICK.getOrDefault(key, 0)) return;

        EntityKillTask.SpawnWhileActive config = killTask.spawnWhileActive().orElseThrow();
        List<Tracked> tracked = SPAWNED.computeIfAbsent(key, k -> new ArrayList<>());
        tracked.removeIf(t -> {
            if (isAlive(server, t)) return false;
            TRACKED_UUIDS.remove(t.entityUuid());
            return true;
        });
        if (tracked.size() >= config.cappedAmount()) return;

        ServerLevel level = player.serverLevel();
        Optional<ResourceLocation> dimension = killTask.filters().inDimension();
        if (dimension.isPresent() && !level.dimension().location().equals(dimension.get())) return;

        EntityType<?> type = pickType(killTask, level.random);
        if (type == null) return;
        if (!type.getCategory().isFriendly() && level.getDifficulty() == Difficulty.PEACEFUL) return;
        if (aliveFor(key.playerId(), type.getCategory()) >= playerCap(type.getCategory())) return;

        Entity entity = createAtFreeSpot(level, player, killTask, config, type);
        if (entity == null) {
            NEXT_SPAWN_TICK.put(key, server.getTickCount() + Math.max(config.frequencyTicks(), FAILED_ATTEMPT_BACKOFF_TICKS));
            return;
        }

        config.entityTemplate().apply(entity);
        entity.addTag(SPAWNED_TAG);
        // tracked before it joins the level, or the orphan check in onEntityLoad would remove it right away
        tracked.add(new Tracked(entity.getUUID(), level.dimension(), type.getCategory()));
        TRACKED_UUIDS.add(entity.getUUID());
        level.addFreshEntityWithPassengers(entity);

        NEXT_SPAWN_TICK.put(key, server.getTickCount() + config.frequencyTicks());
    }

    // A free 1x2 column is not enough for wide mobs like spiders, so the mob itself is test-fitted.
    // Quest mobs ignore light and spawn rules on purpose, only blocks in the way stop them.
    private static Entity createAtFreeSpot(ServerLevel level, ServerPlayer player, EntityKillTask killTask,
                                           EntityKillTask.SpawnWhileActive config, EntityType<?> type) {
        for (int attempt = 0; attempt < FIT_ATTEMPTS; attempt++) {
            BlockPos spot = findSpot(level, player, killTask, config);
            if (spot == null) return null;
            Entity entity = type.create(level, null, spot, MobSpawnType.EVENT, false, false);
            if (entity == null) return null;
            if (level.noCollision(entity)) return entity;
            entity.discard();
        }
        return null;
    }

    // Quest mobs only live as long as the server remembers them.
    // One loaded back from disk after a restart belongs to no quest anymore and is removed.
    // true if the entity should not be added to the level
    public static boolean isOrphan(Entity entity) {
        return entity.getTags().contains(SPAWNED_TAG) && !TRACKED_UUIDS.contains(entity.getUUID());
    }

    // one player's quest mobs never exceed what vanilla allows for that mob category around a single player
    private static int playerCap(MobCategory category) {
        int cap = category.getMaxInstancesPerChunk();
        return cap > 0 ? cap : UNCATEGORIZED_CAP;
    }

    private static int aliveFor(UUID playerId, MobCategory category) {
        int count = 0;
        for (Map.Entry<SpawnerKey, List<Tracked>> entry : SPAWNED.entrySet()) {
            if (!entry.getKey().playerId().equals(playerId)) continue;
            for (Tracked tracked : entry.getValue()) {
                if (tracked.category() == category) count++;
            }
        }
        return count;
    }

    private static boolean isAlive(MinecraftServer server, Tracked tracked) {
        ServerLevel level = server.getLevel(tracked.dimension());
        Entity entity = level == null ? null : level.getEntity(tracked.entityUuid());
        return entity != null && entity.isAlive();
    }

    private static void removeLeftovers(MinecraftServer server, Set<SpawnerKey> active) {
        SPAWNED.entrySet().removeIf(entry -> {
            if (active.contains(entry.getKey())) return false;
            for (Tracked tracked : entry.getValue()) {
                TRACKED_UUIDS.remove(tracked.entityUuid());
                ServerLevel level = server.getLevel(tracked.dimension());
                Entity entity = level == null ? null : level.getEntity(tracked.entityUuid());
                if (entity != null && entity.isAlive()) entity.discard();
            }
            return true;
        });
        NEXT_SPAWN_TICK.keySet().retainAll(active);
    }

    private static EntityType<?> pickType(EntityKillTask killTask, RandomSource random) {
        if (!killTask.entityIds().isEmpty()) {
            ResourceLocation id = killTask.entityIds().get(random.nextInt(killTask.entityIds().size()));
            return BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        }
        for (var tag : killTask.entityTags()) {
            var entries = BuiltInRegistries.ENTITY_TYPE.getTag(tag).orElse(null);
            if (entries != null && entries.size() > 0) {
                return entries.get(random.nextInt(entries.size())).value();
            }
        }
        return null;
    }

    private static BlockPos findSpot(ServerLevel level, ServerPlayer player, EntityKillTask killTask,
                                     EntityKillTask.SpawnWhileActive config) {
        EntityKillTask.Filters filters = killTask.filters();
        BlockPos playerPos = player.blockPosition();

        if (filters.inStructure().isPresent()) {
            Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(filters.inStructure().get());
            if (structure == null) return null;
            StructureStart start = findStartNear(level, playerPos, structure, config.nearDistance());
            if (start == null) return null;

            for (int attempt = 0; attempt < SPOT_ATTEMPTS; attempt++) {
                BlockPos spot = randomSpotInside(level, start, level.random);
                if (spot != null && isUsable(level, spot, playerPos) && matchesBiome(level, spot, filters)) return spot;
            }
            return null;
        }

        if (!matchesBiome(level, playerPos, filters)) return null;
        for (int attempt = 0; attempt < SPOT_ATTEMPTS; attempt++) {
            BlockPos spot = SafeSpawnUtil.findSafeSpawn(level, playerPos, BIOME_SPAWN_RADIUS, Optional.empty(), level.random).orElse(null);
            if (spot != null && isUsable(level, spot, playerPos) && matchesBiome(level, spot, filters)) return spot;
        }
        return null;
    }

    private static boolean matchesBiome(ServerLevel level, BlockPos pos, EntityKillTask.Filters filters) {
        if (filters.inBiome().isPresent() && !LocationMatchUtil.isInBiome(level, pos, filters.inBiome().get())) return false;
        return filters.inBiomeTag().isEmpty() || LocationMatchUtil.isInBiomeTag(level, pos, filters.inBiomeTag().get());
    }

    private static boolean isUsable(ServerLevel level, BlockPos spot, BlockPos playerPos) {
        double distSq = spot.distSqr(playerPos);
        return distSq >= MIN_PLAYER_DISTANCE_SQ && distSq <= MAX_PLAYER_DISTANCE_SQ
                && level.isLoaded(spot) && level.getWorldBorder().isWithinBounds(spot);
    }

    private static StructureStart findStartNear(ServerLevel level, BlockPos pos, Structure structure, int range) {
        int minChunkX = (pos.getX() - range) >> 4;
        int maxChunkX = (pos.getX() + range) >> 4;
        int minChunkZ = (pos.getZ() - range) >> 4;
        int maxChunkZ = (pos.getZ() + range) >> 4;

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!level.hasChunk(chunkX, chunkZ)) continue;
                for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(chunkX, chunkZ), s -> s == structure)) {
                    if (start.getBoundingBox().inflatedBy(range).isInside(pos)) return start;
                }
            }
        }
        return null;
    }

    private static BlockPos randomSpotInside(ServerLevel level, StructureStart start, RandomSource random) {
        List<StructurePiece> pieces = start.getPieces();
        if (pieces.isEmpty()) return null;
        BoundingBox box = pieces.get(random.nextInt(pieces.size())).getBoundingBox();

        int x = box.minX() + random.nextInt(box.getXSpan());
        int z = box.minZ() + random.nextInt(box.getZSpan());
        int startY = box.minY() + random.nextInt(box.getYSpan());
        if (!level.isLoaded(new BlockPos(x, startY, z))) return null;

        for (int y = startY; y >= box.minY(); y--) {
            BlockPos feet = new BlockPos(x, y, z);
            if (SafeSpawnUtil.isSpawnable(level, feet)) return feet;
        }
        for (int y = startY + 1; y <= box.maxY(); y++) {
            BlockPos feet = new BlockPos(x, y, z);
            if (SafeSpawnUtil.isSpawnable(level, feet)) return feet;
        }
        return null;
    }
}
