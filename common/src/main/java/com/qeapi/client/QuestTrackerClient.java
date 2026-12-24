package com.qeapi.client;

import com.mrpg_lib.api.client.hud.RpgHud;
import com.mrpg_lib.api.hud.BadgeIcon;
import com.mrpg_lib.api.hud.Tracker;
import com.mrpg_lib.api.hud.TrackerLine;
import com.qeapi.QuestAPI;
import com.qeapi.network.packet.TrackedQuestPacket;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.condition.TimeLimitCondition;
import com.qeapi.quest.task.QuestTask;
import com.qeapi.quest.task.SkippedTask;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

public final class QuestTrackerClient {
    public static final ResourceLocation SOURCE = QuestAPI.id("tracker");
    private static final String KEY = "quest";
    private static final Pattern COUNT_SUFFIX = Pattern.compile("\\s*\\(\\s*\\d+\\s*/\\s*\\d+\\s*\\)\\s*$");

    record View(BadgeIcon icon, String counter, float progress, boolean ready) {
        static final View EMPTY = new View(BadgeIcon.none(), "", 0, false);
    }

    private static View view = View.EMPTY;
    private static TrackedQuestPacket.Data lastData;
    private static long receivedAt;
    private static int shownTimeLeft;
    private static UUID giver;
    private static ResourceLocation questId;
    private static QuestProgress lastProgress;
    private static final List<Integer> recentTasks = new ArrayList<>();
    private static BadgeIcon lastIcon = BadgeIcon.none();

    private QuestTrackerClient() {}

    static View view() {
        return view;
    }

    public static void handle(Optional<TrackedQuestPacket.Data> data) {
        if (data.isEmpty()) {
            reset();
            RpgHud.clearTracker(SOURCE, KEY);
            return;
        }
        lastData = data.get();
        receivedAt = ConditionTexts.gameTime();
        RpgHud.showTracker(build(lastData));
    }

    static void tick() {
        if (lastData == null) return;
        ConditionTexts.shortestTimeLeft(lastData.quest(), lastData.progress(), receivedAt, lastData.readyToClaim())
                .filter(left -> left != shownTimeLeft)
                .ifPresent(left -> RpgHud.showTracker(build(lastData)));
    }

    public static void reset() {
        lastData = null;
        resetQuest();
    }

    private static void resetQuest() {
        giver = null;
        questId = null;
        lastProgress = null;
        recentTasks.clear();
        lastIcon = BadgeIcon.none();
        view = View.EMPTY;
    }

    private static void updateRecentTasks(TrackedQuestPacket.Data data) {
        if (!data.giver().equals(giver) || !data.quest().id().equals(questId)) {
            resetQuest();
            giver = data.giver();
            questId = data.quest().id();
        } else {
            for (int i = 0; i < data.quest().tasks().size(); i++) {
                if (data.progress().getTaskProgress(i) > lastProgress.getTaskProgress(i)) {
                    recentTasks.remove((Integer) i);
                    recentTasks.add(0, i);
                }
            }
        }
        lastProgress = data.progress();
    }

    private static Tracker build(TrackedQuestPacket.Data data) {
        updateRecentTasks(data);
        Quest quest = data.quest();
        QuestProgress progress = data.progress();

        List<Integer> open = new ArrayList<>();
        int total = 0;
        int done = 0;
        float progressSum = 0;
        for (int i = 0; i < quest.tasks().size(); i++) {
            QuestTask task = quest.tasks().get(i);
            if (task instanceof SkippedTask) continue;
            total++;
            if (data.readyToClaim() || quest.isTaskSettled(progress, i)) {
                done++;
                progressSum++;
                continue;
            }
            progressSum += Math.clamp(progress.getTaskProgress(i) / (float) Math.max(1, task.getTargetAmount()), 0, 1);
            if (quest.isTaskUnlocked(progress, i)) open.add(i);
        }
        open.sort((a, b) -> Integer.compare(recency(a), recency(b)));

        Tracker.Builder builder = Tracker.builder(SOURCE, KEY).title(quest.getDisplayName(data.giverName()));
        String counter = done + "/" + total;
        ConditionTexts.shortestTimeLeft(quest, progress, receivedAt, data.readyToClaim()).ifPresent(left -> {
            shownTimeLeft = left;
            builder.line(TrackerLine.of(BadgeIcon.none(), Component.translatable("hud.quest_api.tracker_time_left"))
                    .withValue(Component.literal(TimeLimitCondition.formatTime(left))));
        });
        for (Component[] count : ConditionTexts.trackerCounts(quest, progress, data.readyToClaim())) {
            builder.line(TrackerLine.of(BadgeIcon.none(), count[0]).withValue(count[1]));
        }
        for (int i : open) {
            QuestTask task = quest.tasks().get(i);
            int target = task.getTargetAmount();
            String text = COUNT_SUFFIX.matcher(task.getDisplayText(progress, i).getString()).replaceFirst("");
            TrackerLine line = TrackerLine.of(TaskIcons.of(task), Component.literal(target > 1 ? withoutAmount(text, target) : text));
            if (target > 1) {
                String count = shortNumber(Math.min(progress.getTaskProgress(i), target)) + "/" + shortNumber(target);
                if (total == 1) {
                    counter = count;
                } else {
                    line = line.withValue(Component.literal(count));
                }
            }
            builder.line(line);
        }
        if (!open.isEmpty()) {
            lastIcon = TaskIcons.of(quest.tasks().get(open.get(0)));
        } else if (lastIcon.isNone() && !quest.tasks().isEmpty()) {
            lastIcon = TaskIcons.of(quest.tasks().get(0));
        }
        if (data.readyToClaim()) {
            builder.line(TrackerLine.of(BadgeIcon.none(), Component.translatable("hud.quest_api.tracker_return",
                    data.giverName().isEmpty() ? Component.translatable("hud.quest_api.tracker_giver_fallback") : Component.literal(data.giverName()))));
        }
        view = new View(lastIcon, counter, total == 0 ? 0 : progressSum / total, data.readyToClaim());
        return builder.build();
    }

    private static int recency(int task) {
        int index = recentTasks.indexOf(task);
        return index < 0 ? Integer.MAX_VALUE : index;
    }

    // Only cuts an amount right after the first word, so texts like "Use Bow 5 times" stay whole.
    private static String withoutAmount(String text, int amount) {
        return text.replaceFirst("^(\\S+ )" + amount + "x? ", "$1");
    }

    private static String shortNumber(int value) {
        return value < 10_000 ? String.valueOf(value) : value / 1000 + "k";
    }
}
