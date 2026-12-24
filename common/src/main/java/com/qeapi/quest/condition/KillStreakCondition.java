package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/** Starts with the first kill. The total holds the second of the last kill plus one, 0 means no kill yet. */
public record KillStreakCondition(int seconds, EntityFilter entities, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("kill_streak");

    public static final MapCodec<KillStreakCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.intRange(1, Integer.MAX_VALUE).fieldOf("seconds").forGetter(KillStreakCondition::seconds),
                    EntityFilter.MAP_CODEC.forGetter(KillStreakCondition::entities),
                    ConditionSettings.MAP_CODEC.forGetter(KillStreakCondition::settings)
            ).apply(instance, KillStreakCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new KillStreakCondition(seconds, entities, settings);
    }

    @Override
    public ConditionPreview getPreview() {
        return entities.preview();
    }

    @Override
    public Component getDisplayText() {
        return entities.isEmpty() ? Component.translatable("condition.quest_api.kill_streak", seconds)
                : Component.translatable("condition.quest_api.kill_streak.list", entities.names(), seconds);
    }

    @Override
    public float update(ConditionContext context, ConditionEvent event, float total) {
        return event instanceof ConditionEvent.EntityKilled killed && entities.matches(killed.entity()) ? context.elapsedSeconds() + 1 : total;
    }

    @Override
    public float limit(Player player) {
        return Float.MAX_VALUE;
    }

    @Override
    public Optional<Integer> remainingSeconds(int elapsedSeconds, float total) {
        return total <= 0 ? Optional.empty() : Optional.of(Math.max(0, seconds - (elapsedSeconds - (int) total + 1)));
    }
}
