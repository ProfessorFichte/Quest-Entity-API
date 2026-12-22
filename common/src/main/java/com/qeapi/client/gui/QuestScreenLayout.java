package com.qeapi.client.gui;

import com.qeapi.QuestAPI;
import com.qeapi.quest.Quest;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class QuestScreenLayout {

    private QuestScreenLayout() {}

    static final int TEXTURE_SIZE = 256;

    static final ResourceLocation QUEST_LIST_TEXTURE = QuestAPI.id("textures/gui/quest_screen/list.png");
    static final ResourceLocation QUEST_DIALOGUE_TEXTURE = QuestAPI.id("textures/gui/quest_screen/dialogue.png");
    static final int QUEST_LIST_WIDTH = 192;
    static final int QUEST_LIST_HEIGHT = 224;
    static final int QUEST_DIALOGUE_WIDTH = 228;
    static final int QUEST_DIALOGUE_HEIGHT = 224;

    static final int FILTER_BUTTON_X = 7;
    static final int FILTER_BUTTON_Y = 7;
    static final int FILTER_BUTTON_WIDTH = 42;
    static final int FILTER_PANEL_X = FILTER_BUTTON_X;
    static final int FILTER_PANEL_Y = FILTER_BUTTON_Y + 20;

    static final int SEARCH_X = 15;
    static final int SEARCH_Y = 30;
    static final int SEARCH_WIDTH = 146;
    static final int SEARCH_HEIGHT = 11;

    static final int LIST_X = 15;
    static final int LIST_Y = 51;
    static final int LIST_WIDTH = 152;
    static final int LIST_SCROLLBAR_X = 169;
    static final int LIST_SCROLLBAR_Y = 51;
    static final int LIST_SCROLLBAR_HEIGHT = 140;

    static final int BACK_BUTTON_X = 7;
    static final int BACK_BUTTON_Y = 7;
    static final int BACK_BUTTON_WIDTH = 67;

    static final int TITLE_X = 15;
    static final int TITLE_Y = 30;
    static final int TITLE_WIDTH = 198;
    static final int TITLE_HEIGHT = 11;

    static final int DIALOGUE_SCROLLBAR_X = 208;
    static final int DIALOGUE_SCROLLBAR_Y = 51;
    static final int DIALOGUE_SCROLLBAR_HEIGHT = 79;
    static final int DIALOGUE_CONTENT_X = 15;
    static final int DIALOGUE_CONTENT_Y = 51;
    static final int DIALOGUE_CONTENT_WIDTH = 190;
    static final int DIALOGUE_CONTENT_HEIGHT = 79;
    static final int DIALOGUE_REWARDS_X = 15;
    static final int DIALOGUE_REWARDS_Y = 152;
    static final int REWARDS_LABEL_X = DIALOGUE_REWARDS_X + 3;
    static final int REWARDS_LABEL_Y = 142;
    static final int DIALOGUE_REWARDS_WIDTH = 198;

    static final int BAR_X = 7;
    static final int BAR_Y = 184;
    static final int BAR_WIDTH = 214;

    static final int TRADE_TAB_X = 100;
    static final int TRADE_TAB_Y = -6;

    static void renderRewardsLabel(GuiGraphics graphics, Font font, int guiLeft, int guiTop, Quest quest) {
        if (quest.rewards().isEmpty() && quest.rewardChoicePools().isEmpty()) return;
        graphics.drawString(font, Component.translatable("gui.quest_api.rewards"),
                guiLeft + REWARDS_LABEL_X, guiTop + REWARDS_LABEL_Y, 0x000000, false);
    }
}
