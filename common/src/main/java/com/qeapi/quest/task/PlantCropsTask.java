package com.qeapi.quest.task;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.quest.QuestProgress;
import com.qeapi.util.LocationMatchUtil;
import com.qeapi.util.TextMutator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.Optional;

public record PlantCropsTask(
        Optional<ResourceLocation> cropId,
        Optional<TagKey<Block>> cropTag,
        Optional<ResourceLocation> inBiome,
        Optional<TagKey<Biome>> inBiomeTag,
        int amount,
        TaskBase base
) implements QuestTask {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("plant_crops");
    public static final ResourceLocation DEFAULT_TEXTURE = ResourceLocation.withDefaultNamespace("textures/item/wheat_seeds.png");

    public static final MapCodec<PlantCropsTask> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.optionalFieldOf("crop_id").forGetter(PlantCropsTask::cropId),
                    TagKey.codec(Registries.BLOCK).optionalFieldOf("crop_tag").forGetter(PlantCropsTask::cropTag),
                    ResourceLocation.CODEC.optionalFieldOf("in_biome").forGetter(PlantCropsTask::inBiome),
                    TagKey.codec(Registries.BIOME).optionalFieldOf("in_biome_tag").forGetter(PlantCropsTask::inBiomeTag),
                    Codec.INT.optionalFieldOf("amount", 1).forGetter(PlantCropsTask::amount),
                    TaskBase.MAP_CODEC.forGetter(PlantCropsTask::base)
            ).apply(instance, PlantCropsTask::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public Optional<Integer> taskOrder() {
        return base.taskOrder();
    }

    @Override
    public Optional<String> choiceGroup() {
        return base.choiceGroup();
    }

    @Override
    public Optional<ResourceLocation> textureOverrideId() {
        return base.textureOverrideId();
    }

    @Override
    public Optional<ResourceLocation> getDisplayTexture() {
        return Optional.of(textureOverrideId().orElse(DEFAULT_TEXTURE));
    }

    @Override
    public Component getDisplayText(QuestProgress progress, int taskIndex) {
        return TextMutator.mutate(
                Component.translatable(getDefaultTranslationKey()),
                Map.of(
                        "plant_amount", String.valueOf(amount),
                        "current_planted", String.valueOf(Math.min(progress.getTaskProgress(taskIndex), amount)),
                        "crop_name", cropName()
                )
        );
    }

    private String cropName() {
        if (cropId.isPresent()) return BuiltInRegistries.BLOCK.get(cropId.get()).getName().getString();
        return cropTag.map(tag -> "#" + tag.location()).orElse("crops");
    }

    @Override
    public String getDefaultTranslationKey() {
        return "task.quest_api.plant_crops";
    }

    @Override
    public int getTargetAmount() {
        return amount;
    }

    public boolean matches(BlockState planted, ServerLevel level, BlockPos pos) {
        boolean typeMatches = cropId.isPresent()
                ? BuiltInRegistries.BLOCK.getKey(planted.getBlock()).equals(cropId.get())
                : planted.is(cropTag.orElse(BlockTags.CROPS));
        return typeMatches
                && (inBiome.isEmpty() || LocationMatchUtil.isInBiome(level, pos, inBiome.get()))
                && (inBiomeTag.isEmpty() || LocationMatchUtil.isInBiomeTag(level, pos, inBiomeTag.get()));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Optional<ResourceLocation> cropId = Optional.empty();
        private Optional<TagKey<Block>> cropTag = Optional.empty();
        private Optional<ResourceLocation> inBiome = Optional.empty();
        private Optional<TagKey<Biome>> inBiomeTag = Optional.empty();
        private int amount = 1;
        private Optional<Integer> taskOrder = Optional.empty();
        private Optional<String> choiceGroup = Optional.empty();
        private Optional<ResourceLocation> textureOverrideId = Optional.empty();

        public Builder cropId(ResourceLocation id) {
            this.cropId = Optional.of(id);
            return this;
        }

        public Builder crop(Block block) {
            return cropId(BuiltInRegistries.BLOCK.getKey(block));
        }

        public Builder cropTag(TagKey<Block> tag) {
            this.cropTag = Optional.of(tag);
            return this;
        }

        public Builder inBiome(ResourceLocation biome) {
            this.inBiome = Optional.of(biome);
            return this;
        }

        public Builder inBiomeTag(TagKey<Biome> biomeTag) {
            this.inBiomeTag = Optional.of(biomeTag);
            return this;
        }

        public Builder amount(int amount) {
            this.amount = amount;
            return this;
        }

        public Builder taskOrder(int order) {
            this.taskOrder = Optional.of(order);
            return this;
        }

        public Builder choiceGroup(String groupId) {
            this.choiceGroup = Optional.of(groupId);
            return this;
        }

        public Builder textureOverrideId(ResourceLocation id) {
            this.textureOverrideId = Optional.of(id);
            return this;
        }

        public PlantCropsTask build() {
            return new PlantCropsTask(cropId, cropTag, inBiome, inBiomeTag, amount,
                    new TaskBase(taskOrder, choiceGroup, textureOverrideId));
        }
    }
}
