package com.qeapi.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.util.FlexibleListCodec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// registry-free item filter that fits the quest codec's plain-JsonOps loader
public record ItemMatchPredicate(
        List<ResourceLocation> hasComponents,
        List<TagKey<Item>> anyOfTags
) {

    public static final ItemMatchPredicate EMPTY = new ItemMatchPredicate(List.of(), List.of());

    public static final Codec<ItemMatchPredicate> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("has_components", List.of()).forGetter(ItemMatchPredicate::hasComponents),
                    FlexibleListCodec.listOrSingle(TagKey.codec(Registries.ITEM)).optionalFieldOf("any_of_tags", List.of()).forGetter(ItemMatchPredicate::anyOfTags)
            ).apply(instance, ItemMatchPredicate::new)
    );

    public static ItemMatchPredicate hasComponents(String... componentIds) {
        return new ItemMatchPredicate(
                java.util.Arrays.stream(componentIds).map(ResourceLocation::parse).toList(), List.of());
    }

    public boolean isEmpty() {
        return hasComponents.isEmpty() && anyOfTags.isEmpty();
    }

    public boolean matches(ItemStack stack) {
        if (isEmpty()) return true;
        if (stack.isEmpty()) return false;

        for (ResourceLocation componentId : hasComponents) {
            DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(componentId);
            if (type == null || !stack.has(type)) return false;
        }

        return anyOfTags.isEmpty() || anyOfTags.stream().anyMatch(stack::is);
    }
}
