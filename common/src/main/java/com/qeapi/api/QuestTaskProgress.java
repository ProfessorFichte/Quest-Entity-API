package com.qeapi.api;

import com.qeapi.component.PlayerQuestData;
import com.qeapi.event.QuestEventHandler;
import com.qeapi.quest.Quest;
import com.qeapi.data.QuestManager;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.task.QuestTask;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Lets other mods move their own tasks forward. Only unlocked tasks of active quests count,
 * and progress never goes past the task's target amount.
 */
public final class QuestTaskProgress {
    private QuestTaskProgress() {
    }

    /** Adds {@code amount} to every matching task. Returns how many tasks changed. */
    public static <T extends QuestTask> int add(ServerPlayer player, Class<T> type, Predicate<? super T> filter, int amount) {
        return update(player, type, (task, progress, index) -> {
            if (!filter.test(task)) return false;
            int before = progress.getTaskProgress(index);
            int after = Math.min(task.getTargetAmount(), before + amount);
            progress.setTaskProgress(index, after);
            return after != before;
        });
    }

    /** Sets progress of every task of this type to the returned value, for "reach X" style tasks. */
    public static <T extends QuestTask> int set(ServerPlayer player, Class<T> type, ToIntFunction<? super T> value) {
        return update(player, type, (task, progress, index) -> {
            int before = progress.getTaskProgress(index);
            int after = Math.max(0, Math.min(task.getTargetAmount(), value.applyAsInt(task)));
            if (after <= before) return false;
            progress.setTaskProgress(index, after);
            return true;
        });
    }

    private interface Change<T> {
        boolean apply(T task, QuestProgress progress, int index);
    }

    private static <T extends QuestTask> int update(ServerPlayer player, Class<T> type, Change<T> change) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        int changed = 0;
        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            QuestProgress progress = entry.getValue();
            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;
            Quest quest = questOpt.get();
            boolean updated = false;
            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (type.isInstance(task) && quest.isTaskUnlocked(progress, i) && change.apply(type.cast(task), progress, i)) {
                    updated = true;
                    changed++;
                }
            }
            if (updated) {
                QuestEntityAccess.setPlayerData(player, playerData);
                QuestEventHandler.updateEntityComponent(player, entry.getKey(), progress);
                QuestEventHandler.syncProgressToClient(player, entry.getKey(), progress);
                QuestEventHandler.checkQuestCompletion(player, entry.getKey(), quest, progress);
            }
        }
        return changed;
    }
}
