package com.qeapi.item;

import com.qeapi.QuestAPI;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

public final class QuestItems {

    private QuestItems() {}

    public static final ResourceLocation QUEST_ITEM_ID = QuestAPI.id("quest_item");
    public static Item QUEST_ITEM;

    // Created by the loader during registration, NeoForge refuses new items any earlier.
    public static Item createQuestItem() {
        QUEST_ITEM = new Item(new Item.Properties());
        return QUEST_ITEM;
    }

    public static final ResourceLocation DEFAULT_TEXTURE = QuestAPI.id("item/quest_item_default");
}
