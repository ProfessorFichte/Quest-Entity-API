package com.qeapi.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Optional;

// picks a surface-level, non-suffocating, non-lava spot in a ring around a center point,
// used when a deliver_item quest has to conjure its own delivery target
public final class SafeSpawnUtil {

    private SafeSpawnUtil() {}

    private static final int MAX_ATTEMPTS = 24;
    private static final int Y_SEARCH = 8;

    public static Optional<BlockPos> findSafeSpawn(ServerLevel level, BlockPos center, int radius,
                                                   Optional<Integer> yLevel, RandomSource random) {
        int clampedRadius = Math.max(4, radius);
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = clampedRadius * (0.35 + 0.65 * random.nextDouble());
            int x = center.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = center.getZ() + (int) Math.round(Math.sin(angle) * distance);

            if (!level.isLoaded(new BlockPos(x, level.getMinBuildHeight() + 1, z))) {
                continue;
            }

            BlockPos spot = yLevel.map(y -> nearestSafeAtColumn(level, x, y, z))
                    .orElseGet(() -> surfaceSpot(level, x, z));
            if (spot != null) {
                return Optional.of(spot);
            }
        }
        return Optional.empty();
    }

    private static BlockPos surfaceSpot(ServerLevel level, int x, int z) {
        BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        return isSpawnable(level, surface) ? surface : null;
    }

    private static BlockPos nearestSafeAtColumn(ServerLevel level, int x, int startY, int z) {
        for (int offset = 0; offset <= Y_SEARCH; offset++) {
            BlockPos up = new BlockPos(x, startY + offset, z);
            if (isSpawnable(level, up)) return up;
            if (offset > 0) {
                BlockPos down = new BlockPos(x, startY - offset, z);
                if (isSpawnable(level, down)) return down;
            }
        }
        return null;
    }

    public static boolean isSpawnable(ServerLevel level, BlockPos feet) {
        BlockPos head = feet.above();
        BlockPos floor = feet.below();

        if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) return false;
        if (!level.getBlockState(head).getCollisionShape(level, head).isEmpty()) return false;
        if (level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) return false;

        if (level.getFluidState(feet).is(FluidTags.LAVA)) return false;
        return !level.getFluidState(floor).is(FluidTags.LAVA);
    }
}
