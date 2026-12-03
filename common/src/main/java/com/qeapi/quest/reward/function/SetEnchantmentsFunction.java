package com.qeapi.quest.reward.function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.List;

public record SetEnchantmentsFunction(List<EnchantmentEntry> enchantments, boolean add) implements ItemFunction {

    public record EnchantmentEntry(ResourceLocation id, int level) {
        public static final Codec<EnchantmentEntry> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        ResourceLocation.CODEC.fieldOf("id").forGetter(EnchantmentEntry::id),
                        Codec.INT.optionalFieldOf("level", 1).forGetter(EnchantmentEntry::level)
                ).apply(instance, EnchantmentEntry::new)
        );
    }

    public static final MapCodec<SetEnchantmentsFunction> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    EnchantmentEntry.CODEC.listOf().fieldOf("enchantments").forGetter(SetEnchantmentsFunction::enchantments),
                    Codec.BOOL.optionalFieldOf("add", true).forGetter(SetEnchantmentsFunction::add)
            ).apply(instance, SetEnchantmentsFunction::new)
    );

    @Override
    public ItemStack apply(ItemStack stack, ServerPlayer player, HolderLookup.Provider registries) {
        ItemEnchantments.Mutable mutable;
        if (add) {
            ItemEnchantments existing = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            mutable = new ItemEnchantments.Mutable(existing);
        } else {
            mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        }

        if (registries == null && player != null) {
            registries = player.level().registryAccess();
        }

        if (registries != null) {
            HolderLookup.RegistryLookup<Enchantment> registry = registries.lookupOrThrow(Registries.ENCHANTMENT);
            for (EnchantmentEntry entry : enchantments) {
                registry.get(ResourceKey.create(Registries.ENCHANTMENT, entry.id()))
                        .ifPresent(holder -> mutable.set(holder, entry.level()));
            }
        }

        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
        return stack;
    }

    @Override
    public ResourceLocation getTypeId() {
        return QuestAPI.id("set_enchantments");
    }

    @Override
    public MapCodec<? extends ItemFunction> getCodec() {
        return CODEC;
    }
}
