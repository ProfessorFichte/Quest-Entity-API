package com.qeapi.client;

import com.qeapi.client.compat.SpellEngineClientCompat;
import com.qeapi.client.gui.EntityIconRenderer;
import com.qeapi.quest.condition.ConditionPreview;
import com.qeapi.quest.condition.QuestCondition;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class ConditionTooltip {

    private static final int ICONS_PER_PAGE = 6;
    private static final int ICON_STEP = 20;
    private static final int LINE_HEIGHT = 10;
    private static final int PADDING = 4;
    private static final long PAGE_MILLIS = 3000;

    private record Area(ConditionTexts.Row row, int x, int y, int width, int height) {}

    private interface IconRenderer {
        void render(GuiGraphics graphics, int x, int y);
    }

    private record Icon(Component name, IconRenderer renderer) {}

    private final List<Area> areas = new ArrayList<>();
    private final Map<EntityType<?>, Entity> previewEntities = new HashMap<>();

    public void clear() {
        areas.clear();
    }

    void add(ConditionTexts.Row row, int x, int y, int width, int height) {
        areas.add(new Area(row, x, y, width, height));
    }

    /** viewTop and viewBottom are the visible part of the scrolled text. */
    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, int viewTop, int viewBottom) {
        if (mouseY < viewTop || mouseY >= viewBottom) return;
        for (Area area : areas) {
            if (mouseX < area.x() || mouseX >= area.x() + area.width() || mouseY < area.y() || mouseY >= area.y() + area.height()) continue;
            area.row().condition().map(QuestCondition::getPreview).map(this::icons).filter(icons -> !icons.isEmpty())
                    .ifPresent(icons -> renderBox(graphics, font, area.row().text(), icons, mouseX, mouseY));
            return;
        }
    }

    private List<Icon> icons(ConditionPreview preview) {
        Minecraft minecraft = Minecraft.getInstance();
        List<Icon> icons = new ArrayList<>();
        for (EntityType<?> type : preview.entities()) {
            Entity entity = previewEntities.computeIfAbsent(type, key -> key.create(minecraft.level));
            if (entity != null) {
                icons.add(new Icon(type.getDescription(), (graphics, x, y) -> {
                    try {
                        EntityIconRenderer.render(graphics, x + 8, y + 16, entity);
                    } catch (Exception ignored) {}
                }));
            }
        }
        for (Item item : preview.items()) {
            ItemStack stack = new ItemStack(item);
            if (!stack.isEmpty()) icons.add(new Icon(item.getDescription(), (graphics, x, y) -> graphics.renderItem(stack, x, y)));
        }
        for (Holder<MobEffect> effect : preview.effects()) {
            icons.add(new Icon(effect.value().getDisplayName(), (graphics, x, y) ->
                    graphics.blit(x, y, 0, 16, 16, minecraft.getMobEffectTextures().get(effect))));
        }
        if (SpellEngineClientCompat.isLoaded()) {
            List<ResourceLocation> spells = new ArrayList<>(preview.spellIds());
            preview.spellPools().forEach(pool -> spells.addAll(SpellEngineClientCompat.spellsInPool(minecraft.level, pool)));
            spells.stream().distinct().forEach(spell -> icons.add(new Icon(
                    Component.literal(SpellEngineClientCompat.spellName(spell, minecraft.player)),
                    (graphics, x, y) -> graphics.blit(SpellEngineClientCompat.iconTexture(spell), x, y, 0, 0, 16, 16, 16, 16))));
        }
        return icons;
    }

    private void renderBox(GuiGraphics graphics, Font font, Component text, List<Icon> icons, int mouseX, int mouseY) {
        int pages = (icons.size() + ICONS_PER_PAGE - 1) / ICONS_PER_PAGE;
        int page = (int) (Util.getMillis() / PAGE_MILLIS % pages);
        List<Icon> shown = icons.subList(page * ICONS_PER_PAGE, Math.min(icons.size(), (page + 1) * ICONS_PER_PAGE));

        int screenWidth = graphics.guiWidth();
        int wrapWidth = Math.max(screenWidth / 2, 200);
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(text, wrapWidth));
        String written = text.getString();
        String names = shown.stream().map(icon -> icon.name().getString()).filter(name -> !written.contains(name)).distinct()
                .collect(Collectors.joining(", "));
        if (!names.isEmpty()) {
            lines.addAll(font.split(Component.literal(names).withStyle(ChatFormatting.GRAY), wrapWidth));
        }
        if (pages > 1) {
            lines.addAll(font.split(Component.literal((page + 1) + "/" + pages).withStyle(ChatFormatting.DARK_GRAY), wrapWidth));
        }

        int textWidth = lines.stream().mapToInt(font::width).max().orElse(0);
        int boxWidth = Math.max(textWidth, shown.size() * ICON_STEP - 2) + 2 * PADDING;
        int boxHeight = ICON_STEP + lines.size() * LINE_HEIGHT + 2 * PADDING;
        int boxX = mouseX + 12 + boxWidth + 4 > screenWidth ? mouseX - 12 - boxWidth : mouseX + 12;
        boxX = Math.max(4, Math.min(boxX, screenWidth - boxWidth - 4));
        int boxY = Math.max(4, Math.min(mouseY - 12, graphics.guiHeight() - boxHeight - 4));

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        graphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xF0100010);
        graphics.fill(boxX, boxY, boxX + boxWidth, boxY + 1, 0x505000FF);
        graphics.fill(boxX, boxY + boxHeight - 1, boxX + boxWidth, boxY + boxHeight, 0x5028007F);
        graphics.fill(boxX, boxY, boxX + 1, boxY + boxHeight, 0x505000FF);
        graphics.fill(boxX + boxWidth - 1, boxY, boxX + boxWidth, boxY + boxHeight, 0x5028007F);

        int iconX = boxX + PADDING + 1;
        for (Icon icon : shown) {
            icon.renderer().render(graphics, iconX, boxY + PADDING);
            iconX += ICON_STEP;
        }
        int lineY = boxY + PADDING + ICON_STEP;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, boxX + PADDING, lineY, 0xF0F0F0, true);
            lineY += LINE_HEIGHT;
        }
        graphics.pose().popPose();
    }
}
