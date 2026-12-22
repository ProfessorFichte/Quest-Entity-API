package com.qeapi.client.gui.widget;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;

public final class FilterPanel<S> {

    public record Option<S>(S status, Component label) {}

    private static final int PADDING = NineSlicePanel.CORNER;
    private static final int BUTTON_WIDTH = 84;
    private static final int BUTTON_GAP = 2;
    private static final int GROUP_GAP = 6;

    private record Row(Component label, int offsetY, BooleanSupplier active, Runnable onClick) {}

    private final ResourceLocation atlas;
    private final ResourceLocation background;
    private final List<Row> rows = new ArrayList<>();
    private final Set<S> selected = new HashSet<>();
    private final Runnable onChange;
    private boolean favoritesOnly;
    private SortOrder sortOrder = SortOrder.DEFAULT;
    private int contentHeight;
    private boolean open;
    private int x;
    private int y;

    public FilterPanel(ResourceLocation atlas, ResourceLocation background, List<Option<S>> options, boolean favorites,
                       Runnable onChange) {
        this.atlas = atlas;
        this.background = background;
        this.onChange = onChange;
        for (Option<S> option : options) {
            addRow(option.label(), () -> selected.contains(option.status()), () -> {
                if (!selected.remove(option.status())) selected.add(option.status());
            });
        }
        if (favorites) {
            addRow(Component.translatable("gui.quest_api.filter.favorites"), () -> favoritesOnly, () -> favoritesOnly = !favoritesOnly);
        }
        contentHeight += GROUP_GAP;
        addSortRow("gui.quest_api.filter.ascending", SortOrder.ASCENDING);
        addSortRow("gui.quest_api.filter.descending", SortOrder.DESCENDING);
    }

    private void addSortRow(String labelKey, SortOrder order) {
        addRow(Component.translatable(labelKey), () -> sortOrder == order,
                () -> sortOrder = sortOrder == order ? SortOrder.DEFAULT : order);
    }

    private void addRow(Component label, BooleanSupplier active, Runnable onClick) {
        int offsetY = rows.isEmpty() ? 0 : contentHeight + BUTTON_GAP;
        rows.add(new Row(label, offsetY, active, onClick));
        contentHeight = offsetY + CommonGuiTextures.BUTTON_HEIGHT;
    }

    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public boolean isOpen() {
        return open;
    }

    public void toggle() {
        open = !open;
    }

    public void close() {
        open = false;
    }

    public boolean isFiltering() {
        return !selected.isEmpty() || favoritesOnly || sortOrder != SortOrder.DEFAULT;
    }

    public boolean accepts(S status) {
        return selected.isEmpty() || selected.contains(status);
    }

    public boolean favoritesOnly() {
        return favoritesOnly;
    }

    public SortOrder sortOrder() {
        return sortOrder;
    }

    public void setSortOrder(SortOrder order) {
        sortOrder = order;
    }

    public Set<S> selected() {
        return selected;
    }

    public void setSelected(Set<S> statuses) {
        selected.clear();
        selected.addAll(statuses);
    }

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (!open) return;
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);

        NineSlicePanel.render(graphics, background, x, y, width(), height());

        for (Row row : rows) {
            NineSliceButton.draw(graphics, font, atlas, x + PADDING, y + PADDING + row.offsetY(), BUTTON_WIDTH, row.label(),
                    Optional.empty(), true, row.active().getAsBoolean(), mouseX, mouseY);
        }

        graphics.flush();
        graphics.pose().popPose();
    }

    public boolean contains(double mouseX, double mouseY) {
        return open && mouseX >= x && mouseX < x + width() && mouseY >= y && mouseY < y + height();
    }

    public boolean mouseClicked(double mouseX, double mouseY) {
        if (!open) return false;
        for (Row row : rows) {
            if (NineSliceButton.contains(x + PADDING, y + PADDING + row.offsetY(), BUTTON_WIDTH, mouseX, mouseY)) {
                row.onClick().run();
                onChange.run();
                return true;
            }
        }
        if (!contains(mouseX, mouseY)) {
            open = false;
            return false;
        }
        return true;
    }

    private int width() {
        return BUTTON_WIDTH + 2 * PADDING;
    }

    private int height() {
        return contentHeight + 2 * PADDING;
    }
}
