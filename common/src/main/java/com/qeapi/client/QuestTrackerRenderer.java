package com.qeapi.client;

import com.mrpg_lib.api.client.hud.RpgHud;
import com.mrpg_lib.api.client.hud.TrackerRenderer;
import com.mrpg_lib.api.hud.Tracker;
import com.mrpg_lib.api.hud.TrackerLine;
import com.qeapi.QuestAPI;
import com.qeapi.client.gui.widget.MarqueeText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class QuestTrackerRenderer implements TrackerRenderer {
    private static final ResourceLocation TEXTURE = QuestAPI.id("textures/gui/tracker/quest.png");
    private static final int MAX_ROWS = 3;

    private static final int PANEL_X = 23;
    private static final int PANEL_WIDTH = 135;
    private static final int HEADER_HEIGHT = 20;
    private static final int BODY_TILE_HEIGHT = 30;
    private static final int BODY_GAP = 2;
    private static final int ROW_HEIGHT = 10;
    private static final int FOOTER_V = 56;
    private static final int FOOTER_HEIGHT = 17;

    private static final int FRAME_U = 136;
    private static final int FRAME_SIZE = 24;
    private static final int FRAME_INSET = 4;
    private static final int RIBBON_X = 8;
    private static final int RIBBON_U = 144;
    private static final int RIBBON_V = 24;
    private static final int RIBBON_WIDTH = 8;
    private static final int RIBBON_HEIGHT = 9;
    private static final int BULLET_U = 161;
    private static final int BULLET_SIZE = 7;

    private static final int BAR_X = 10;
    private static final int BAR_Y = 3;
    private static final int BAR_WIDTH = 61;
    private static final int BAR_HEIGHT = 5;
    private static final int BAR_EMPTY_V = 74;
    private static final int BAR_FULL_V = 80;
    private static final int HIDDEN_COUNT_X = BAR_X + BAR_WIDTH + 5;

    private static final int BOX_U = 104;
    private static final int BOX_RIGHT = 131;
    private static final int BOX_HEIGHT = 13;
    private static final int BOX_BORDER = 3;
    private static final int BOX_TILE_WIDTH = 20;

    private static final int TEXT_LEFT = 6;
    private static final int TEXT_RIGHT = 129;
    private static final int ROW_TEXT_X = 16;
    private static final int VALUE_GAP = 4;

    private static final int TITLE_COLOR = 0xFFF3DC;
    private static final int TEXT_COLOR = 0x3A2314;
    private static final int MUTED_COLOR = 0x8A6A4A;
    private static final int READY_COLOR = 0x2F7A2F;

    @Override
    public int width(Tracker tracker, Font font) {
        return PANEL_X + PANEL_WIDTH;
    }

    @Override
    public int height(Tracker tracker, int maxLines) {
        return HEADER_HEIGHT + bodyHeight(rows(tracker, maxLines)) + FOOTER_HEIGHT;
    }

    private static int rows(Tracker tracker, int maxLines) {
        return Math.min(tracker.lines().size(), Math.min(maxLines, MAX_ROWS));
    }

    private static int bodyHeight(int rows) {
        return rows * ROW_HEIGHT + BODY_GAP;
    }

    @Override
    public void render(GuiGraphics graphics, Font font, Tracker tracker, int x, int y, int maxLines) {
        QuestTrackerClient.View view = QuestTrackerClient.view();
        int rows = rows(tracker, maxLines);
        int panelX = x + PANEL_X;
        int footerY = y + HEADER_HEIGHT + bodyHeight(rows);

        graphics.blit(TEXTURE, panelX, y, 0, 0, PANEL_WIDTH, HEADER_HEIGHT);
        for (int bodyY = y + HEADER_HEIGHT; bodyY < footerY; bodyY += BODY_TILE_HEIGHT) {
            graphics.blit(TEXTURE, panelX, bodyY, 0, HEADER_HEIGHT, PANEL_WIDTH, Math.min(BODY_TILE_HEIGHT, footerY - bodyY));
        }
        graphics.blit(TEXTURE, panelX, footerY, 0, FOOTER_V, PANEL_WIDTH, FOOTER_HEIGHT);

        drawScrolling(graphics, font, tracker.title(), panelX + TEXT_LEFT, y + 4, TEXT_RIGHT - TEXT_LEFT, TITLE_COLOR, true);
        for (int i = 0; i < rows; i++) {
            drawRow(graphics, font, tracker.lines().get(i), panelX, y + HEADER_HEIGHT + i * ROW_HEIGHT,
                    view.ready() ? READY_COLOR : TEXT_COLOR);
        }
        drawFooter(graphics, font, view, tracker.lines().size() - rows, panelX, footerY);

        if (view.ready()) {
            graphics.blit(TEXTURE, x + RIBBON_X, y + FRAME_SIZE, RIBBON_U, RIBBON_V, RIBBON_WIDTH, RIBBON_HEIGHT);
        }
        graphics.blit(TEXTURE, x, y, FRAME_U, 0, FRAME_SIZE, FRAME_SIZE);
        RpgHud.drawIcon(graphics, view.icon(), x + FRAME_INSET, y + FRAME_INSET);
    }

    private static void drawRow(GuiGraphics graphics, Font font, TrackerLine line, int panelX, int y, int color) {
        graphics.blit(TEXTURE, panelX + TEXT_LEFT, y, BULLET_U, 0, BULLET_SIZE, BULLET_SIZE);
        int textRight = TEXT_RIGHT;
        if (line.value() != null) {
            int valueX = TEXT_RIGHT - font.width(line.value());
            graphics.drawString(font, line.value(), panelX + valueX, y, color, false);
            textRight = valueX - VALUE_GAP;
        }
        drawScrolling(graphics, font, line.text(), panelX + ROW_TEXT_X, y, textRight - ROW_TEXT_X, color, false);
    }

    private static void drawFooter(GuiGraphics graphics, Font font, QuestTrackerClient.View view, int hidden, int panelX, int y) {
        int counterWidth = font.width(view.counter());
        int boxWidth = Math.max(BOX_RIGHT - BOX_U, counterWidth + 7);
        int boxX = BOX_RIGHT - boxWidth;
        if (boxX < BOX_U) {
            graphics.blit(TEXTURE, panelX + boxX, y, BOX_U, FOOTER_V, BOX_BORDER, BOX_HEIGHT);
            for (int tileX = boxX + BOX_BORDER; tileX < BOX_RIGHT; tileX += BOX_TILE_WIDTH) {
                graphics.blit(TEXTURE, panelX + tileX, y, BOX_U + BOX_BORDER, FOOTER_V,
                        Math.min(BOX_TILE_WIDTH, BOX_RIGHT - tileX), BOX_HEIGHT);
            }
        }
        graphics.drawString(font, view.counter(), panelX + boxX + (boxWidth - counterWidth) / 2 + 1, y + 3, TEXT_COLOR, false);

        graphics.blit(TEXTURE, panelX + BAR_X, y + BAR_Y, 0, BAR_EMPTY_V, BAR_WIDTH, BAR_HEIGHT);
        int filled = view.progress() >= 1 ? BAR_WIDTH : view.progress() <= 0 ? 0
                : 1 + Mth.ceil((BAR_WIDTH - 2) * view.progress());
        if (filled > 0) {
            graphics.blit(TEXTURE, panelX + BAR_X, y + BAR_Y, 0, BAR_FULL_V, filled, BAR_HEIGHT);
        }
        if (hidden > 0) {
            graphics.drawString(font, "+" + hidden, panelX + HIDDEN_COUNT_X, y + 2, MUTED_COLOR, false);
        }
    }

    private static void drawScrolling(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color,
                                      boolean shadow) {
        int overflow = font.width(text) - width;
        if (overflow <= 0) {
            graphics.drawString(font, text, x, y, color, shadow);
            return;
        }
        // Scissor ignores the pose, but the panel is moved and scaled by it.
        Matrix4f pose = graphics.pose().last().pose();
        Vector3f min = pose.transformPosition(x, y - 1, 0, new Vector3f());
        Vector3f max = pose.transformPosition(x + width, y + font.lineHeight, 0, new Vector3f());
        graphics.enableScissor(Mth.floor(min.x), Mth.floor(min.y), Mth.ceil(max.x), Mth.ceil(max.y));
        int offset = MarqueeText.computeOffset(System.currentTimeMillis(), overflow + 1);
        graphics.drawString(font, text, x - offset, y, color, shadow);
        graphics.disableScissor();
    }
}
