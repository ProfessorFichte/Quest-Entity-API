package com.qeapi.quest.reward.function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.compat.SpellPowerCompat;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.List;

// Adds one random enchantment, picked like an enchanting table would (no curses; treasure such as
// Mending only with treasure: true). On a book the result is an enchanted book with stored enchantments.
// Without a player (reward preview) nothing is rolled, a book just shows as an enchanted book.
public record RandomEnchantmentFunction(int levelCap, boolean treasure) implements ItemFunction {

    public static final MapCodec<RandomEnchantmentFunction> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.intRange(1, 255).optionalFieldOf("level_cap", 1).forGetter(RandomEnchantmentFunction::levelCap),
                    Codec.BOOL.optionalFieldOf("treasure", false).forGetter(RandomEnchantmentFunction::treasure)
            ).apply(instance, RandomEnchantmentFunction::new)
    );

    @Override
    public ItemStack apply(ItemStack stack, ServerPlayer player, HolderLookup.Provider registries) {
        boolean book = stack.is(Items.BOOK) || stack.is(Items.ENCHANTED_BOOK);
        if (stack.is(Items.BOOK)) {
            stack = stack.transmuteCopy(Items.ENCHANTED_BOOK, stack.getCount());
        }
        if (player == null) return stack;

        var componentType = stack.is(Items.ENCHANTED_BOOK) ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS;
        ItemEnchantments existing = stack.getOrDefault(componentType, ItemEnchantments.EMPTY);
        ItemStack target = stack;
        boolean spellPower = SpellPowerCompat.isLoaded();
        List<Holder.Reference<Enchantment>> candidates = player.level().registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT).holders()
                .filter(h -> !h.is(EnchantmentTags.CURSE))
                .filter(h -> h.is(EnchantmentTags.IN_ENCHANTING_TABLE) || (treasure && h.is(EnchantmentTags.TREASURE)))
                .filter(h -> book || h.value().isPrimaryItem(target))
                .filter(h -> book || !spellPower || SpellPowerCompat.isEnchantmentAllowed(h, target))
                .filter(h -> existing.getLevel(h) == 0)
                .filter(h -> EnchantmentHelper.isEnchantmentCompatible(existing.keySet(), h))
                .toList();
        if (candidates.isEmpty()) {
            QuestAPI.LOGGER.debug("[RandomEnchantmentFunction] nothing left to roll for {}", stack.getItem());
            return stack;
        }

        Holder.Reference<Enchantment> chosen = candidates.get(player.getRandom().nextInt(candidates.size()));
        int maxLevel = Math.min(levelCap, chosen.value().getMaxLevel());
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(existing);
        mutable.set(chosen, 1 + player.getRandom().nextInt(Math.max(1, maxLevel)));
        stack.set(componentType, mutable.toImmutable());
        return stack;
    }

    @Override
    public ResourceLocation getTypeId() {
        return QuestAPI.id("random_enchantment");
    }

    @Override
    public MapCodec<? extends ItemFunction> getCodec() {
        return CODEC;
    }
}
