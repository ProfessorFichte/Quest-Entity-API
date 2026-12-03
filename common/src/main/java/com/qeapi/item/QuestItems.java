package com.qeapi.item;

import com.qeapi.QuestAPI;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

// a quest item's actual identity is carried entirely by its CustomModelData, not by a separate registered Item per quest item
public final class QuestItems {

    private QuestItems() {}

    public static final ResourceLocation QUEST_ITEM_ID = QuestAPI.id("quest_item");
    public static Item QUEST_ITEM;

    // Created by the loader during registration, NeoForge refuses new items any earlier.
    public static Item createQuestItem() {
        QUEST_ITEM = new Item(new Item.Properties());
        return QUEST_ITEM;
    }

    // fallback model texture for a QuestItemDefinition that doesn't specify its own - see QuestItemModelProvider
    public static final ResourceLocation DEFAULT_TEXTURE = QuestAPI.id("item/quest_item_default");
}
