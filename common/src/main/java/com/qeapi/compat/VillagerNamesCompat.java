package com.qeapi.compat;

import net.minecraft.world.entity.Entity;

// Villager Names sets the vanilla custom name directly, so this only gates on isLoaded().
public final class VillagerNamesCompat {

    private static final String MOD_ID = "villagernames";

    private VillagerNamesCompat() {}

    public static boolean isLoaded() {
        return ModCompatUtil.isModLoaded(MOD_ID);
    }

    public static String resolveName(Entity entity) {
        return entity.hasCustomName() ? entity.getCustomName().getString() : entity.getName().getString();
    }
}
