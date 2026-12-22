package com.qeapi.quest.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.compat.DungeonDifficultyCompat;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Optional;

public record IncreasePowerLevelReward(int amount, int cap, Optional<ResourceLocation> textureOverrideId) implements QuestReward, TargetItemReward, EnhanceOperation {

    public IncreasePowerLevelReward(int amount, int cap) {
        this(amount, cap, Optional.empty());
    }

    public static final MapCodec<IncreasePowerLevelReward> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.INT.optionalFieldOf("amount", 1).forGetter(IncreasePowerLevelReward::amount),
                    Codec.INT.optionalFieldOf("cap", Integer.MAX_VALUE).forGetter(IncreasePowerLevelReward::cap),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(IncreasePowerLevelReward::textureOverrideId)
            ).apply(instance, IncreasePowerLevelReward::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return ResourceLocation.fromNamespaceAndPath("dungeon_difficulty", "increase_power_level");
    }

    @Override
    public boolean isValidTarget(Level level, ItemStack stack) {
        return !stack.isEmpty()
                && (!DungeonDifficultyCompat.isLoaded() || DungeonDifficultyCompat.getPowerLevel(stack) < cap);
    }

    @Override
    public void applyToTarget(ServerPlayer player, ItemStack stack) {
        if (!DungeonDifficultyCompat.isLoaded()) {
            QuestAPI.LOGGER.warn("[IncreasePowerLevelReward] Dungeon Difficulty isn't loaded - skipping reward");
            return;
        }
        DungeonDifficultyCompat.increasePowerLevel(stack, amount, cap);
    }

    @Override
    public void grant(ServerPlayer player) {
        QuestAPI.LOGGER.warn("[IncreasePowerLevelReward] grant(player) called without a target item - ignoring");
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("reward.quest_api.increase_power_level", amount);
    }

    @Override
    public Optional<ItemStack> getDisplayItem() {
        return Optional.empty();
    }
}
