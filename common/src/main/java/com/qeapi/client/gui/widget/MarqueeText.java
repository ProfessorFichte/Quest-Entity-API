package com.qeapi.client.gui.widget;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.Objects;

public final class MarqueeText {

    public static final String ELLIPSIS = "\u2026";

    private static final long SCROLL_STEP_MS = 150;
    private static final long SCROLL_PAUSE_MS = 2000;

    private MarqueeText() {}

    public static final class Hover {
        private Object key;
        private long startMs;

        public long since(Object hoveredKey) {
            if (!Objects.equals(hoveredKey, key)) {
                key = hoveredKey;
                startMs = System.currentTimeMillis();
            }
            return startMs;
        }
    }

    public static int computeOffset(long elapsedMs, int maxScrollOffset) {
        if (maxScrollOffset <= 0) return 0;
        long scrollDurationMs = maxScrollOffset * SCROLL_STEP_MS;
        long cycleMs = scrollDurationMs + SCROLL_PAUSE_MS + scrollDurationMs + SCROLL_PAUSE_MS;
        long t = elapsedMs % cycleMs;

        if (t < scrollDurationMs) return (int) (t / SCROLL_STEP_MS);
        t -= scrollDurationMs;
        if (t < SCROLL_PAUSE_MS) return maxScrollOffset;
        t -= SCROLL_PAUSE_MS;
        if (t < scrollDurationMs) return (int) (maxScrollOffset - t / SCROLL_STEP_MS);
        return 0;
    }

    public static void render(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color,
                              boolean shadow, boolean hovered, long hoverStartMs) {
        int textWidth = font.width(text);
        if (textWidth <= width) {
            graphics.drawString(font, text, x, y, color, shadow);
            return;
        }
        if (hovered) {
            int offset = computeOffset(System.currentTimeMillis() - hoverStartMs, textWidth - width + 4);
            graphics.enableScissor(x, y - 1, x + width, y + font.lineHeight + 1);
            graphics.drawString(font, text, x - offset, y, color, shadow);
            graphics.disableScissor();
            return;
        }
        int ellipsisWidth = font.width(ELLIPSIS);
        FormattedCharSequence trimmed = net.minecraft.locale.Language.getInstance().getVisualOrder(
                font.substrByWidth(text, Math.max(0, width - ellipsisWidth)));
        graphics.drawString(font, trimmed, x, y, color, shadow);
        graphics.drawString(font, ELLIPSIS, x + font.width(trimmed), y, color, shadow);
    }
}
