package com.qeapi.quest.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.util.StructureDistanceUtil;
import com.qeapi.util.StructureMapUtil;
import com.qeapi.util.TextFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

// falls back to the player's own position when granted without entity context (e.g. via
// QuestEntityAccess's direct-completion API), instead of failing outright.
// Exactly one source: structure_id (one structure), structure_ids (random one of the list) or
// structure_tag (random member of a structure tag, server side only). A random pick that isn't
// found within range falls back to the next candidate; the map is named after the found structure.
public record MapToStructureReward(
        List<ResourceLocation> structureIds,
        Optional<TagKey<Structure>> structureTag,
        int maxDistanceRange,
        Optional<ResourceLocation> textureOverrideId
) implements QuestReward, EntityAwareReward {

    public MapToStructureReward(ResourceLocation structureId, int maxDistanceRange) {
        this(List.of(structureId), Optional.empty(), maxDistanceRange, Optional.empty());
    }

    public MapToStructureReward(ResourceLocation structureId, int maxDistanceRange, Optional<ResourceLocation> textureOverrideId) {
        this(List.of(structureId), Optional.empty(), maxDistanceRange, textureOverrideId);
    }

    // the single structure, or the first of the list
    public ResourceLocation structureId() {
        return structureIds.isEmpty() ? ResourceLocation.withDefaultNamespace("empty") : structureIds.get(0);
    }

    private record Raw(Optional<ResourceLocation> structureId, List<ResourceLocation> structureIds,
                       Optional<TagKey<Structure>> structureTag, int maxDistanceRange,
                       Optional<ResourceLocation> textureOverrideId) {}

    private static final MapCodec<Raw> RAW_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.optionalFieldOf("structure_id").forGetter(Raw::structureId),
                    ResourceLocation.CODEC.listOf().optionalFieldOf("structure_ids", List.of()).forGetter(Raw::structureIds),
                    TagKey.codec(Registries.STRUCTURE).optionalFieldOf("structure_tag").forGetter(Raw::structureTag),
                    Codec.intRange(1, Integer.MAX_VALUE)
                            .optionalFieldOf("max_distance_range", StructureDistanceUtil.DEFAULT_MAX_DISTANCE)
                            .forGetter(Raw::maxDistanceRange),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(Raw::textureOverrideId)
            ).apply(instance, Raw::new)
    );

    public static final MapCodec<MapToStructureReward> CODEC = RAW_CODEC.flatXmap(
            raw -> {
                int sources = (raw.structureId().isPresent() ? 1 : 0) + (raw.structureIds().isEmpty() ? 0 : 1)
                        + (raw.structureTag().isPresent() ? 1 : 0);
                if (sources != 1) {
                    return DataResult.error(() -> "map_to_structure needs exactly one of structure_id, structure_ids or structure_tag");
                }
                List<ResourceLocation> ids = raw.structureId().map(List::of).orElse(raw.structureIds());
                return DataResult.success(new MapToStructureReward(ids, raw.structureTag(), raw.maxDistanceRange(), raw.textureOverrideId()));
            },
            reward -> {
                boolean single = reward.structureTag().isEmpty() && reward.structureIds().size() == 1;
                return DataResult.success(new Raw(
                        single ? Optional.of(reward.structureIds().get(0)) : Optional.empty(),
                        single ? List.of() : reward.structureIds(),
                        reward.structureTag(), reward.maxDistanceRange(), reward.textureOverrideId()));
            }
    );

    @Override
    public ResourceLocation getTypeId() {
        return QuestAPI.id("map_to_structure");
    }

    @Override
    public void grant(ServerPlayer player) {
        grantFrom(player, player.serverLevel(), player.blockPosition());
    }

    @Override
    public void grantWithEntity(ServerPlayer player, Entity entity) {
        if (entity.level() instanceof ServerLevel serverLevel) {
            grantFrom(player, serverLevel, entity.blockPosition());
        } else {
            grant(player);
        }
    }

    private void grantFrom(ServerPlayer player, ServerLevel level, BlockPos origin) {
        List<ResourceLocation> candidates = new ArrayList<>(structureIds);
        structureTag.ifPresent(tag -> level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(tag)
                .ifPresent(set -> set.forEach(holder -> holder.unwrapKey().ifPresent(key -> candidates.add(key.location())))));
        Collections.shuffle(candidates, new java.util.Random(player.getRandom().nextLong()));

        boolean random = candidates.size() > 1 || structureTag.isPresent();
        for (ResourceLocation candidate : candidates) {
            Optional<ItemStack> mapStack = StructureMapUtil.createMapToStructure(level, origin, candidate, maxDistanceRange);
            if (mapStack.isEmpty()) continue;
            ItemStack map = mapStack.get();
            if (random) {
                map.set(DataComponents.CUSTOM_NAME, Component.translatable("item.quest_api.structure_map",
                        TextFormatting.titleCaseWords(candidate.getPath())).withStyle(style -> style.withItalic(false)));
            }
            if (!player.getInventory().add(map)) {
                player.drop(map, false);
            }
            return;
        }
        QuestAPI.LOGGER.warn("[MapToStructureReward] None of {} found within {} blocks of {} - reward not granted",
                structureTag.map(t -> "#" + t.location()).orElse(candidates.toString()), maxDistanceRange, origin);
    }

    // tags are often sorted into folders (villager_quests:minecraft/cartographer/explorer_maps), only the name is shown
    private static String lastPathSegment(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    @Override
    public Component getDisplayText() {
        if (structureTag.isPresent()) {
            return Component.translatable("reward.quest_api.map_to_structure_tag",
                    TextFormatting.titleCaseWords(lastPathSegment(structureTag.get().location().getPath())));
        }
        if (structureIds.size() > 1) {
            List<String> names = structureIds.stream().limit(3)
                    .map(id -> TextFormatting.titleCaseWords(id.getPath())).toList();
            String joined = String.join(", ", names) + (structureIds.size() > 3 ? ", ..." : "");
            return Component.translatable("reward.quest_api.map_to_random_structure", joined);
        }
        return Component.translatable("reward.quest_api.map_to_structure", TextFormatting.titleCaseWords(structureId().getPath()));
    }

    @Override
    public Optional<ItemStack> getDisplayItem() {
        return Optional.of(new ItemStack(Items.MAP));
    }

    public static MapToStructureReward of(ResourceLocation structureId) {
        return new MapToStructureReward(structureId, StructureDistanceUtil.DEFAULT_MAX_DISTANCE, Optional.empty());
    }

    public static MapToStructureReward random(int maxDistanceRange, ResourceLocation... structureIds) {
        return new MapToStructureReward(List.of(structureIds), Optional.empty(), maxDistanceRange, Optional.empty());
    }

    public static MapToStructureReward ofTag(TagKey<Structure> tag, int maxDistanceRange) {
        return new MapToStructureReward(List.of(), Optional.of(tag), maxDistanceRange, Optional.empty());
    }
}
