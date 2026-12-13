package com.qeapi.quest.reward.function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

// Modifies an ItemStack reward. player can be null for display purposes.
public interface ItemFunction {

    ItemStack apply(ItemStack stack, ServerPlayer player, HolderLookup.Provider registries);

    ResourceLocation getTypeId();

    MapCodec<? extends ItemFunction> getCodec();

    Codec<ItemFunction> CODEC = ItemFunctionTypes.CODEC;
}
