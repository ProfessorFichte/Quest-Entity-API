package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Only checked when the player takes damage, so accepting the quest with low health doesn't fail it. */
public record MinHealthCondition(float percent, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("min_health");

    public static final MapCodec<MinHealthCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.floatRange(0, 100).fieldOf("percent").forGetter(MinHealthCondition::percent),
                    ConditionSettings.MAP_CODEC.forGetter(MinHealthCondition::settings)
            ).apply(instance, MinHealthCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new MinHealthCondition(percent, settings);
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("condition.quest_api.min_health", ConditionNames.number(percent));
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        return event instanceof ConditionEvent.DamageTaken && player.getHealth() < player.getMaxHealth() * percent / 100 ? 1 : 0;
    }
}
