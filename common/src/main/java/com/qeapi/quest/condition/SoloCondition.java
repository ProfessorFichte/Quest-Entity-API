package com.qeapi.quest.condition;

import com.mojang.serialization.MapCodec;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Kills of teammates and of mobs another player has hurt don't count, see QuestConditionHandler.countKill.
 * It doesn't fail the quest, otherwise anyone could ruin it with a single hit.
 */
public record SoloCondition(ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("solo");

    public static final MapCodec<SoloCondition> CODEC = ConditionSettings.MAP_CODEC.xmap(SoloCondition::new, SoloCondition::settings);

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new SoloCondition(settings);
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("condition.quest_api.solo");
    }
}
