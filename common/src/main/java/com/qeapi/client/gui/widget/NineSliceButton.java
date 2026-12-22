package com.qeapi.client.gui.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

import static com.qeapi.client.gui.widget.CommonGuiTextures.*;

public final class NineSliceButton {

    public enum State {
        NORMAL(BUTTON_NORMAL_V, 0xFFFFFF),
        ACTIVE(BUTTON_ACTIVE_V, 0xFFFFFF),
        PRESSED(BUTTON_PRESSED_V, 0xFFFFFF),
        DISABLED(BUTTON_DISABLED_V, 0xA0A0A0);

        private final int v;
        private final int textColor;

        State(int v, int textColor) {
            this.v = v;
            this.textColor = textColor;
        }

        public int textColor() {
            return textColor;
        }
    }

    public static final int HOVER_OVERLAY = 0x40FFFFFF;
    private static final int MAX_MIDDLE_PIECE = BUTTON_WIDTH - 2 * BUTTON_CORNER;

    private NineSliceButton() {}

    public static void render(GuiGraphics graphics, ResourceLocation atlas, int x, int y, int width, State state) {
        int corner = Math.min(BUTTON_CORNER, width / 2);
        graphics.blit(atlas, x, y, 0, state.v, corner, BUTTON_HEIGHT, ATLAS_SIZE, ATLAS_SIZE);
        int middleEnd = x + width - corner;
        for (int pieceX = x + corner; pieceX < middleEnd; pieceX += MAX_MIDDLE_PIECE) {
            int pieceWidth = Math.min(MAX_MIDDLE_PIECE, middleEnd - pieceX);
            graphics.blit(atlas, pieceX, y, BUTTON_CORNER, state.v, pieceWidth, BUTTON_HEIGHT, ATLAS_SIZE, ATLAS_SIZE);
        }
        graphics.blit(atlas, middleEnd, y, BUTTON_WIDTH - corner, state.v, corner, BUTTON_HEIGHT, ATLAS_SIZE, ATLAS_SIZE);
    }

    public static void renderLabel(GuiGraphics graphics, Font font, Component label, Optional<ResourceLocation> icon,
                                   int x, int y, int width, int color) {
        int iconWidth = icon.isPresent() ? 18 : 0;
        int maxTextWidth = Math.max(0, width - 8 - iconWidth);
        String text = label.getString();
        if (font.width(text) > maxTextWidth) {
            text = font.plainSubstrByWidth(text, Math.max(0, maxTextWidth - font.width(MarqueeText.ELLIPSIS))) + MarqueeText.ELLIPSIS;
        }
        int contentWidth = iconWidth + font.width(text);
        int startX = x + (width - contentWidth) / 2;
        icon.ifPresent(texture -> graphics.blit(texture, startX, y + 1, 0, 0, 16, 16, 16, 16));
        graphics.drawString(font, text, startX + iconWidth, y + (BUTTON_HEIGHT - 8) / 2, color, false);
    }

    public static boolean draw(GuiGraphics graphics, Font font, ResourceLocation atlas, int x, int y, int width,
                               Component label, Optional<ResourceLocation> icon, boolean enabled, boolean active,
                               int mouseX, int mouseY) {
        boolean hovered = contains(x, y, width, mouseX, mouseY);
        State state = stateFor(enabled, active, hovered);
        render(graphics, atlas, x, y, width, state);
        if (hovered && enabled) {
            graphics.fill(x + 1, y + 1, x + width - 1, y + BUTTON_HEIGHT - 1, HOVER_OVERLAY);
        }
        if (label != null) {
            renderLabel(graphics, font, label, icon, x, y, width, state.textColor());
        } else {
            icon.ifPresent(texture -> graphics.blit(texture, x + (width - 16) / 2, y + 1, 0, 0, 16, 16, 16, 16));
        }
        return hovered;
    }

    public static State stateFor(boolean enabled, boolean active, boolean hovered) {
        if (!enabled) return State.DISABLED;
        if (hovered && isLeftMouseDown()) return State.PRESSED;
        return active ? State.ACTIVE : State.NORMAL;
    }

    public static boolean contains(int x, int y, int width, double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + BUTTON_HEIGHT;
    }

    private static boolean isLeftMouseDown() {
        return GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }
}
