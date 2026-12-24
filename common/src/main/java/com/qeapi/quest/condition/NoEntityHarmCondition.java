package com.qeapi.quest.condition;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Backs both no_entity_kill and no_damage_dealt. Without ids and tags every entity is protected. Pets and teammates don't count. */
public record NoEntityHarmCondition(boolean kill, EntityFilter entities, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation KILL_ID = QuestAPI.id("no_entity_kill");
    public static final ResourceLocation DAMAGE_ID = QuestAPI.id("no_damage_dealt");

    public static final MapCodec<NoEntityHarmCondition> KILL_CODEC = codec(true);
    public static final MapCodec<NoEntityHarmCondition> DAMAGE_CODEC = codec(false);

    private static MapCodec<NoEntityHarmCondition> codec(boolean kill) {
        return RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        EntityFilter.MAP_CODEC.forGetter(NoEntityHarmCondition::entities),
                        ConditionSettings.MAP_CODEC.forGetter(NoEntityHarmCondition::settings)
                ).apply(instance, (entities, settings) -> new NoEntityHarmCondition(kill, entities, settings))
        );
    }

    @Override
    public ResourceLocation getTypeId() {
        return kill ? KILL_ID : DAMAGE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new NoEntityHarmCondition(kill, entities, settings);
    }

    @Override
    public ConditionPreview getPreview() {
        return entities.preview();
    }

    @Override
    public Component getDisplayText() {
        return entities.describe("condition.quest_api." + getTypeId().getPath());
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        if (kill && event instanceof ConditionEvent.EntityKilled killed) return entities.matches(killed.entity()) ? 1 : 0;
        if (!kill && event instanceof ConditionEvent.DamageDealt dealt) return entities.matches(dealt.target()) ? dealt.amount() : 0;
        return 0;
    }
}
