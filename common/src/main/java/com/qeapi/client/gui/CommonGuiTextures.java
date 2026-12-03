package com.qeapi.client.gui;

import com.qeapi.QuestAPI;
import net.minecraft.resources.ResourceLocation;

// Shared texture pieces reused across multiple GUI screens, so each screen doesn't need its own copy.
public final class CommonGuiTextures {

    private CommonGuiTextures() {}

    public static final ResourceLocation SCROLLER = QuestAPI.id("textures/gui/scroller.png");
    public static final int SCROLLER_ATLAS_SIZE = 16;
    public static final int SCROLLER_U = 2;
    public static final int SCROLLER_V = 0;
    public static final int SCROLLER_WIDTH = 12;
    public static final int SCROLLER_HEIGHT = 15;
}
