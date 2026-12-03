package com.qeapi.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FluidState;

import java.util.Optional;

// Finds a spot near an already-resolved entity to land a player on - unlike StructureTeleportUtil
// (which snaps to the world surface heightmap for a possibly-far-away, possibly-unloaded structure),
// this checks actual positions right around the entity's own location, since it's already loaded and
// nearby. Used by the Quest Journal's Teleport button.
public final class EntityTeleportUtil {

    private EntityTeleportUtil() {}

    public record TeleportSpot(BlockPos pos, float yaw) {}

    // 2 blocks in front of the entity's facing first (so the player doesn't land inside it), then
    // behind/either side at the same distance, then the same ring 1 block out, then finally the
    // entity's own square as a last resort - each checked for suffocation/lava before being accepted
    public static Optional<TeleportSpot> findSafeSpotNearEntity(ServerLevel level, Entity entity) {
        float entityYaw = entity.getYRot();
        float facingBack = entityYaw + 180f;

        for (int distance : new int[]{2, 1}) {
            for (float offsetDegrees : new float[]{0f, 180f, 90f, -90f}) {
                double radians = Math.toRadians(entityYaw + offsetDegrees);
                double x = entity.getX() - Math.sin(radians) * distance;
                double z = entity.getZ() + Math.cos(radians) * distance;
                BlockPos candidate = BlockPos.containing(x, entity.getY(), z);
                if (isSafe(level, candidate)) {
                    return Optional.of(new TeleportSpot(candidate, facingBack));
                }
            }
        }

        BlockPos entityPos = entity.blockPosition();
        if (isSafe(level, entityPos)) {
            return Optional.of(new TeleportSpot(entityPos, facingBack));
        }

        return Optional.empty();
    }

    private static boolean isSafe(ServerLevel level, BlockPos feet) {
        BlockPos head = feet.above();
        if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) return false;
        if (!level.getBlockState(head).getCollisionShape(level, head).isEmpty()) return false;

        FluidState feetFluid = level.getFluidState(feet);
        if (feetFluid.is(FluidTags.LAVA)) return false;
        FluidState belowFluid = level.getFluidState(feet.below());
        if (belowFluid.is(FluidTags.LAVA)) return false;

        return true;
    }
}
