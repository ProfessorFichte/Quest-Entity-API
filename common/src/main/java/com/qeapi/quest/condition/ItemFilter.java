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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.stream.Stream;

/** The flat fields item_ids and item_tags. An empty filter matches every item. */
public record ItemFilter(List<ResourceLocation> ids, List<TagKey<Item>> tags) {

    public static final ItemFilter ANY = new ItemFilter(List.of(), List.of());

    public static final MapCodec<ItemFilter> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("item_ids", List.of()).forGetter(ItemFilter::ids),
                    FlexibleListCodec.listOrSingle(TagKey.codec(Registries.ITEM)).optionalFieldOf("item_tags", List.of()).forGetter(ItemFilter::tags)
            ).apply(instance, ItemFilter::new)
    );

    public boolean isEmpty() {
        return ids.isEmpty() && tags.isEmpty();
    }

    public boolean matches(ItemStack stack) {
        return isEmpty() || ids.contains(BuiltInRegistries.ITEM.getKey(stack.getItem())) || tags.stream().anyMatch(stack::is);
    }

    ConditionPreview preview() {
        return ConditionPreview.ofItems(items());
    }

    List<Item> items() {
        return ConditionPreview.resolve(BuiltInRegistries.ITEM, ids, tags).map(Holder::value).toList();
    }

    /** The key itself without a filter, otherwise key.list with the names. */
    Component describe(String key) {
        return isEmpty() ? Component.translatable(key) : Component.translatable(key + ".list", ConditionNames.join(names()));
    }

    List<Component> names() {
        return Stream.concat(ids.stream().map(id -> BuiltInRegistries.ITEM.get(id).getDescription()),
                tags.stream().map(tag -> ConditionNames.tag("item", tag))).toList();
    }
}
