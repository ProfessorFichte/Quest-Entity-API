package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.util.FlexibleListCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Without amount and percent no damage at all is allowed. */
public record MaxDamageCondition(AmountLimit max, List<ResourceLocation> damageTypes, List<TagKey<DamageType>> damageTypeTags,
                                 ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("max_damage");

    public static final MapCodec<MaxDamageCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    AmountLimit.MAP_CODEC.forGetter(MaxDamageCondition::max),
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("damage_types", List.of())
                            .forGetter(MaxDamageCondition::damageTypes),
                    FlexibleListCodec.listOrSingle(TagKey.codec(Registries.DAMAGE_TYPE)).optionalFieldOf("damage_type_tags", List.of())
                            .forGetter(MaxDamageCondition::damageTypeTags),
                    ConditionSettings.MAP_CODEC.forGetter(MaxDamageCondition::settings)
            ).apply(instance, MaxDamageCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new MaxDamageCondition(max, damageTypes, damageTypeTags, settings);
    }

    @Override
    public Component getDisplayText() {
        Component text = max.describe("condition.quest_api.max_damage");
        if (damageTypes.isEmpty() && damageTypeTags.isEmpty()) return text;
        return Component.translatable("condition.quest_api.only", text, ConditionNames.join(Stream.concat(
                damageTypes.stream().map(id -> ConditionNames.translated("damage_type", id)),
                damageTypeTags.stream().map(tag -> ConditionNames.tag("damage_type", tag))).toList()));
    }

    @Override
    public Optional<Component> getTrackerText() {
        return Optional.of(Component.translatable("hud.quest_api.tracker_damage"));
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        return event instanceof ConditionEvent.DamageTaken damage && matches(damage.source()) ? damage.amount() : 0;
    }

    private boolean matches(DamageSource source) {
        if (damageTypes.isEmpty() && damageTypeTags.isEmpty()) return true;
        return damageTypes.stream().anyMatch(id -> source.typeHolder().is(id)) || damageTypeTags.stream().anyMatch(source::is);
    }

    @Override
    public float limit(Player player) {
        return max.resolve(player);
    }
}
