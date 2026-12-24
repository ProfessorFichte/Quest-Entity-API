package com.qeapi.quest.condition;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Without ids and tags every item is forbidden. Placing blocks is not an item use, see {@link NoBlockCondition}. */
public record NoItemUseCondition(ItemFilter items, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("no_item_use");

    public static final MapCodec<NoItemUseCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ItemFilter.MAP_CODEC.forGetter(NoItemUseCondition::items),
                    ConditionSettings.MAP_CODEC.forGetter(NoItemUseCondition::settings)
            ).apply(instance, NoItemUseCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new NoItemUseCondition(items, settings);
    }

    @Override
    public ConditionPreview getPreview() {
        return items.preview();
    }

    @Override
    public Component getDisplayText() {
        return items.describe("condition.quest_api.no_item_use");
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        return event instanceof ConditionEvent.ItemUsed used && items.matches(used.stack()) ? 1 : 0;
    }
}
