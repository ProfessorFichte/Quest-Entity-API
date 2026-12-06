package com.qeapi.client;

import com.mrpg_lib.api.client.hub.HubEntry;
import com.mrpg_lib.api.client.hub.RpgHub;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class QuestHubEntry {

    public static final String NAME_KEY = "hub.quest_api.name";
    public static final String DESCRIPTION_KEY = "hub.quest_api.description";

    private QuestHubEntry() {}

    public static void register() {
        RpgHub.register(HubEntry.builder(QuestAPI.id("journal"))
                .name(Component.translatable(NAME_KEY))
                .description(Component.translatable(DESCRIPTION_KEY))
                .icon(() -> new ItemStack(Items.BOOK))
                .opener((minecraft, parent) -> QuestJournalClient.openFromHub(parent))
                .build());
    }
}
