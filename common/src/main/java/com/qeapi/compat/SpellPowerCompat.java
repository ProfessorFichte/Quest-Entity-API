package com.qeapi.compat;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.spell_power.SpellPowerEnchanting;

// All direct references to Spell Power live in this file - callers must check isLoaded() first.
public final class SpellPowerCompat {

    private static final String MOD_ID = "spell_power";

    private SpellPowerCompat() {}

    public static boolean isLoaded() {
        return ModCompatUtil.isModLoaded(MOD_ID);
    }

    // Spell Power's own enchanting-table rule: school enchantments (Soul Frost, Energize, Sunfire)
    // only go on items that already grant a matching spell school attribute.
    public static boolean isEnchantmentAllowed(Holder<Enchantment> enchantment, ItemStack stack) {
        return SpellPowerEnchanting.isAllowed(enchantment, stack);
    }
}
