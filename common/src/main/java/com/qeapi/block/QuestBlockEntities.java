package com.qeapi.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// Central registration point for block-quest registries. QUEST_BLOCK_ENTITY itself is built and
// registered per platform.
public final class QuestBlockEntities {

    private QuestBlockEntities() {}

    // BlockEntityType stores this Set by reference rather than defensively copying it, so it stays
    // live - QuestBlock's constructor adds itself here, meaning any third-party QuestBlock subclass
    // registered in another mod becomes a valid block for this shared type automatically.
    public static final Set<Block> VALID_BLOCKS = Collections.newSetFromMap(new ConcurrentHashMap<>());

    public static BlockEntityType<QuestBlockEntity> QUEST_BLOCK_ENTITY;
}
