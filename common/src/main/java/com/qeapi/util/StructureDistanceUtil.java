package com.qeapi.util;

import com.mojang.datafixers.util.Pair;
import com.qeapi.QuestAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// Structures never move once world-gen places them, so the nearest one is cached per 128-block region.
// The distance limit is still checked against the real origin, so walking villagers mostly hit the cache.
public final class StructureDistanceUtil {

    public static final int DEFAULT_MAX_DISTANCE = 10000;

    private static final int MAX_CACHE_ENTRIES = 4096;
    private static final int REGION_SHIFT = 7;

    private static final Map<String, Optional<BlockPos>> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Optional<BlockPos>> eldest) {
                    return size() > MAX_CACHE_ENTRIES;
                }
            });

    private StructureDistanceUtil() {}

    @SuppressWarnings("unchecked")
    public static Optional<BlockPos> findNearestStructure(ServerLevel level, BlockPos origin,
                                                            ResourceLocation structureId, int maxDistanceBlocks) {
        int radiusChunks = Math.max(1, maxDistanceBlocks / 16 + 1);
        String cacheKey = level.dimension().location() + "|" + structureId + "|"
                + (origin.getX() >> REGION_SHIFT) + "," + (origin.getZ() >> REGION_SHIFT) + "|" + radiusChunks;

        Optional<BlockPos> cached = CACHE.get(cacheKey);
        if (cached != null) {
            return withinReach(origin, cached, maxDistanceBlocks);
        }

        Holder<Structure> structureHolder = level.registryAccess()
                .registryOrThrow(Registries.STRUCTURE)
                .getHolder(structureId)
                .map(h -> (Holder<Structure>) h)
                .orElse(null);

        if (structureHolder == null) {
            QuestAPI.LOGGER.warn("[StructureDistance] Structure {} not found in registry", structureId);
            CACHE.put(cacheKey, Optional.empty());
            return Optional.empty();
        }

        Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(structureHolder), origin, radiusChunks, false);

        Optional<BlockPos> nearest = found == null ? Optional.empty() : Optional.of(found.getFirst());
        CACHE.put(cacheKey, nearest);
        return withinReach(origin, nearest, maxDistanceBlocks);
    }

    // biome overlap only, no world search
    public static boolean canGenerateIn(ServerLevel level, ResourceLocation structureId) {
        Optional<Holder.Reference<Structure>> structure = level.registryAccess()
                .registryOrThrow(Registries.STRUCTURE)
                .getHolder(structureId);
        if (structure.isEmpty()) return false;
        Set<Holder<Biome>> possible = level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
        return structure.get().value().biomes().stream().anyMatch(possible::contains);
    }

    public static boolean canGenerateInOtherDimension(ServerLevel level, ResourceLocation structureId) {
        for (ServerLevel other : level.getServer().getAllLevels()) {
            if (other != level && canGenerateIn(other, structureId)) return true;
        }
        return false;
    }

    private static Optional<BlockPos> withinReach(BlockPos origin, Optional<BlockPos> pos, int maxDistanceBlocks) {
        return pos.filter(p -> Math.sqrt(origin.distSqr(p)) <= maxDistanceBlocks);
    }

    // clear on server stop / world change - the cache isn't keyed by world seed, so it would otherwise leak stale results into a newly loaded world
    public static void clearCache() {
        CACHE.clear();
    }
}
