package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/** Without amount and percent no healing at all is allowed. */
public record MaxHealingCondition(AmountLimit max, boolean countNaturalRegeneration, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("max_healing");

    public static final MapCodec<MaxHealingCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    AmountLimit.MAP_CODEC.forGetter(MaxHealingCondition::max),
                    Codec.BOOL.optionalFieldOf("count_natural_regeneration", false).forGetter(MaxHealingCondition::countNaturalRegeneration),
                    ConditionSettings.MAP_CODEC.forGetter(MaxHealingCondition::settings)
            ).apply(instance, MaxHealingCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new MaxHealingCondition(max, countNaturalRegeneration, settings);
    }

    @Override
    public Component getDisplayText() {
        Component text = max.describe("condition.quest_api.max_healing");
        return countNaturalRegeneration ? Component.translatable("condition.quest_api.max_healing.natural", text) : text;
    }

    @Override
    public Optional<Component> getTrackerText() {
        return Optional.of(Component.translatable("hud.quest_api.tracker_healing"));
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        return event instanceof ConditionEvent.Healed healed && (countNaturalRegeneration || !healed.natural()) ? healed.amount() : 0;
    }

    @Override
    public float limit(Player player) {
        return max.resolve(player);
    }
}
