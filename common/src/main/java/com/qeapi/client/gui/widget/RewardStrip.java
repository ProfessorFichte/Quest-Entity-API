package com.qeapi.client.gui.widget;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class RewardStrip {

    public interface IconPainter {
        void paint(GuiGraphics graphics, int x, int y);
    }

    public interface HoverRegistrar {
        void register(int iconX, int iconY);
    }

    public record Cell(int id, IconPainter painter, HoverRegistrar hover, boolean framed, boolean selected) {}

    public record Group(Component label, int labelColor, List<Cell> options) {}

    public static final int NONE = -1;
    public static final int CONSUMED = -2;

    private static final int HEIGHT = 26;
    private static final int FIXED_STEP = 18;
    private static final int FRAMED_STEP = SlotTextures.LARGE_SIZE;
    private static final int FRAME_INSET = SlotTextures.LARGE_INSET;
    private static final int ARROW_WIDTH = 8;
    private static final int SEPARATOR_WIDTH = 5;
    private static final int GROUP_BACKGROUND = 0x18000000;
    private static final int SEPARATOR_COLOR = 0x40000000;
    private static final int ARROW_COLOR = 0x404040;
    private static final int ARROW_DISABLED_COLOR = 0xA0A0A0;

    private record Placed(Cell cell, int contentX, int width) {}

    private record PlacedLabel(Component label, int color, int contentX) {}

    private record GroupSpan(int startX, int endX) {}

    private final List<Placed> placed = new ArrayList<>();
    private final List<PlacedLabel> labels = new ArrayList<>();
    private final List<GroupSpan> groupSpans = new ArrayList<>();
    private final List<Integer> separators = new ArrayList<>();
    private int contentWidth;
    private int x;
    private int y;
    private int width;
    private int offset;

    public void setBounds(int x, int y, int width) {
        this.x = x;
        this.y = y;
        this.width = width;
    }

    public int offset() {
        return offset;
    }

    public void setOffset(int offset) {
        this.offset = offset;
        clampOffset();
    }

    public void setContent(Font font, List<Cell> fixed, List<Group> groups) {
        placed.clear();
        labels.clear();
        groupSpans.clear();
        separators.clear();

        int cursor = 0;
        for (Cell cell : fixed) {
            int step = cell.framed() ? FRAMED_STEP : FIXED_STEP;
            placed.add(new Placed(cell, cursor, step));
            cursor += step;
        }
        for (Group group : groups) {
            if (cursor > 0) {
                separators.add(cursor + SEPARATOR_WIDTH / 2);
                cursor += SEPARATOR_WIDTH;
            }
            int groupStart = cursor;
            labels.add(new PlacedLabel(group.label(), group.labelColor(), cursor + 2));
            cursor += font.width(group.label()) + 4;
            for (Cell option : group.options()) {
                placed.add(new Placed(option, cursor, FRAMED_STEP));
                cursor += FRAMED_STEP;
            }
            groupSpans.add(new GroupSpan(groupStart, cursor));
        }
        contentWidth = cursor;
        clampOffset();
    }

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        boolean overflow = overflows();
        int viewLeft = viewLeft();
        int viewRight = viewRight();
        int originX = viewLeft - offset;

        graphics.enableScissor(viewLeft, y, viewRight, y + HEIGHT);
        for (GroupSpan span : groupSpans) {
            graphics.fill(originX + span.startX(), y + 1, originX + span.endX(), y + HEIGHT - 1, GROUP_BACKGROUND);
        }
        for (int separatorX : separators) {
            graphics.fill(originX + separatorX, y + 3, originX + separatorX + 1, y + HEIGHT - 3, SEPARATOR_COLOR);
        }
        for (PlacedLabel label : labels) {
            graphics.drawString(font, label.label(), originX + label.contentX(), y + (HEIGHT - 8) / 2, label.color(), false);
        }
        for (Placed entry : placed) {
            int iconX = originX + entry.contentX() + iconInset(entry);
            int iconY = y + FRAME_INSET;
            if (entry.cell().framed()) {
                boolean hovered = isVisible(mouseX, mouseY) && SlotTextures.overLarge(iconX, iconY, mouseX, mouseY);
                SlotTextures.renderLarge(graphics, iconX, iconY, SlotTextures.State.of(entry.cell().selected(), hovered));
            }
            entry.cell().painter().paint(graphics, iconX, iconY);
        }
        graphics.disableScissor();

        for (Placed entry : placed) {
            int iconX = originX + entry.contentX() + iconInset(entry);
            if (iconX >= viewLeft && iconX + 16 <= viewRight) {
                entry.cell().hover().register(iconX, y + FRAME_INSET);
            }
        }

        if (overflow) {
            int arrowY = y + (HEIGHT - 8) / 2;
            graphics.drawString(font, "\u2039", x + 2, arrowY, offset > 0 ? ARROW_COLOR : ARROW_DISABLED_COLOR, false);
            graphics.drawString(font, "\u203A", x + width - ARROW_WIDTH + 2, arrowY,
                    offset < maxOffset() ? ARROW_COLOR : ARROW_DISABLED_COLOR, false);
        }
    }

    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + HEIGHT;
    }

    public boolean isVisible(double mouseX, double mouseY) {
        return mouseX >= viewLeft() && mouseX < viewRight() && mouseY >= y && mouseY < y + HEIGHT;
    }

    public int clicked(double mouseX, double mouseY) {
        if (!contains(mouseX, mouseY)) return NONE;
        if (overflows()) {
            if (mouseX < x + ARROW_WIDTH) {
                scrollBy(-FIXED_STEP);
                return CONSUMED;
            }
            if (mouseX >= x + width - ARROW_WIDTH) {
                scrollBy(FIXED_STEP);
                return CONSUMED;
            }
        }
        int originX = viewLeft() - offset;
        for (Placed entry : placed) {
            int iconX = originX + entry.contentX() + iconInset(entry);
            int iconY = y + FRAME_INSET;
            int pad = entry.cell().framed() ? FRAME_INSET : 1;
            if (mouseX >= iconX - pad && mouseX < iconX + 16 + pad && mouseY >= iconY - pad && mouseY < iconY + 16 + pad
                    && isVisible(mouseX, mouseY)) {
                return entry.cell().id();
            }
        }
        return CONSUMED;
    }

    public boolean scrolled(double mouseX, double mouseY, double delta) {
        if (!contains(mouseX, mouseY)) return false;
        scrollBy(-(int) Math.signum(delta) * FIXED_STEP);
        return true;
    }

    private void scrollBy(int amount) {
        offset += amount;
        clampOffset();
    }

    private int iconInset(Placed entry) {
        return entry.width() == FRAMED_STEP ? FRAME_INSET : 1;
    }

    private boolean overflows() {
        return contentWidth > width;
    }

    private int viewLeft() {
        return overflows() ? x + ARROW_WIDTH : x;
    }

    private int viewRight() {
        return overflows() ? x + width - ARROW_WIDTH : x + width;
    }

    private int maxOffset() {
        return Math.max(0, contentWidth - (viewRight() - viewLeft()));
    }

    private void clampOffset() {
        offset = Math.max(0, Math.min(offset, maxOffset()));
    }
}
