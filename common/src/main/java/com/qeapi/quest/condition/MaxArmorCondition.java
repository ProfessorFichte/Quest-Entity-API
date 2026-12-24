package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** With an item filter only matching pieces are limited. */
public record MaxArmorCondition(int maxPieces, ItemFilter armor, int graceSeconds, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("max_armor");

    public static final MapCodec<MaxArmorCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.intRange(0, 3).optionalFieldOf("max_pieces", 0).forGetter(MaxArmorCondition::maxPieces),
                    ItemFilter.MAP_CODEC.forGetter(MaxArmorCondition::armor),
                    GracePeriod.field(10).forGetter(MaxArmorCondition::graceSeconds),
                    ConditionSettings.MAP_CODEC.forGetter(MaxArmorCondition::settings)
            ).apply(instance, MaxArmorCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new MaxArmorCondition(maxPieces, armor, graceSeconds, settings);
    }

    @Override
    public ConditionPreview getPreview() {
        return armor.preview();
    }

    @Override
    public Component getDisplayText() {
        if (maxPieces == 0) return armor.describe("condition.quest_api.max_armor");
        return armor.isEmpty() ? Component.translatable("condition.quest_api.max_armor.pieces", maxPieces)
                : Component.translatable("condition.quest_api.max_armor.pieces.list", maxPieces, ConditionNames.join(armor.names()));
    }

    @Override
    public float update(ConditionContext context, ConditionEvent event, float total) {
        return event instanceof ConditionEvent.Second
                ? GracePeriod.next(context.player(), this, total, wornPieces(context.player()) > maxPieces, graceSeconds) : total;
    }

    @Override
    public float limit(Player player) {
        return graceSeconds;
    }

    private int wornPieces(ServerPlayer player) {
        int pieces = 0;
        for (ItemStack stack : player.getArmorSlots()) {
            if (!stack.isEmpty() && armor.matches(stack)) pieces++;
        }
        return pieces;
    }
}
