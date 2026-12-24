package com.qeapi.quest.condition;

import com.mojang.serialization.MapCodec;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record NoSleepCondition(ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("no_sleep");

    public static final MapCodec<NoSleepCondition> CODEC = ConditionSettings.MAP_CODEC.xmap(NoSleepCondition::new, NoSleepCondition::settings);

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new NoSleepCondition(settings);
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("condition.quest_api.no_sleep");
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        return event instanceof ConditionEvent.Second && player.isSleeping() ? 1 : 0;
    }
}
