package com.qeapi.packs.rpgseriesquests;

import com.qeapi.item.QuestItems;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

// QuestItemModelProvider needs QuestItems.QUEST_ITEM. The real quest_api mod creates and registers it
// from its own entrypoint, but that mod isn't loaded here, so this has to do the same.
public class RpgSeriesQuestsInitializer implements ModInitializer {

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.ITEM, QuestItems.QUEST_ITEM_ID, QuestItems.createQuestItem());
    }
}
