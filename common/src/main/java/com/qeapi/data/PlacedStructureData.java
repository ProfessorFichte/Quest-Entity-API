package com.qeapi.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// structures placed by find_structure's place_structure, kept per dimension so a repeatable quest or a second player reuses one instead of placing another
public class PlacedStructureData extends SavedData {

    private static final String DATA_NAME = QuestAPI.MOD_ID + "_placed_structures";

    public record Placed(ResourceLocation structureId, BlockPos min, BlockPos max) {
        public static final Codec<Placed> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        ResourceLocation.CODEC.fieldOf("structure_id").forGetter(Placed::structureId),
                        BlockPos.CODEC.fieldOf("min").forGetter(Placed::min),
                        BlockPos.CODEC.fieldOf("max").forGetter(Placed::max)
                ).apply(instance, Placed::new)
        );

        public BlockPos center() {
            return new BlockPos((min.getX() + max.getX()) / 2, (min.getY() + max.getY()) / 2, (min.getZ() + max.getZ()) / 2);
        }

        public boolean contains(BlockPos pos, int margin) {
            return pos.getX() >= min.getX() - margin && pos.getX() <= max.getX() + margin
                    && pos.getY() >= min.getY() - margin && pos.getY() <= max.getY() + margin
                    && pos.getZ() >= min.getZ() - margin && pos.getZ() <= max.getZ() + margin;
        }
    }

    private static final Codec<List<Placed>> LIST_CODEC = Placed.CODEC.listOf();

    private final List<Placed> placed = new ArrayList<>();

    public static PlacedStructureData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(PlacedStructureData::new, PlacedStructureData::load, null),
                DATA_NAME
        );
    }

    public void add(Placed entry) {
        placed.add(entry);
        setDirty();
    }

    public Optional<Placed> nearest(ResourceLocation structureId, BlockPos origin, int range) {
        Placed nearest = null;
        double nearestDistSq = (double) range * range;
        for (Placed entry : placed) {
            if (!entry.structureId().equals(structureId)) continue;
            BlockPos center = entry.center();
            double dx = center.getX() - origin.getX();
            double dz = center.getZ() - origin.getZ();
            double distSq = dx * dx + dz * dz;
            if (distSq <= nearestDistSq) {
                nearestDistSq = distSq;
                nearest = entry;
            }
        }
        return Optional.ofNullable(nearest);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        LIST_CODEC.encodeStart(NbtOps.INSTANCE, placed)
                .resultOrPartial(error -> QuestAPI.LOGGER.error("[PlacedStructureData] Failed to encode: {}", error))
                .ifPresent(encoded -> tag.put("placed", encoded));
        return tag;
    }

    private static PlacedStructureData load(CompoundTag tag, HolderLookup.Provider registries) {
        PlacedStructureData data = new PlacedStructureData();
        if (tag.contains("placed")) {
            LIST_CODEC.parse(NbtOps.INSTANCE, tag.get("placed"))
                    .resultOrPartial(error -> QuestAPI.LOGGER.error("[PlacedStructureData] Failed to load: {}", error))
                    .ifPresent(data.placed::addAll);
        }
        return data;
    }
}
