package com.qeapi.quest.condition;

import com.mojang.serialization.MapCodec;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record NoDeathCondition(ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("no_death");

    public static final MapCodec<NoDeathCondition> CODEC = ConditionSettings.MAP_CODEC.xmap(NoDeathCondition::new, NoDeathCondition::settings);

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new NoDeathCondition(settings);
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("condition.quest_api.no_death");
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        return event instanceof ConditionEvent.Died ? 1 : 0;
    }
}
