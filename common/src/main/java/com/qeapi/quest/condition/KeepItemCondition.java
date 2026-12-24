package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Counts from the moment the player has the items for the first time. */
public record KeepItemCondition(ItemFilter items, int amount, int graceSeconds, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("keep_item");

    public static final MapCodec<KeepItemCondition> CODEC = RecordCodecBuilder.<KeepItemCondition>mapCodec(instance ->
            instance.group(
                    ItemFilter.MAP_CODEC.forGetter(KeepItemCondition::items),
                    Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("amount", 1).forGetter(KeepItemCondition::amount),
                    GracePeriod.field(3).forGetter(KeepItemCondition::graceSeconds),
                    ConditionSettings.MAP_CODEC.forGetter(KeepItemCondition::settings)
            ).apply(instance, KeepItemCondition::new)
    ).validate(condition -> condition.items.isEmpty()
            ? DataResult.error(() -> "keep_item needs item_ids or item_tags") : DataResult.success(condition));

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new KeepItemCondition(items, amount, graceSeconds, settings);
    }

    @Override
    public ConditionPreview getPreview() {
        return items.preview();
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("condition.quest_api.keep_item", amount, ConditionNames.join(items.names()));
    }

    @Override
    public float update(ConditionContext context, ConditionEvent event, float total) {
        return event instanceof ConditionEvent.Second
                ? GracePeriod.nextOnceKept(context.player(), this, total, count(context.player()) >= amount, graceSeconds) : total;
    }

    @Override
    public float limit(Player player) {
        return graceSeconds;
    }

    private int count(ServerPlayer player) {
        ItemStack carried = player.containerMenu.getCarried();
        int count = !carried.isEmpty() && items.matches(carried) ? carried.getCount() : 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && items.matches(stack)) count += stack.getCount();
        }
        return count;
    }
}
