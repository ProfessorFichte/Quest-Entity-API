package com.qeapi.client.gui.widget;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import static com.qeapi.client.gui.widget.CommonGuiTextures.*;

public final class Scrollbar {

    public static final int WIDTH = SCROLLER_WIDTH;

    private final ResourceLocation atlas;
    private int x;
    private int y;
    private int height;
    private int value;
    private int max;
    private boolean dragging;
    private double grabOffset;

    public Scrollbar(ResourceLocation atlas) {
        this.atlas = atlas;
    }

    public void setBounds(int x, int y, int height) {
        this.x = x;
        this.y = y;
        this.height = height;
    }

    public void setMax(int max) {
        this.max = Math.max(0, max);
        this.value = clamp(value);
    }

    public int max() {
        return max;
    }

    public int value() {
        return value;
    }

    public void setValue(int value) {
        this.value = clamp(value);
    }

    public boolean isDragging() {
        return dragging;
    }

    public void render(GuiGraphics graphics) {
        int trackX = x + (WIDTH - TRACK_WIDTH) / 2;
        int middleSource = TRACK_HEIGHT - 2 * TRACK_CAP;
        graphics.blit(atlas, trackX, y, TRACK_U, TRACK_V, TRACK_WIDTH, TRACK_CAP, ATLAS_SIZE, ATLAS_SIZE);
        int middleEnd = y + height - TRACK_CAP;
        for (int pieceY = y + TRACK_CAP; pieceY < middleEnd; pieceY += middleSource) {
            int pieceHeight = Math.min(middleSource, middleEnd - pieceY);
            graphics.blit(atlas, trackX, pieceY, TRACK_U, TRACK_V + TRACK_CAP, TRACK_WIDTH, pieceHeight, ATLAS_SIZE, ATLAS_SIZE);
        }
        graphics.blit(atlas, trackX, middleEnd, TRACK_U, TRACK_V + TRACK_HEIGHT - TRACK_CAP, TRACK_WIDTH, TRACK_CAP, ATLAS_SIZE, ATLAS_SIZE);

        int u = max > 0 ? SCROLLER_U : SCROLLER_DISABLED_U;
        graphics.blit(atlas, x, thumbY(), u, SCROLLER_V, SCROLLER_WIDTH, SCROLLER_HEIGHT, ATLAS_SIZE, ATLAS_SIZE);
    }

    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + height;
    }

    public boolean clicked(double mouseX, double mouseY) {
        if (!contains(mouseX, mouseY)) return false;
        if (max <= 0) return true;
        int thumbY = thumbY();
        grabOffset = mouseY >= thumbY && mouseY < thumbY + SCROLLER_HEIGHT ? mouseY - thumbY : SCROLLER_HEIGHT / 2.0;
        dragging = true;
        dragged(mouseY);
        return true;
    }

    public boolean dragged(double mouseY) {
        if (!dragging) return false;
        int travel = height - SCROLLER_HEIGHT;
        if (travel > 0) {
            double percent = (mouseY - grabOffset - y) / travel;
            value = clamp((int) Math.round(percent * max));
        }
        return true;
    }

    public void released() {
        dragging = false;
    }

    public void scrolled(double delta, int step) {
        value = clamp(value - (int) Math.signum(delta) * step);
    }

    private int thumbY() {
        if (max <= 0) return y;
        return y + Math.round((float) value / max * (height - SCROLLER_HEIGHT));
    }

    private int clamp(int v) {
        return Math.max(0, Math.min(v, max));
    }
}
