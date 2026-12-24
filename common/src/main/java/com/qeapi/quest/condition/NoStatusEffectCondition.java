package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.util.FlexibleListCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** An effect is forbidden if the ids, tags or category match, without any of them every effect is. */
public record NoStatusEffectCondition(List<ResourceLocation> effectIds, List<TagKey<MobEffect>> effectTags, Optional<Category> category,
                                      boolean onlyFromMobs, ConditionSettings settings) implements QuestCondition {

    public enum Category implements StringRepresentable {
        HARMFUL("harmful", MobEffectCategory.HARMFUL),
        BENEFICIAL("beneficial", MobEffectCategory.BENEFICIAL),
        NEUTRAL("neutral", MobEffectCategory.NEUTRAL);

        public static final Codec<Category> CODEC = StringRepresentable.fromEnum(Category::values);
        private final String name;
        private final MobEffectCategory vanilla;

        Category(String name, MobEffectCategory vanilla) {
            this.name = name;
            this.vanilla = vanilla;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final ResourceLocation TYPE_ID = QuestAPI.id("no_status_effect");

    public static final MapCodec<NoStatusEffectCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("effect_ids", List.of())
                            .forGetter(NoStatusEffectCondition::effectIds),
                    FlexibleListCodec.listOrSingle(TagKey.codec(Registries.MOB_EFFECT)).optionalFieldOf("effect_tags", List.of())
                            .forGetter(NoStatusEffectCondition::effectTags),
                    Category.CODEC.optionalFieldOf("category").forGetter(NoStatusEffectCondition::category),
                    Codec.BOOL.optionalFieldOf("only_from_mobs", false).forGetter(NoStatusEffectCondition::onlyFromMobs),
                    ConditionSettings.MAP_CODEC.forGetter(NoStatusEffectCondition::settings)
            ).apply(instance, NoStatusEffectCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new NoStatusEffectCondition(effectIds, effectTags, category, onlyFromMobs, settings);
    }

    @Override
    public ConditionPreview getPreview() {
        return ConditionPreview.ofEffects(ConditionPreview.resolve(BuiltInRegistries.MOB_EFFECT, effectIds, effectTags).toList());
    }

    @Override
    public Component getDisplayText() {
        List<Component> names = new ArrayList<>();
        category.ifPresent(value -> names.add(Component.translatable("condition.quest_api.effect_category." + value.getSerializedName())));
        effectIds.forEach(id -> names.add(ConditionNames.translated("effect", id)));
        effectTags.forEach(tag -> names.add(ConditionNames.tag("mob_effect", tag)));
        Component text = names.isEmpty() ? Component.translatable("condition.quest_api.no_status_effect")
                : Component.translatable("condition.quest_api.no_status_effect.list", ConditionNames.join(names));
        return onlyFromMobs ? Component.translatable("condition.quest_api.from_mobs", text) : text;
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        return event instanceof ConditionEvent.EffectReceived received
                && (!onlyFromMobs || received.source() instanceof Mob) && matches(received.effect().getEffect()) ? 1 : 0;
    }

    private boolean matches(Holder<MobEffect> effect) {
        if (effectIds.isEmpty() && effectTags.isEmpty() && category.isEmpty()) return true;
        return effectIds.contains(BuiltInRegistries.MOB_EFFECT.getKey(effect.value())) || effectTags.stream().anyMatch(effect::is)
                || category.filter(value -> value.vanilla == effect.value().getCategory()).isPresent();
    }
}
