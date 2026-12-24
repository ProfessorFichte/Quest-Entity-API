package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Counts once the food level was high enough, so accepting the quest hungry doesn't fail it. */
public record MinFoodCondition(int level, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("min_food");

    public static final MapCodec<MinFoodCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.intRange(1, 20).fieldOf("level").forGetter(MinFoodCondition::level),
                    ConditionSettings.MAP_CODEC.forGetter(MinFoodCondition::settings)
            ).apply(instance, MinFoodCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new MinFoodCondition(level, settings);
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("condition.quest_api.min_food", level);
    }

    @Override
    public float update(ConditionContext context, ConditionEvent event, float total) {
        return event instanceof ConditionEvent.Second ? GracePeriod.nextOnceKept(context.player(), this, total,
                context.player().getFoodData().getFoodLevel() >= level, 0) : total;
    }
}
