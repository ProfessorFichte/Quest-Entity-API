package com.qeapi.client.gui;

import com.qeapi.config.QuestAPIFunctionalConfig;
import com.qeapi.config.QuestAPIVisualConfig;
import me.shedaniel.autoconfig.AutoConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

public class ConfigChoiceScreen extends Screen {

    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;
    private static final int NOTE_COLOR = 0xE0E0E0;

    private final Screen parent;
    private List<FormattedCharSequence> noteLines = List.of();
    private int titleY;
    private int noteY;

    public ConfigChoiceScreen(Screen parent) {
        super(Component.translatable("gui.quest_api.config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int wrapWidth = Math.max(80, Math.min(BUTTON_WIDTH + 80, width - 40));
        noteLines = font.split(Component.translatable("gui.quest_api.config.server_note"), wrapWidth);

        int lineStep = font.lineHeight + 2;
        int noteHeight = noteLines.size() * lineStep;
        int total = font.lineHeight + 12 + (BUTTON_HEIGHT * 2 + 6) + 6 + noteHeight + 10 + BUTTON_HEIGHT;

        titleY = Math.max(6, (height - total) / 2);
        int x = (width - BUTTON_WIDTH) / 2;
        int y = titleY + font.lineHeight + 12;
        noteY = y + BUTTON_HEIGHT * 2 + 6 + 6;
        int doneY = noteY + noteHeight + 10;

        addRenderableWidget(Button.builder(Component.translatable("gui.quest_api.config.client"),
                button -> minecraft.setScreen(AutoConfig.getConfigScreen(QuestAPIVisualConfig.class, this).get()))
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.quest_api.config.server"),
                button -> minecraft.setScreen(AutoConfig.getConfigScreen(QuestAPIFunctionalConfig.class, this).get()))
                .bounds(x, y + BUTTON_HEIGHT + 6, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(x, doneY, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, titleY, 0xFFFFFF);
        int y = noteY;
        for (FormattedCharSequence line : noteLines) {
            graphics.drawCenteredString(font, line, width / 2, y, NOTE_COLOR);
            y += font.lineHeight + 2;
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
