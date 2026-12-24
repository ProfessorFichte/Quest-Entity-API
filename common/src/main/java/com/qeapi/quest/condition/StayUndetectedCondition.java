package com.qeapi.quest.condition;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/** Detected means that a mob has the player as its target. */
public record StayUndetectedCondition(EntityFilter entities, int graceSeconds, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("stay_undetected");

    private static final double RANGE = 48;

    public static final MapCodec<StayUndetectedCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    EntityFilter.MAP_CODEC.forGetter(StayUndetectedCondition::entities),
                    GracePeriod.field(0).forGetter(StayUndetectedCondition::graceSeconds),
                    ConditionSettings.MAP_CODEC.forGetter(StayUndetectedCondition::settings)
            ).apply(instance, StayUndetectedCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new StayUndetectedCondition(entities, graceSeconds, settings);
    }

    @Override
    public ConditionPreview getPreview() {
        return entities.preview();
    }

    @Override
    public Component getDisplayText() {
        return entities.describe("condition.quest_api.stay_undetected");
    }

    @Override
    public float update(ConditionContext context, ConditionEvent event, float total) {
        return event instanceof ConditionEvent.Second
                ? GracePeriod.next(context.player(), this, total, isDetected(context.player()), graceSeconds) : total;
    }

    @Override
    public float limit(Player player) {
        return graceSeconds;
    }

    private boolean isDetected(ServerPlayer player) {
        return !player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RANGE),
                mob -> mob.getTarget() == player && entities.matches(mob)).isEmpty();
    }
}
