package com.qeapi.testing;

import com.qeapi.QuestAPI;
import com.qeapi.block.QuestBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

// Dev-only, never registered in a release build.
public class TestQuestBlock extends QuestBlock {

    public static final ResourceLocation ID = QuestAPI.id("test_quest_block");

    public static TestQuestBlock BLOCK;
    public static Item ITEM;

    public TestQuestBlock(Properties properties) {
        super(properties);
    }

    public static TestQuestBlock createBlock() {
        BLOCK = new TestQuestBlock(BlockBehaviour.Properties.of().strength(2.0f).sound(SoundType.METAL));
        return BLOCK;
    }

    public static Item createItem() {
        ITEM = new BlockItem(BLOCK, new Item.Properties());
        return ITEM;
    }
}
