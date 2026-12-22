package com.qeapi.client.gui.widget;

import com.qeapi.QuestAPI;
import net.minecraft.resources.ResourceLocation;

public final class CommonGuiTextures {

    private CommonGuiTextures() {}

    public static final ResourceLocation QUEST_SCREEN_WIDGETS = QuestAPI.id("textures/gui/quest_screen/buttons_scroller.png");
    public static final ResourceLocation JOURNAL_WIDGETS = QuestAPI.id("textures/gui/journal/buttons_scroller.png");
    public static final ResourceLocation QUEST_SCREEN_PANEL = QuestAPI.id("textures/gui/quest_screen/panel.png");
    public static final ResourceLocation JOURNAL_PANEL = QuestAPI.id("textures/gui/journal/panel.png");
    public static final ResourceLocation QUEST_SCREEN_SLOTS = QuestAPI.id("textures/gui/quest_screen/slots.png");
    public static final ResourceLocation QUEST_SCREEN_TABS = QuestAPI.id("textures/gui/quest_screen/tabs.png");
    public static final ResourceLocation TRADE_SCREEN_TABS = QuestAPI.id("textures/gui/trade_screen/tabs.png");
    public static final int ATLAS_SIZE = 256;

    public static final int BUTTON_WIDTH = 84;
    public static final int BUTTON_HEIGHT = 18;
    public static final int BUTTON_CORNER = 6;
    public static final int BUTTON_NORMAL_V = 0;
    public static final int BUTTON_ACTIVE_V = 18;
    public static final int BUTTON_PRESSED_V = 36;
    public static final int BUTTON_DISABLED_V = 54;

    public static final int TRACK_U = 20;
    public static final int TRACK_V = 73;
    public static final int TRACK_WIDTH = 6;
    public static final int TRACK_HEIGHT = 48;
    public static final int TRACK_CAP = 2;

    public static final int SCROLLER_U = 0;
    public static final int SCROLLER_DISABLED_U = 10;
    public static final int SCROLLER_V = 73;
    public static final int SCROLLER_WIDTH = 8;
    public static final int SCROLLER_HEIGHT = 13;
}
