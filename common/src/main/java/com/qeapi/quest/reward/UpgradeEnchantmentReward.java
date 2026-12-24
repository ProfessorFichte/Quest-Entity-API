package com.qeapi.quest.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

import java.util.Optional;

public record UpgradeEnchantmentReward(ResourceLocation enchantmentId, int amount, Optional<Integer> cap,
                                       Optional<ResourceLocation> textureOverrideId) implements QuestReward, TargetItemReward, EnhanceOperation {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("upgrade_enchantment");

    public static final MapCodec<UpgradeEnchantmentReward> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.fieldOf("enchantment_id").forGetter(UpgradeEnchantmentReward::enchantmentId),
                    Codec.intRange(1, 255).optionalFieldOf("amount", 1).forGetter(UpgradeEnchantmentReward::amount),
                    Codec.intRange(1, 255).optionalFieldOf("cap").forGetter(UpgradeEnchantmentReward::cap),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(UpgradeEnchantmentReward::textureOverrideId)
            ).apply(instance, UpgradeEnchantmentReward::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    private Optional<Holder.Reference<Enchantment>> resolve(Level level) {
        return level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolder(ResourceKey.create(Registries.ENCHANTMENT, enchantmentId));
    }

    private int maxLevel(Holder<Enchantment> enchantment) {
        return cap.orElseGet(() -> enchantment.value().getMaxLevel());
    }

    @Override
    public boolean isValidTarget(Level level, ItemStack stack) {
        ItemEnchantments existing = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        return resolve(level)
                .map(holder -> existing.getLevel(holder) > 0 && existing.getLevel(holder) < maxLevel(holder))
                .orElse(false);
    }

    @Override
    public void applyToTarget(ServerPlayer player, ItemStack stack) {
        if (!isValidTarget(player.level(), stack)) {
            QuestAPI.LOGGER.warn("[UpgradeEnchantmentReward] {} can't be upgraded on {}", enchantmentId, stack.getItem());
            return;
        }
        Holder<Enchantment> holder = resolve(player.level()).orElseThrow();
        ItemEnchantments existing = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        ItemEnchantments.Mutable upgraded = new ItemEnchantments.Mutable(existing);
        upgraded.set(holder, Math.min(existing.getLevel(holder) + amount, maxLevel(holder)));
        stack.set(DataComponents.ENCHANTMENTS, upgraded.toImmutable());
    }

    @Override
    public void grant(ServerPlayer player) {
        QuestAPI.LOGGER.warn("[UpgradeEnchantmentReward] grant(player) called without a target item - ignoring");
    }

    @Override
    public Component getDisplayText() {
        Component enchantment = Component.translatable(enchantmentId.toLanguageKey("enchantment"));
        return cap.map(max -> Component.translatable("reward.quest_api.upgrade_enchantment.cap", enchantment, amount, max))
                .orElseGet(() -> Component.translatable("reward.quest_api.upgrade_enchantment", enchantment, amount));
    }

    @Override
    public Optional<ItemStack> getDisplayItem() {
        return Optional.empty();
    }
}
