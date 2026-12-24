package com.qeapi.quest.condition;

import com.mojang.serialization.MapCodec;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record NoTradingCondition(ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("no_trading");

    public static final MapCodec<NoTradingCondition> CODEC = ConditionSettings.MAP_CODEC.xmap(NoTradingCondition::new, NoTradingCondition::settings);

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new NoTradingCondition(settings);
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("condition.quest_api.no_trading");
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        return event instanceof ConditionEvent.Traded ? 1 : 0;
    }
}
