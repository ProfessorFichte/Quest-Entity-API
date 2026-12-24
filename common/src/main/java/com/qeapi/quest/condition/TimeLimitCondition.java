package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

public record TimeLimitCondition(int seconds, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("time_limit");

    private static final int CLOCK_FRAMES = 32;

    public static final MapCodec<TimeLimitCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.intRange(1, Integer.MAX_VALUE).fieldOf("seconds").forGetter(TimeLimitCondition::seconds),
                    ConditionSettings.MAP_CODEC.forGetter(TimeLimitCondition::settings)
            ).apply(instance, TimeLimitCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new TimeLimitCondition(seconds, settings);
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable(settings.stopWhenTasksDone()
                ? "condition.quest_api.time_limit" : "condition.quest_api.time_limit.with_return", formatTime(seconds));
    }

    @Override
    public int getTextureFrames() {
        return settings.textureOverrideId().isPresent() ? 1 : CLOCK_FRAMES;
    }

    @Override
    public int getTextureFrame(int elapsedSeconds) {
        return Math.clamp((long) elapsedSeconds * getTextureFrames() / seconds, 0, getTextureFrames() - 1);
    }

    @Override
    public Optional<Integer> remainingSeconds(int elapsedSeconds, float total) {
        return Optional.of(Math.max(0, seconds - elapsedSeconds));
    }

    public static String formatTime(int seconds) {
        int hours = seconds / 3600;
        int minutes = seconds / 60 % 60;
        return hours > 0
                ? String.format("%d:%02d:%02d", hours, minutes, seconds % 60)
                : String.format("%d:%02d", minutes, seconds % 60);
    }
}
