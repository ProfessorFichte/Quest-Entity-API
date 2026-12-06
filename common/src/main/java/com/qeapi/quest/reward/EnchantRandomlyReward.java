package com.qeapi.quest.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.compat.SpellPowerCompat;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

public record EnchantRandomlyReward(int levelCap, Optional<ResourceLocation> textureOverrideId) implements QuestReward, TargetItemReward, EnhanceOperation {

    public EnchantRandomlyReward(int levelCap) {
        this(levelCap, Optional.empty());
    }

    public static final MapCodec<EnchantRandomlyReward> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.intRange(1, 255).optionalFieldOf("level_cap", 1).forGetter(EnchantRandomlyReward::levelCap),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(EnchantRandomlyReward::textureOverrideId)
            ).apply(instance, EnchantRandomlyReward::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return QuestAPI.id("enchant_randomly");
    }

    @Override
    public boolean isValidTarget(Level level, ItemStack stack) {
        return !stack.isEmpty() && !candidates(level, stack).isEmpty();
    }

    // what an enchanting table could offer for this item (no curses or treasure like Mending, primary items only,
    // Spell Power's school rule), minus what it has and what clashes with it (Sharpness vs Smite)
    private static List<Holder.Reference<Enchantment>> candidates(Level level, ItemStack stack) {
        Registry<Enchantment> registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        ItemEnchantments existing = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        boolean spellPower = SpellPowerCompat.isLoaded();
        return registry.holders()
                .filter(holder -> holder.is(EnchantmentTags.IN_ENCHANTING_TABLE))
                .filter(holder -> holder.value().isPrimaryItem(stack))
                .filter(holder -> !spellPower || SpellPowerCompat.isEnchantmentAllowed(holder, stack))
                .filter(holder -> existing.getLevel(holder) == 0)
                .filter(holder -> EnchantmentHelper.isEnchantmentCompatible(existing.keySet(), holder))
                .toList();
    }

    @Override
    public void applyToTarget(ServerPlayer player, ItemStack stack) {
        ItemEnchantments existing = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        List<Holder.Reference<Enchantment>> candidates = candidates(player.level(), stack);

        if (candidates.isEmpty()) {
            QuestAPI.LOGGER.debug("[EnchantRandomlyReward] No valid enchantment left to roll for {}",
                    stack.getItem());
            return;
        }

        Holder.Reference<Enchantment> chosen = candidates.get(player.getRandom().nextInt(candidates.size()));
        int maxLevel = Math.min(levelCap, chosen.value().definition().maxLevel());
        int level = 1 + player.getRandom().nextInt(Math.max(1, maxLevel));

        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(existing);
        mutable.set(chosen, level);
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
    }

    @Override
    public void grant(ServerPlayer player) {
        QuestAPI.LOGGER.warn("[EnchantRandomlyReward] grant(player) called without a target item - ignoring");
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("reward.quest_api.enchant_randomly", levelCap);
    }

    @Override
    public Optional<ItemStack> getDisplayItem() {
        return Optional.empty();
    }
}
