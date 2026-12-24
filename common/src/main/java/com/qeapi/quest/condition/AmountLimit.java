package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/** A fixed amount or a percentage of the player's maximum health, zero if neither is set. */
public record AmountLimit(Optional<Float> amount, Optional<Float> percent) {

    public static final AmountLimit NONE = new AmountLimit(Optional.empty(), Optional.empty());

    public static final MapCodec<AmountLimit> MAP_CODEC = RecordCodecBuilder.<AmountLimit>mapCodec(instance ->
            instance.group(
                    Codec.floatRange(0, Float.MAX_VALUE).optionalFieldOf("amount").forGetter(AmountLimit::amount),
                    Codec.floatRange(0, Float.MAX_VALUE).optionalFieldOf("percent").forGetter(AmountLimit::percent)
            ).apply(instance, AmountLimit::new)
    ).validate(limit -> limit.amount.isPresent() && limit.percent.isPresent()
            ? DataResult.error(() -> "Use either amount or percent, not both") : DataResult.success(limit));

    public static AmountLimit amount(float amount) {
        return new AmountLimit(Optional.of(amount), Optional.empty());
    }

    public static AmountLimit percent(float percent) {
        return new AmountLimit(Optional.empty(), Optional.of(percent));
    }

    float resolve(Player player) {
        return amount.orElseGet(() -> percent.map(value -> player.getMaxHealth() * value / 100).orElse(0f));
    }

    Component describe(String key) {
        if (amount.orElse(0f) > 0) return Component.translatable(key + ".amount", ConditionNames.number(amount.get()));
        if (percent.orElse(0f) > 0) return Component.translatable(key + ".percent", ConditionNames.number(percent.get()));
        return Component.translatable(key);
    }
}
