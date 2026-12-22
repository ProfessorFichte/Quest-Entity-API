package com.qeapi.client.gui.widget;

import com.qeapi.QuestAPI;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class ScreenTab extends AbstractButton {

    public static final ResourceLocation TRADE_ICON = QuestAPI.id("textures/gui/icons/tabs/trade.png");
    public static final ResourceLocation QUESTS_ICON = QuestAPI.id("textures/gui/icons/tabs/quests.png");
    public static final int WIDTH = 26;
    public static final int HEIGHT = 32;
    public static final int WINDOW_OVERLAP = 4;
    public static final int STEP = WIDTH + 2;
    private static final int TEXTURE_WIDTH = WIDTH * 2;
    private static final int UNSELECTED_TOP = 2;
    private static final int ICON_SIZE = 16;
    private static final int ICON_X = 5;
    private static final int ICON_Y = 9;

    private final ResourceLocation texture;
    private final ResourceLocation icon;
    private final Runnable onPress;

    private ScreenTab(int x, int y, ResourceLocation texture, ResourceLocation icon, Component label, boolean selected, Runnable onPress) {
        super(x, y, WIDTH, HEIGHT, label);
        this.texture = texture;
        this.icon = icon;
        this.onPress = onPress;
        this.active = !selected;
        setTooltip(Tooltip.create(label));
    }

    public static ScreenTab selected(int x, int y, ResourceLocation texture, ResourceLocation icon, Component label) {
        return new ScreenTab(x, y, texture, icon, label, true, () -> {});
    }

    public static ScreenTab unselected(int x, int y, ResourceLocation texture, ResourceLocation icon, Component label, Runnable onPress) {
        return new ScreenTab(x, y, texture, icon, label, false, onPress);
    }

    public static boolean contains(int x, int y, double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT - WINDOW_OVERLAP;
    }

    public static void render(GuiGraphics graphics, ResourceLocation texture, int x, int y, ResourceLocation icon, boolean selected,
                              boolean hovered) {
        graphics.blit(texture, x, y, selected ? WIDTH : 0, 0, WIDTH, HEIGHT, TEXTURE_WIDTH, HEIGHT);
        graphics.blit(icon, x + ICON_X, y + ICON_Y, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
        if (hovered && !selected) {
            graphics.fill(x + 1, y + UNSELECTED_TOP + 1, x + WIDTH - 1, y + HEIGHT - WINDOW_OVERLAP, NineSliceButton.HOVER_OVERLAY);
        }
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        render(graphics, texture, getX(), getY(), icon, !active, isHoveredOrFocused());
    }

    @Override
    public void onPress() {
        onPress.run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
