package com.qeapi.client.gui.widget;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public final class QuestListView {

    public interface TooltipSink {
        void add(int x, int y, int width, int height, List<Component> tooltip);
    }

    public record Row(Component name, NineSliceButton.State state, Optional<ResourceLocation> icon,
                      List<Component> iconTooltip) {}

    public static final int ROW_HEIGHT = CommonGuiTextures.BUTTON_HEIGHT;
    public static final int ROW_GAP = 2;
    public static final int VISIBLE_ROWS = 7;
    private static final int ICON_X = 5;
    private static final int TEXT_X = ICON_X + 19;

    private final ResourceLocation atlas;
    private final Scrollbar scrollbar;
    private final MarqueeText.Hover hover = new MarqueeText.Hover();
    private List<Row> rows = List.of();
    private int x;
    private int y;
    private int width;

    public QuestListView(ResourceLocation atlas) {
        this.atlas = atlas;
        this.scrollbar = new Scrollbar(atlas);
    }

    public void setBounds(int x, int y, int width, int scrollbarX, int scrollbarY, int scrollbarHeight) {
        this.x = x;
        this.y = y;
        this.width = width;
        scrollbar.setBounds(scrollbarX, scrollbarY, scrollbarHeight);
    }

    public void setRows(List<Row> rows) {
        this.rows = rows;
        scrollbar.setMax(rows.size() - VISIBLE_ROWS);
    }

    public int scrollOffset() {
        return scrollbar.value();
    }

    public void setScrollOffset(int offset) {
        scrollbar.setValue(offset);
    }

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, TooltipSink tooltips) {
        int hoveredIndex = rowAt(mouseX, mouseY);
        long hoverStart = hover.since(hoveredIndex);

        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int index = scrollbar.value() + i;
            if (index >= rows.size()) break;
            Row row = rows.get(index);
            int rowY = rowY(i);
            boolean hovered = index == hoveredIndex;

            NineSliceButton.State state = row.state() == NineSliceButton.State.DISABLED
                    ? row.state() : NineSliceButton.stateFor(true, row.state() == NineSliceButton.State.ACTIVE, hovered);
            NineSliceButton.render(graphics, atlas, x, rowY, width, state);
            if (hovered) {
                graphics.fill(x + 1, rowY + 1, x + width - 1, rowY + ROW_HEIGHT - 1, NineSliceButton.HOVER_OVERLAY);
            }

            if (row.icon().isPresent()) {
                graphics.blit(row.icon().get(), x + ICON_X, rowY + 1, 0, 0, 16, 16, 16, 16);
                if (!row.iconTooltip().isEmpty()) {
                    tooltips.add(x + ICON_X, rowY + 1, 16, 16, row.iconTooltip());
                }
            }

            int textX = x + TEXT_X;
            MarqueeText.render(graphics, font, row.name(), textX, rowY + (ROW_HEIGHT - 8) / 2, x + width - 4 - textX,
                    row.state().textColor(), false, hovered, hoverStart);
        }

        scrollbar.render(graphics);
    }

    public int rowAt(double mouseX, double mouseY) {
        if (mouseX < x || mouseX >= x + width) return -1;
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int index = scrollbar.value() + i;
            if (index >= rows.size()) break;
            int rowY = rowY(i);
            if (mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) return index;
        }
        return -1;
    }

    public boolean scrollbarClicked(double mouseX, double mouseY) {
        return scrollbar.clicked(mouseX, mouseY);
    }

    public boolean dragged(double mouseY) {
        return scrollbar.dragged(mouseY);
    }

    public void released() {
        scrollbar.released();
    }

    public boolean scrolled(double mouseX, double mouseY, double delta) {
        boolean overList = mouseX >= x && mouseX < x + width
                && mouseY >= y && mouseY < y + VISIBLE_ROWS * (ROW_HEIGHT + ROW_GAP);
        if (!overList && !scrollbar.contains(mouseX, mouseY)) return false;
        scrollbar.scrolled(delta, 1);
        return true;
    }

    private int rowY(int visibleIndex) {
        return y + visibleIndex * (ROW_HEIGHT + ROW_GAP);
    }
}
