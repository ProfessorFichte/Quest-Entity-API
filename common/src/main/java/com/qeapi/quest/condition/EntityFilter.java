package com.qeapi.quest.condition;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.util.FlexibleListCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.stream.Stream;

/** The flat fields entity_ids and entity_tags. An empty filter matches every entity. */
public record EntityFilter(List<ResourceLocation> ids, List<TagKey<EntityType<?>>> tags) {

    public static final EntityFilter ANY = new EntityFilter(List.of(), List.of());

    public static final MapCodec<EntityFilter> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("entity_ids", List.of()).forGetter(EntityFilter::ids),
                    FlexibleListCodec.listOrSingle(TagKey.codec(Registries.ENTITY_TYPE)).optionalFieldOf("entity_tags", List.of())
                            .forGetter(EntityFilter::tags)
            ).apply(instance, EntityFilter::new)
    );

    public boolean isEmpty() {
        return ids.isEmpty() && tags.isEmpty();
    }

    public boolean matches(Entity entity) {
        return isEmpty() || ids.contains(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))
                || tags.stream().anyMatch(entity.getType()::is);
    }

    ConditionPreview preview() {
        return ConditionPreview.ofEntities(types());
    }

    List<EntityType<?>> types() {
        return ConditionPreview.resolve(BuiltInRegistries.ENTITY_TYPE, ids, tags).<EntityType<?>>map(Holder::value).toList();
    }

    /** The key itself without a filter, otherwise key.list with the names. */
    Component describe(String key) {
        return isEmpty() ? Component.translatable(key) : Component.translatable(key + ".list", names());
    }

    Component names() {
        return ConditionNames.join(Stream.concat(ids.stream().map(id -> BuiltInRegistries.ENTITY_TYPE.get(id).getDescription()),
                tags.stream().map(tag -> ConditionNames.tag("entity_type", tag))).toList());
    }
}
