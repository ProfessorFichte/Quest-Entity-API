package com.qeapi.compat;

import net.dungeon_difficulty.logic.Difficulty;
import net.dungeon_difficulty.logic.EntityDifficultyScalable;
import net.dungeon_difficulty.logic.ItemScaling;
import net.dungeon_difficulty.logic.PatternMatching;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

// Only reference these classes after isLoaded(), so the JVM never resolves them without the mod.
public final class DungeonDifficultyCompat {

    private static final String MOD_ID = "dungeon_difficulty";

    private DungeonDifficultyCompat() {}

    public static boolean isLoaded() {
        return ModCompatUtil.isModLoaded(MOD_ID);
    }

    // rescale, not scale: idempotent, clears existing scaling first.
    public static void applyPowerLevel(ItemStack stack, int level) {
        ItemScaling.rescale(stack, level);
    }

    public static int getPowerLevel(ItemStack stack) {
        return ItemScaling.isScaled(stack) ? ItemScaling.getScaleFactor(stack) : 0;
    }

    public static void increasePowerLevel(ItemStack stack, int amount, int cap) {
        int current = getPowerLevel(stack);
        int newLevel = Math.min(cap, current + amount);
        if (newLevel <= current) return;
        ItemScaling.rescale(stack, newLevel);
    }

    public static int getPowerLevel(LivingEntity entity) {
        EntityDifficultyScalable scalable = (EntityDifficultyScalable) entity;
        return scalable.isAlreadyScaled() ? scalable.getScalingLevel() : 0;
    }

    public static int getLocationPowerLevel(ServerLevel level, BlockPos pos) {
        PatternMatching.LocationData locationData = PatternMatching.LocationData.create(level, pos);
        Difficulty difficulty = PatternMatching.getDifficulty(locationData, level);
        return difficulty != null ? difficulty.level() : 0;
    }
}
