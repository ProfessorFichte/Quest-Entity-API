package com.qeapi.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class QuestBlockEntities {

    private QuestBlockEntities() {}

    public static final Set<Block> VALID_BLOCKS = Collections.newSetFromMap(new ConcurrentHashMap<>());

    public static BlockEntityType<QuestBlockEntity> QUEST_BLOCK_ENTITY;

    // The type may copy the set it is given (Fabric does), so its isValid has to ask this directly.
    // Otherwise blocks registered after the type would crash when placed.
    public static boolean isValid(BlockState state) {
        return VALID_BLOCKS.contains(state.getBlock());
    }
}
