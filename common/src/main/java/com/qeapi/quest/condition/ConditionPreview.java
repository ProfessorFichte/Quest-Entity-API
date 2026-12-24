package com.qeapi.quest.condition;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.stream.Stream;

/** What the tooltip of a condition shows as icons. Spells and spell pools need Spell Engine. */
public record ConditionPreview(List<EntityType<?>> entities, List<Item> items, List<Holder<MobEffect>> effects,
                               List<ResourceLocation> spellIds, List<ResourceLocation> spellPools) {

    public static final ConditionPreview EMPTY = new ConditionPreview(List.of(), List.of(), List.of(), List.of(), List.of());

    public static ConditionPreview ofEntities(List<EntityType<?>> entities) {
        return new ConditionPreview(entities, List.of(), List.of(), List.of(), List.of());
    }

    public static ConditionPreview ofItems(List<Item> items) {
        return new ConditionPreview(List.of(), items, List.of(), List.of(), List.of());
    }

    public static ConditionPreview ofEffects(List<Holder<MobEffect>> effects) {
        return new ConditionPreview(List.of(), List.of(), effects, List.of(), List.of());
    }

    public static ConditionPreview ofSpells(List<ResourceLocation> spellIds, List<ResourceLocation> spellPools) {
        return new ConditionPreview(List.of(), List.of(), List.of(), spellIds, spellPools);
    }

    static <T> Stream<Holder<T>> resolve(Registry<T> registry, List<ResourceLocation> ids, List<TagKey<T>> tags) {
        return Stream.concat(ids.stream().flatMap(id -> registry.getHolder(id).stream()),
                tags.stream().flatMap(tag -> registry.getTag(tag).stream()).flatMap(HolderSet::stream)).distinct();
    }
}
