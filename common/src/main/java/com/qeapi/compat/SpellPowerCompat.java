package com.qeapi.compat;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.spell_power.SpellPowerEnchanting;

public final class SpellPowerCompat {

    private static final String MOD_ID = "spell_power";

    private SpellPowerCompat() {}

    public static boolean isLoaded() {
        return ModCompatUtil.isModLoaded(MOD_ID);
    }

    public static boolean isEnchantmentAllowed(Holder<Enchantment> enchantment, ItemStack stack) {
        return SpellPowerEnchanting.isAllowed(enchantment, stack);
    }
}
