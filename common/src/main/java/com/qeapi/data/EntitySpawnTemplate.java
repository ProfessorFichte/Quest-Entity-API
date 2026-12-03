package com.qeapi.data;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public record EntitySpawnTemplate(
        Map<EquipmentSlot, ResourceLocation> equipment,
        Optional<String> customName,
        Map<ResourceLocation, Double> attributes,
        Optional<String> playerHeadTexture,
        Optional<String> nbt
) {

    public static final EntitySpawnTemplate EMPTY =
            new EntitySpawnTemplate(Map.of(), Optional.empty(), Map.of(), Optional.empty(), Optional.empty());

    public static final Codec<EntitySpawnTemplate> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.unboundedMap(EquipmentSlot.CODEC, ResourceLocation.CODEC).optionalFieldOf("equipment", Map.of()).forGetter(EntitySpawnTemplate::equipment),
                    Codec.STRING.optionalFieldOf("custom_name").forGetter(EntitySpawnTemplate::customName),
                    Codec.unboundedMap(ResourceLocation.CODEC, Codec.DOUBLE).optionalFieldOf("attributes", Map.of()).forGetter(EntitySpawnTemplate::attributes),
                    Codec.STRING.optionalFieldOf("player_head_texture").forGetter(EntitySpawnTemplate::playerHeadTexture),
                    Codec.STRING.optionalFieldOf("nbt").forGetter(EntitySpawnTemplate::nbt)
            ).apply(instance, EntitySpawnTemplate::new)
    );

    public boolean isEmpty() {
        return equipment.isEmpty() && customName.isEmpty() && attributes.isEmpty()
                && playerHeadTexture.isEmpty() && nbt.isEmpty();
    }

    public void apply(Entity entity) {
        if (isEmpty()) return;

        nbt.ifPresent(snbt -> mergeNbt(entity, snbt));
        customName.ifPresent(name -> entity.setCustomName(Component.literal(name)));

        if (!(entity instanceof LivingEntity living)) return;

        equipment.forEach((slot, itemId) -> {
            Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(null);
            if (item == null) {
                QuestAPI.LOGGER.warn("entity_template: unknown item {} for slot {}", itemId, slot.getName());
                return;
            }
            equip(living, slot, new ItemStack(item));
        });

        playerHeadTexture.ifPresent(texture -> {
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            PropertyMap properties = new PropertyMap();
            properties.put("textures", new Property("textures", texture));
            head.set(DataComponents.PROFILE, new ResolvableProfile(Optional.empty(), Optional.empty(), properties));
            equip(living, EquipmentSlot.HEAD, head);
        });

        attributes.forEach((attributeId, value) -> {
            Holder<Attribute> attribute = BuiltInRegistries.ATTRIBUTE.getHolder(attributeId).orElse(null);
            AttributeInstance instance = attribute == null ? null : living.getAttribute(attribute);
            if (instance == null) {
                QuestAPI.LOGGER.warn("entity_template: {} has no attribute {}", entity.getType(), attributeId);
                return;
            }
            instance.setBaseValue(value);
            if (attribute.is(Attributes.MAX_HEALTH)) {
                living.setHealth(living.getMaxHealth());
            }
        });
    }

    // quest gear must never drop, or a kill quest turns into an armour farm
    private static void equip(LivingEntity living, EquipmentSlot slot, ItemStack stack) {
        living.setItemSlot(slot, stack);
        if (living instanceof Mob mob) {
            mob.setDropChance(slot, 0.0F);
        }
    }

    private static void mergeNbt(Entity entity, String snbt) {
        try {
            CompoundTag extra = TagParser.parseTag(snbt);
            UUID uuid = entity.getUUID();
            CompoundTag tag = entity.saveWithoutId(new CompoundTag());
            tag.merge(extra);
            entity.load(tag);
            entity.setUUID(uuid);
        } catch (Exception e) {
            QuestAPI.LOGGER.error("Invalid entity_template nbt: {}", e.getMessage());
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final Map<EquipmentSlot, ResourceLocation> equipment = new LinkedHashMap<>();
        private Optional<String> customName = Optional.empty();
        private final Map<ResourceLocation, Double> attributes = new LinkedHashMap<>();
        private Optional<String> playerHeadTexture = Optional.empty();
        private Optional<String> nbt = Optional.empty();

        public Builder equipment(EquipmentSlot slot, Item item) {
            this.equipment.put(slot, BuiltInRegistries.ITEM.getKey(item));
            return this;
        }

        public Builder equipment(EquipmentSlot slot, String itemId) {
            this.equipment.put(slot, ResourceLocation.parse(itemId));
            return this;
        }

        public Builder customName(String name) {
            this.customName = Optional.of(name);
            return this;
        }

        public Builder attribute(String attributeId, double value) {
            this.attributes.put(ResourceLocation.parse(attributeId), value);
            return this;
        }

        public Builder playerHeadTexture(String base64Texture) {
            this.playerHeadTexture = Optional.of(base64Texture);
            return this;
        }

        public Builder nbt(String snbt) {
            this.nbt = Optional.of(snbt);
            return this;
        }

        public EntitySpawnTemplate build() {
            return new EntitySpawnTemplate(new LinkedHashMap<>(equipment), customName, new LinkedHashMap<>(attributes), playerHeadTexture, nbt);
        }
    }
}
