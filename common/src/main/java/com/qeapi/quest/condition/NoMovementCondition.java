package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.util.FlexibleListCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Items;

import java.util.List;

public record NoMovementCondition(List<Movement> movements, ConditionSettings settings) implements QuestCondition {

    public enum Movement implements StringRepresentable {
        SPRINT("sprint"),
        JUMP("jump"),
        SWIM("swim"),
        GLIDE("glide"),
        RIDE("ride"),
        ENDER_PEARL("ender_pearl");

        public static final Codec<Movement> CODEC = StringRepresentable.fromEnum(Movement::values);
        private final String name;

        Movement(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final ResourceLocation TYPE_ID = QuestAPI.id("no_movement");

    public static final MapCodec<NoMovementCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ExtraCodecs.nonEmptyList(FlexibleListCodec.listOrSingle(Movement.CODEC)).fieldOf("movements")
                            .forGetter(NoMovementCondition::movements),
                    ConditionSettings.MAP_CODEC.forGetter(NoMovementCondition::settings)
            ).apply(instance, NoMovementCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new NoMovementCondition(movements, settings);
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("condition.quest_api.no_movement", ConditionNames.join(movements.stream()
                .<Component>map(movement -> Component.translatable("condition.quest_api.movement." + movement.getSerializedName())).toList()));
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        if (event instanceof ConditionEvent.ItemUsed used) {
            return movements.contains(Movement.ENDER_PEARL) && used.stack().is(Items.ENDER_PEARL) ? 1 : 0;
        }
        return event instanceof ConditionEvent.Moved moved && movements.contains(moved.movement()) ? 1 : 0;
    }
}
