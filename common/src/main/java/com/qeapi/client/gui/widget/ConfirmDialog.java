package com.qeapi.client.gui.widget;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.Optional;

public final class ConfirmDialog {

    public enum Choice { CONFIRM, CANCEL, NONE }

    private static final int WIDTH = 130;
    private static final int MIN_HEIGHT = 60;
    private static final int TEXT_X = 7;
    private static final int TEXT_Y = 6;
    private static final int TEXT_WIDTH = WIDTH - 2 * TEXT_X;
    private static final int TEXT_COLOR = 0x404040;
    private static final int BUTTON_WIDTH = 50;
    private static final int FOOTER_HEIGHT = 26;
    private static final int CONFIRM_X = 9;
    private static final int CANCEL_X = WIDTH - CONFIRM_X - BUTTON_WIDTH;

    private final ResourceLocation background;
    private final ResourceLocation buttonAtlas;

    public ConfirmDialog(ResourceLocation background, ResourceLocation buttonAtlas) {
        this.background = background;
        this.buttonAtlas = buttonAtlas;
    }

    public void render(GuiGraphics graphics, Font font, int centerX, int centerY, int mouseX, int mouseY) {
        // Text is buffered and the journal's entity preview writes depth, both would cover the dialog.
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 500);
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0x80000000);

        List<FormattedCharSequence> lines = messageLines(font);
        int height = height(font);
        int x = left(centerX);
        int y = centerY - height / 2;
        int buttonY = y + height - FOOTER_HEIGHT;
        NineSlicePanel.render(graphics, background, x, y, WIDTH, height);

        int lineY = y + TEXT_Y + (height - FOOTER_HEIGHT - TEXT_Y - lines.size() * font.lineHeight) / 2;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, x + (WIDTH - font.width(line)) / 2, lineY, TEXT_COLOR, false);
            lineY += font.lineHeight;
        }

        drawButton(graphics, font, x + CONFIRM_X, buttonY, "gui.quest_api.confirm_dismiss", mouseX, mouseY);
        drawButton(graphics, font, x + CANCEL_X, buttonY, "gui.quest_api.cancel_dismiss", mouseX, mouseY);

        graphics.flush();
        graphics.pose().popPose();
    }

    public Choice choiceAt(Font font, int centerX, int centerY, double mouseX, double mouseY) {
        int height = height(font);
        int buttonY = centerY - height / 2 + height - FOOTER_HEIGHT;
        if (NineSliceButton.contains(left(centerX) + CONFIRM_X, buttonY, BUTTON_WIDTH, mouseX, mouseY)) {
            return Choice.CONFIRM;
        }
        if (NineSliceButton.contains(left(centerX) + CANCEL_X, buttonY, BUTTON_WIDTH, mouseX, mouseY)) {
            return Choice.CANCEL;
        }
        return Choice.NONE;
    }

    private void drawButton(GuiGraphics graphics, Font font, int x, int y, String key, int mouseX, int mouseY) {
        NineSliceButton.draw(graphics, font, buttonAtlas, x, y, BUTTON_WIDTH, Component.translatable(key),
                Optional.empty(), true, false, mouseX, mouseY);
    }

    private static int left(int centerX) {
        return centerX - WIDTH / 2;
    }

    private static int height(Font font) {
        return Math.max(MIN_HEIGHT, TEXT_Y + messageLines(font).size() * font.lineHeight + FOOTER_HEIGHT);
    }

    private static List<FormattedCharSequence> messageLines(Font font) {
        return font.split(Component.translatable("gui.quest_api.confirm_dismiss_message"), TEXT_WIDTH);
    }
}
