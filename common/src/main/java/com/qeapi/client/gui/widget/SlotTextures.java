package com.qeapi.client.gui.widget;

import net.minecraft.client.gui.GuiGraphics;

import static com.qeapi.client.gui.widget.CommonGuiTextures.QUEST_SCREEN_SLOTS;

public final class SlotTextures {

    public enum State {
        NORMAL, HOVERED, SELECTED;

        public static State of(boolean selected, boolean hovered) {
            return selected ? SELECTED : hovered ? HOVERED : NORMAL;
        }
    }

    public static final int LARGE_SIZE = 26;
    public static final int LARGE_INSET = 5;
    public static final int SMALL_SIZE = 18;
    public static final int SMALL_INSET = 1;
    private static final int TEXTURE_WIDTH = 128;
    private static final int TEXTURE_HEIGHT = 64;

    private SlotTextures() {}

    public static void renderLarge(GuiGraphics graphics, int iconX, int iconY, State state) {
        graphics.blit(QUEST_SCREEN_SLOTS, iconX - LARGE_INSET, iconY - LARGE_INSET,
                state.ordinal() * LARGE_SIZE, 0, LARGE_SIZE, LARGE_SIZE, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    public static void renderSmall(GuiGraphics graphics, int iconX, int iconY, State state) {
        graphics.blit(QUEST_SCREEN_SLOTS, iconX - SMALL_INSET, iconY - SMALL_INSET,
                state.ordinal() * SMALL_SIZE, LARGE_SIZE, SMALL_SIZE, SMALL_SIZE, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    public static boolean overLarge(int iconX, int iconY, double mouseX, double mouseY) {
        return over(iconX - LARGE_INSET, iconY - LARGE_INSET, LARGE_SIZE, mouseX, mouseY);
    }

    public static boolean overSmall(int iconX, int iconY, double mouseX, double mouseY) {
        return over(iconX - SMALL_INSET, iconY - SMALL_INSET, SMALL_SIZE, mouseX, mouseY);
    }

    private static boolean over(int x, int y, int size, double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size;
    }
}
