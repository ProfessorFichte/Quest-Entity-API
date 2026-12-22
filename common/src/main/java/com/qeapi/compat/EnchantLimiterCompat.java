package com.qeapi.compat;

import net.enchant_limiter.api.ItemComponentTypes;
import net.enchant_limiter.api.LimitComponent;
import net.minecraft.world.item.ItemStack;

// Only reference these classes after isLoaded(), so the JVM never resolves them without the mod.
public final class EnchantLimiterCompat {

    private static final String MOD_ID = "enchant_limiter";

    private EnchantLimiterCompat() {}

    public static boolean isLoaded() {
        return ModCompatUtil.isModLoaded(MOD_ID);
    }

    public static int getEnchantLimit(ItemStack stack) {
        LimitComponent component = stack.get(ItemComponentTypes.ENCHANT_LIMITER);
        return component != null ? component.count() : LimitComponent.DEFAULT_COUNT;
    }

    public static void increaseEnchantLimit(ItemStack stack, int amount, int cap) {
        int current = getEnchantLimit(stack);
        int newCount = Math.min(cap, current + amount);
        if (newCount <= current) return;
        stack.set(ItemComponentTypes.ENCHANT_LIMITER, new LimitComponent(newCount));
    }
}
