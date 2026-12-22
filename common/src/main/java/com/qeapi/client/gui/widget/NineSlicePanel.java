package com.qeapi.client.gui.widget;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public final class NineSlicePanel {

    public static final int CORNER = 8;
    private static final int TEXTURE_SIZE = 32;
    private static final int TILE = TEXTURE_SIZE - 2 * CORNER;
    private static final int FAR = TEXTURE_SIZE - CORNER;

    private NineSlicePanel() {}

    public static void render(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
        int right = x + width - CORNER;
        int bottom = y + height - CORNER;
        int innerX = x + CORNER;
        int innerY = y + CORNER;
        int innerWidth = width - 2 * CORNER;
        int innerHeight = height - 2 * CORNER;

        tile(graphics, texture, x, y, 0, 0, CORNER, CORNER);
        tile(graphics, texture, right, y, FAR, 0, CORNER, CORNER);
        tile(graphics, texture, x, bottom, 0, FAR, CORNER, CORNER);
        tile(graphics, texture, right, bottom, FAR, FAR, CORNER, CORNER);

        tile(graphics, texture, innerX, y, CORNER, 0, innerWidth, CORNER);
        tile(graphics, texture, innerX, bottom, CORNER, FAR, innerWidth, CORNER);
        tile(graphics, texture, x, innerY, 0, CORNER, CORNER, innerHeight);
        tile(graphics, texture, right, innerY, FAR, CORNER, CORNER, innerHeight);
        tile(graphics, texture, innerX, innerY, CORNER, CORNER, innerWidth, innerHeight);
    }

    private static void tile(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v,
                             int width, int height) {
        for (int offsetY = 0; offsetY < height; offsetY += TILE) {
            for (int offsetX = 0; offsetX < width; offsetX += TILE) {
                graphics.blit(texture, x + offsetX, y + offsetY, u, v,
                        Math.min(TILE, width - offsetX), Math.min(TILE, height - offsetY), TEXTURE_SIZE, TEXTURE_SIZE);
            }
        }
    }
}
