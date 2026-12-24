package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.util.FlexibleListCodec;
import com.qeapi.util.LocationMatchUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The player may take their time to get there, leaving counts after entering once. All fields that are set have to match. */
public record StayInAreaCondition(List<ResourceLocation> structures, List<ResourceLocation> biomes, List<ResourceLocation> dimensions,
                                  Optional<Integer> radius, int graceSeconds, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("stay_in_area");

    private static final int STRUCTURE_MARGIN = 8;

    public static final MapCodec<StayInAreaCondition> CODEC = RecordCodecBuilder.<StayInAreaCondition>mapCodec(instance ->
            instance.group(
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("in_structures", List.of())
                            .forGetter(StayInAreaCondition::structures),
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("in_biomes", List.of())
                            .forGetter(StayInAreaCondition::biomes),
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("in_dimensions", List.of())
                            .forGetter(StayInAreaCondition::dimensions),
                    Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("radius").forGetter(StayInAreaCondition::radius),
                    GracePeriod.field(5).forGetter(StayInAreaCondition::graceSeconds),
                    ConditionSettings.MAP_CODEC.forGetter(StayInAreaCondition::settings)
            ).apply(instance, StayInAreaCondition::new)
    ).validate(area -> area.structures.isEmpty() && area.biomes.isEmpty() && area.dimensions.isEmpty() && area.radius.isEmpty()
            ? DataResult.error(() -> "stay_in_area needs in_structures, in_biomes, in_dimensions or radius") : DataResult.success(area));

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new StayInAreaCondition(structures, biomes, dimensions, radius, graceSeconds, settings);
    }

    @Override
    public Component getDisplayText() {
        List<Component> names = new ArrayList<>();
        structures.forEach(id -> names.add(ConditionNames.translated("structure", id)));
        biomes.forEach(id -> names.add(ConditionNames.translated("biome", id)));
        dimensions.forEach(id -> names.add(ConditionNames.translated("dimension", id)));
        if (radius.isEmpty()) return Component.translatable("condition.quest_api.stay_in_area", ConditionNames.join(names));
        return names.isEmpty() ? Component.translatable("condition.quest_api.stay_in_area.radius", radius.get())
                : Component.translatable("condition.quest_api.stay_in_area.both", ConditionNames.join(names), radius.get());
    }

    @Override
    public float update(ConditionContext context, ConditionEvent event, float total) {
        return event instanceof ConditionEvent.Second
                ? GracePeriod.nextOnceKept(context.player(), this, total, isInside(context), graceSeconds) : total;
    }

    @Override
    public float limit(Player player) {
        return graceSeconds;
    }

    private boolean isInside(ConditionContext context) {
        ServerLevel level = context.player().serverLevel();
        BlockPos pos = context.player().blockPosition();
        if (!dimensions.isEmpty() && !dimensions.contains(level.dimension().location())) return false;
        if (!biomes.isEmpty() && biomes.stream().noneMatch(id -> LocationMatchUtil.isInBiome(level, pos, id))) return false;
        if (!structures.isEmpty() && !isInStructure(level, pos)) return false;
        return radius.isEmpty() || QuestEntityAccess.getPlayerData(context.player()).getEntityLocation(context.giverUuid())
                .filter(giver -> giver.dimension().equals(level.dimension().location()) && giver.pos().closerThan(pos, radius.get()))
                .isPresent();
    }

    // The whole bounding box counts, not only the pieces, so the streets of a village belong to it.
    private boolean isInStructure(ServerLevel level, BlockPos pos) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        return level.structureManager().startsForStructure(new ChunkPos(pos), structure -> structures.contains(registry.getKey(structure)))
                .stream().anyMatch(start -> start.getBoundingBox().inflatedBy(STRUCTURE_MARGIN).isInside(pos));
    }
}
