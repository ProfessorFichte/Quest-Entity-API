package com.qeapi.quest.condition;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.util.FlexibleListCodec;
import com.qeapi.util.LocationMatchUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.stream.Stream;

/**
 * Backs no_block_place, no_block_break and no_container_open. Without ids and tags every block counts, for no_container_open
 * every block that stores items.
 */
public record NoBlockCondition(Action action, List<ResourceLocation> blockIds, List<TagKey<Block>> blockTags,
                               List<ResourceLocation> inStructures, ConditionSettings settings) implements QuestCondition {

    public enum Action { PLACE, BREAK, OPEN }

    public static final ResourceLocation PLACE_ID = QuestAPI.id("no_block_place");
    public static final ResourceLocation BREAK_ID = QuestAPI.id("no_block_break");
    public static final ResourceLocation OPEN_ID = QuestAPI.id("no_container_open");

    public static final MapCodec<NoBlockCondition> PLACE_CODEC = codec(Action.PLACE);
    public static final MapCodec<NoBlockCondition> BREAK_CODEC = codec(Action.BREAK);
    public static final MapCodec<NoBlockCondition> OPEN_CODEC = codec(Action.OPEN);

    private static MapCodec<NoBlockCondition> codec(Action action) {
        return RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("block_ids", List.of())
                                .forGetter(NoBlockCondition::blockIds),
                        FlexibleListCodec.listOrSingle(TagKey.codec(Registries.BLOCK)).optionalFieldOf("block_tags", List.of())
                                .forGetter(NoBlockCondition::blockTags),
                        FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("in_structures", List.of())
                                .forGetter(NoBlockCondition::inStructures),
                        ConditionSettings.MAP_CODEC.forGetter(NoBlockCondition::settings)
                ).apply(instance, (ids, tags, structures, settings) -> new NoBlockCondition(action, ids, tags, structures, settings))
        );
    }

    @Override
    public ResourceLocation getTypeId() {
        return switch (action) {
            case PLACE -> PLACE_ID;
            case BREAK -> BREAK_ID;
            case OPEN -> OPEN_ID;
        };
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new NoBlockCondition(action, blockIds, blockTags, inStructures, settings);
    }

    @Override
    public ConditionPreview getPreview() {
        return ConditionPreview.ofItems(ConditionPreview.resolve(BuiltInRegistries.BLOCK, blockIds, blockTags)
                .map(block -> block.value().asItem()).distinct().toList());
    }

    @Override
    public Component getDisplayText() {
        String key = "condition.quest_api." + getTypeId().getPath();
        Component text = blockIds.isEmpty() && blockTags.isEmpty() ? Component.translatable(key)
                : Component.translatable(key + ".list", ConditionNames.join(Stream.concat(
                        blockIds.stream().map(id -> BuiltInRegistries.BLOCK.get(id).getName()),
                        blockTags.stream().map(tag -> ConditionNames.tag("block", tag))).toList()));
        return inStructures.isEmpty() ? text : Component.translatable("condition.quest_api.inside", text, ConditionNames.join(
                inStructures.stream().map(id -> ConditionNames.translated("structure", id)).toList()));
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        if (action == Action.PLACE && event instanceof ConditionEvent.BlockPlaced placed) return matches(player, placed.state(), placed.pos()) ? 1 : 0;
        if (action == Action.BREAK && event instanceof ConditionEvent.BlockBroken broken) return matches(player, broken.state(), broken.pos()) ? 1 : 0;
        if (action == Action.OPEN && event instanceof ConditionEvent.BlockOpened opened) {
            boolean anyStorage = blockIds.isEmpty() && blockTags.isEmpty();
            return (!anyStorage || opened.storage()) && matches(player, opened.state(), opened.pos()) ? 1 : 0;
        }
        return 0;
    }

    private boolean matches(ServerPlayer player, BlockState state, BlockPos pos) {
        boolean blockMatches = blockIds.isEmpty() && blockTags.isEmpty()
                || blockIds.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock())) || blockTags.stream().anyMatch(state::is);
        return blockMatches && (inStructures.isEmpty()
                || inStructures.stream().anyMatch(id -> LocationMatchUtil.isInStructure(player.serverLevel(), pos, id)));
    }
}
