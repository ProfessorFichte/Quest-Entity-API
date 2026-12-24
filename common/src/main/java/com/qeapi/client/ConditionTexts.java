package com.qeapi.client;

import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.condition.QuestCondition;
import com.qeapi.quest.condition.TimeLimitCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

public final class ConditionTexts {

    private static final int ICON_SIZE = 16;
    private static final int ICON_ROW = 18;
    private static final int LINE_HEIGHT = 10;

    public record Row(Component text, Optional<QuestCondition> condition, int frame) {}

    private ConditionTexts() {}

    public static long gameTime() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? 0 : minecraft.level.getGameTime();
    }

    private static int elapsedSeconds(QuestCondition condition, QuestProgress progress, long receivedAt) {
        if (isWaiting(condition, progress)) return 0;
        return progress.getElapsedSeconds(condition) + (int) (Math.max(0, gameTime() - receivedAt) / 20);
    }

    private static boolean isWaiting(QuestCondition condition, QuestProgress progress) {
        return !condition.settings().startOnAccept() && !progress.hasStarted();
    }

    private static boolean isChecked(QuestCondition condition, QuestProgress progress, boolean tasksDone) {
        return !isWaiting(condition, progress) && (!tasksDone || !condition.settings().stopWhenTasksDone());
    }

    public static List<Row> rows(Quest quest, Optional<QuestProgress> activeProgress, long receivedAt) {
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < quest.conditions().size(); i++) {
            rows.add(row(quest, i, activeProgress, receivedAt));
        }
        if (!rows.isEmpty() && !quest.retryAfterFail()) {
            rows.add(new Row(Component.translatable("gui.quest_api.no_retry"), Optional.empty(), 0));
        }
        return rows;
    }

    private static Row row(Quest quest, int index, Optional<QuestProgress> activeProgress, long receivedAt) {
        QuestCondition condition = quest.conditions().get(index);
        Component text = condition.getDisplayText();
        int frame = 0;
        if (activeProgress.isPresent() && isChecked(condition, activeProgress.get(), quest.isComplete(activeProgress.get()))) {
            QuestProgress progress = activeProgress.get();
            int elapsed = elapsedSeconds(condition, progress, receivedAt);
            frame = condition.getTextureFrame(elapsed);
            Optional<Integer> left = condition.remainingSeconds(elapsed, progress.getConditionTotal(index));
            Optional<String> count = count(condition, progress, index);
            Player player = Minecraft.getInstance().player;
            if (player != null && condition.pausesProgress(player)) {
                text = Component.translatable("gui.quest_api.condition_paused", text);
            } else if (left.isPresent() && !(condition instanceof TimeLimitCondition)) {
                text = Component.translatable("gui.quest_api.condition_count", text, TimeLimitCondition.formatTime(left.get()));
            } else if (left.isPresent()) {
                text = Component.translatable("gui.quest_api.time_left", TimeLimitCondition.formatTime(left.get()));
            } else if (count.isPresent()) {
                text = Component.translatable("gui.quest_api.condition_count", text, count.get());
            }
        } else if (!condition.settings().startOnAccept() && activeProgress.filter(QuestProgress::hasStarted).isEmpty()) {
            text = Component.translatable("gui.quest_api.condition_starts_later", text);
        }
        return new Row(text, Optional.of(condition), frame);
    }

    private static Optional<String> count(QuestCondition condition, QuestProgress progress, int index) {
        Minecraft minecraft = Minecraft.getInstance();
        float limit = minecraft.player == null ? 0 : condition.limit(minecraft.player);
        if (limit <= 0 || condition.getTrackerText().isEmpty()) return Optional.empty();
        return Optional.of(number(progress.getConditionTotal(index)) + "/" + number(limit));
    }

    private static String number(float value) {
        float rounded = Math.round(value * 10) / 10f;
        return rounded == (int) rounded ? String.valueOf((int) rounded) : String.valueOf(rounded);
    }

    static List<Component[]> trackerCounts(Quest quest, QuestProgress progress, boolean tasksDone) {
        List<Component[]> counts = new ArrayList<>();
        for (int i = 0; i < quest.conditions().size(); i++) {
            QuestCondition condition = quest.conditions().get(i);
            if (!isChecked(condition, progress, tasksDone)) continue;
            count(condition, progress, i).ifPresent(value ->
                    counts.add(new Component[]{condition.getTrackerText().get(), Component.literal(value)}));
        }
        return counts;
    }

    static Optional<Integer> shortestTimeLeft(Quest quest, QuestProgress progress, long receivedAt, boolean tasksDone) {
        return IntStream.range(0, quest.conditions().size()).mapToObj(index -> {
            QuestCondition condition = quest.conditions().get(index);
            if (tasksDone && condition.settings().stopWhenTasksDone()) return Optional.<Integer>empty();
            return condition.remainingSeconds(elapsedSeconds(condition, progress, receivedAt), progress.getConditionTotal(index));
        }).flatMap(Optional::stream).min(Integer::compare);
    }

    private static List<FormattedCharSequence> wrap(Font font, Row row, int width) {
        return row.condition().isPresent() ? font.split(row.text(), width - ICON_ROW)
                : font.split(Component.literal("\u2022 ").append(row.text()), width);
    }

    private static int rowHeight(int lines, Row row) {
        return Math.max(lines * LINE_HEIGHT, row.condition().isPresent() ? ICON_ROW : 0);
    }

    public static int height(Font font, List<Row> rows, int width) {
        return rows.stream().mapToInt(row -> rowHeight(wrap(font, row, width).size(), row)).sum();
    }

    public static int render(GuiGraphics graphics, Font font, List<Row> rows, int x, int y, int width,
                             ConditionTooltip tooltip) {
        for (Row row : rows) {
            List<FormattedCharSequence> lines = wrap(font, row, width);
            int height = rowHeight(lines.size(), row);
            tooltip.add(row, x, y, width, height);
            int textX = x;
            int textY = y;
            if (row.condition().isPresent()) {
                QuestCondition condition = row.condition().get();
                graphics.blit(condition.getDisplayTexture(), x, y, 0, row.frame() * ICON_SIZE, ICON_SIZE, ICON_SIZE,
                        ICON_SIZE, ICON_SIZE * condition.getTextureFrames());
                textX += ICON_ROW;
                textY += Math.max(0, (ICON_SIZE - lines.size() * LINE_HEIGHT) / 2 + 1);
            }
            for (FormattedCharSequence line : lines) {
                graphics.drawString(font, line, textX, textY, 0x404040, false);
                textY += LINE_HEIGHT;
            }
            y += height;
        }
        return y;
    }
}
