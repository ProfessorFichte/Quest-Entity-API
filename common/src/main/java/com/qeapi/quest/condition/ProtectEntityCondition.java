package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntityAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;

/** Fails when a protected entity dies, no matter who or what killed it. */
public record ProtectEntityCondition(Target target, EntityFilter entities, int radius, ConditionSettings settings) implements QuestCondition {

    public enum Target implements StringRepresentable {
        NEARBY("nearby"),
        OWN_PETS("own_pets"),
        DELIVERY_TARGET("delivery_target");

        public static final Codec<Target> CODEC = StringRepresentable.fromEnum(Target::values);
        private final String name;

        Target(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final ResourceLocation TYPE_ID = QuestAPI.id("protect_entity");

    public static final int DEFAULT_RADIUS = 32;

    public static final MapCodec<ProtectEntityCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Target.CODEC.optionalFieldOf("target", Target.NEARBY).forGetter(ProtectEntityCondition::target),
                    EntityFilter.MAP_CODEC.forGetter(ProtectEntityCondition::entities),
                    Codec.intRange(1, 256).optionalFieldOf("radius", DEFAULT_RADIUS).forGetter(ProtectEntityCondition::radius),
                    ConditionSettings.MAP_CODEC.forGetter(ProtectEntityCondition::settings)
            ).apply(instance, ProtectEntityCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new ProtectEntityCondition(target, entities, radius, settings);
    }

    @Override
    public ConditionPreview getPreview() {
        return entities.preview();
    }

    @Override
    public Component getDisplayText() {
        return entities.describe("condition.quest_api.protect_entity." + target.getSerializedName());
    }

    @Override
    public float update(ConditionContext context, ConditionEvent event, float total) {
        return event instanceof ConditionEvent.EntityDied died && isProtected(context, died.entity()) ? total + 1 : total;
    }

    private boolean isProtected(ConditionContext context, LivingEntity dead) {
        ServerPlayer player = context.player();
        if (!entities.matches(dead)) return false;
        return switch (target) {
            case NEARBY -> dead.level() == player.level() && dead.closerThan(player, radius);
            case OWN_PETS -> dead instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID());
            case DELIVERY_TARGET -> QuestEntityAccess.getPlayerData(player).giversWaitingOn(dead.getUUID()).contains(context.giverUuid());
        };
    }
}
