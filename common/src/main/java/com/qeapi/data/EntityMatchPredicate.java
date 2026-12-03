package com.qeapi.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.util.FlexibleListCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// registry-free entity filter for the quest codec's plain-JsonOps loader; equipment/effects cover the
// common cases, and nbt is the escape hatch for anything else (custom name, profession, player-head
// texture, attribute overrides - a partial NBT match against the entity's serialized form)
public record EntityMatchPredicate(
        List<ResourceLocation> equipmentItems,
        List<TagKey<Item>> equipmentTags,
        List<ResourceLocation> requiredEffects,
        Optional<String> customName,
        Optional<String> nbt
) {

    public static final EntityMatchPredicate EMPTY =
            new EntityMatchPredicate(List.of(), List.of(), List.of(), Optional.empty(), Optional.empty());

    public static final Codec<EntityMatchPredicate> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("equipment_items", List.of()).forGetter(EntityMatchPredicate::equipmentItems),
                    FlexibleListCodec.listOrSingle(TagKey.codec(Registries.ITEM)).optionalFieldOf("equipment_tags", List.of()).forGetter(EntityMatchPredicate::equipmentTags),
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("required_effects", List.of()).forGetter(EntityMatchPredicate::requiredEffects),
                    Codec.STRING.optionalFieldOf("custom_name").forGetter(EntityMatchPredicate::customName),
                    Codec.STRING.optionalFieldOf("nbt").forGetter(EntityMatchPredicate::nbt)
            ).apply(instance, EntityMatchPredicate::new)
    );

    public static EntityMatchPredicate equipment(String... itemIds) {
        return new EntityMatchPredicate(
                java.util.Arrays.stream(itemIds).map(ResourceLocation::parse).toList(),
                List.of(), List.of(), Optional.empty(), Optional.empty());
    }

    public static EntityMatchPredicate nbt(String snbt) {
        return new EntityMatchPredicate(List.of(), List.of(), List.of(), Optional.empty(), Optional.of(snbt));
    }

    public boolean isEmpty() {
        return equipmentItems.isEmpty() && equipmentTags.isEmpty() && requiredEffects.isEmpty()
                && customName.isEmpty() && nbt.isEmpty();
    }

    public boolean matches(LivingEntity entity) {
        if (isEmpty()) return true;

        List<ItemStack> equipped = new ArrayList<>();
        entity.getArmorSlots().forEach(equipped::add);
        equipped.add(entity.getMainHandItem());
        equipped.add(entity.getOffhandItem());

        for (ResourceLocation itemId : equipmentItems) {
            if (equipped.stream().noneMatch(s -> !s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).equals(itemId))) {
                return false;
            }
        }
        for (TagKey<Item> tag : equipmentTags) {
            if (equipped.stream().noneMatch(s -> s.is(tag))) return false;
        }

        for (ResourceLocation effectId : requiredEffects) {
            Holder<MobEffect> effect = BuiltInRegistries.MOB_EFFECT.getHolder(effectId).orElse(null);
            if (effect == null || !entity.hasEffect(effect)) return false;
        }

        if (customName.isPresent()) {
            if (entity.getCustomName() == null || !entity.getCustomName().getString().equals(customName.get())) {
                return false;
            }
        }

        if (nbt.isPresent()) {
            CompoundTag expected = parse(nbt.get());
            if (expected == null) return false;
            CompoundTag actual = new CompoundTag();
            entity.saveWithoutId(actual);
            if (!NbtUtils.compareNbt(expected, actual, true)) return false;
        }

        return true;
    }

    private static CompoundTag parse(String snbt) {
        try {
            return TagParser.parseTag(snbt);
        } catch (Exception e) {
            QuestAPI.LOGGER.error("Invalid entity_predicate nbt: {}", e.getMessage());
            return null;
        }
    }
}
