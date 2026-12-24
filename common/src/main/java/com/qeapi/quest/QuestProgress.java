package com.qeapi.quest;

import com.mojang.serialization.Codec;
import com.qeapi.quest.condition.QuestCondition;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public class QuestProgress {
    private final ResourceLocation questId;
    private final Map<Integer, Integer> taskProgress;
    private static final int NOT_STARTED = -1;
    private int elapsedSeconds;
    private int startedAtSecond = NOT_STARTED;
    private final Map<Integer, Float> conditionTotals = new HashMap<>();
    private transient boolean paused;

    // task_progress map uses string keys since NBT/JSON maps require them
    public static final Codec<QuestProgress> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    ResourceLocation.CODEC.fieldOf("quest_id").forGetter(QuestProgress::getQuestId),
                    Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("task_progress")
                            .xmap(
                                    stringMap -> {
                                        Map<Integer, Integer> intMap = new HashMap<>();
                                        stringMap.forEach((k, v) -> intMap.put(Integer.parseInt(k), v));
                                        return intMap;
                                    },
                                    intMap -> {
                                        Map<String, Integer> stringMap = new HashMap<>();
                                        intMap.forEach((k, v) -> stringMap.put(String.valueOf(k), v));
                                        return stringMap;
                                    }
                            )
                            .forGetter(p -> p.taskProgress),
                    Codec.INT.optionalFieldOf("elapsed_seconds", 0).forGetter(QuestProgress::getElapsedSeconds),
                    Codec.INT.optionalFieldOf("started_at_second", NOT_STARTED).forGetter(p -> p.startedAtSecond),
                    Codec.unboundedMap(Codec.STRING, Codec.FLOAT).optionalFieldOf("condition_totals", Map.of()).forGetter(p -> {
                        Map<String, Float> totals = new HashMap<>();
                        p.conditionTotals.forEach((index, total) -> totals.put(String.valueOf(index), total));
                        return totals;
                    })
            ).apply(instance, (questId, tasks, elapsed, startedAt, totals) -> {
                QuestProgress progress = new QuestProgress(questId, tasks, elapsed, startedAt);
                totals.forEach((index, total) -> progress.conditionTotals.put(Integer.parseInt(index), total));
                return progress;
            })
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, QuestProgress> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public QuestProgress decode(RegistryFriendlyByteBuf buf) {
                    ResourceLocation questId = buf.readResourceLocation();
                    int size = buf.readVarInt();
                    Map<Integer, Integer> progress = new HashMap<>();
                    for (int i = 0; i < size; i++) {
                        int taskIndex = buf.readVarInt();
                        int taskProgress = buf.readVarInt();
                        progress.put(taskIndex, taskProgress);
                    }
                    QuestProgress result = new QuestProgress(questId, progress, buf.readVarInt(), buf.readVarInt() - 1);
                    int totals = buf.readVarInt();
                    for (int i = 0; i < totals; i++) {
                        result.conditionTotals.put(buf.readVarInt(), buf.readFloat());
                    }
                    return result;
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, QuestProgress value) {
                    buf.writeResourceLocation(value.questId);
                    buf.writeVarInt(value.taskProgress.size());
                    value.taskProgress.forEach((k, v) -> {
                        buf.writeVarInt(k);
                        buf.writeVarInt(v);
                    });
                    buf.writeVarInt(value.elapsedSeconds);
                    buf.writeVarInt(value.startedAtSecond + 1);
                    buf.writeVarInt(value.conditionTotals.size());
                    value.conditionTotals.forEach((index, total) -> {
                        buf.writeVarInt(index);
                        buf.writeFloat(total);
                    });
                }
            };

    public QuestProgress(ResourceLocation questId) {
        this.questId = questId;
        this.taskProgress = new HashMap<>();
    }

    public QuestProgress(ResourceLocation questId, Map<Integer, Integer> taskProgress) {
        this.questId = questId;
        this.taskProgress = new HashMap<>(taskProgress);
    }

    private QuestProgress(ResourceLocation questId, Map<Integer, Integer> taskProgress, int elapsedSeconds, int startedAtSecond) {
        this(questId, taskProgress);
        this.elapsedSeconds = elapsedSeconds;
        this.startedAtSecond = startedAtSecond;
    }

    public ResourceLocation getQuestId() {
        return questId;
    }

    public int getTaskProgress(int taskIndex) {
        return taskProgress.getOrDefault(taskIndex, 0);
    }

    public void setTaskProgress(int taskIndex, int progress) {
        taskProgress.put(taskIndex, progress);
        markStarted(taskIndex);
    }

    public void incrementTaskProgress(int taskIndex) {
        taskProgress.merge(taskIndex, 1, Integer::sum);
        markStarted(taskIndex);
    }

    public void addTaskProgress(int taskIndex, int amount) {
        taskProgress.merge(taskIndex, amount, Integer::sum);
        markStarted(taskIndex);
    }

    private void markStarted(int taskIndex) {
        if (!hasStarted() && getTaskProgress(taskIndex) > 0) startedAtSecond = elapsedSeconds;
    }

    /** True from the first progress on any task, also if that progress is lost again. */
    public boolean hasStarted() {
        return startedAtSecond != NOT_STARTED;
    }

    public Map<Integer, Integer> getAllTaskProgress() {
        return new HashMap<>(taskProgress);
    }

    /** Online seconds since the quest was accepted. Only counted while the quest has a condition that is still checked. */
    public int getElapsedSeconds() {
        return elapsedSeconds;
    }

    /** Seconds the condition has been active, counted from accepting or from the first progress. */
    public int getElapsedSeconds(QuestCondition condition) {
        if (condition.settings().startOnAccept()) return elapsedSeconds;
        return hasStarted() ? elapsedSeconds - startedAtSecond : 0;
    }

    public void addElapsedSecond() {
        elapsedSeconds++;
    }

    /** What counted against the condition at this index so far, for example the damage taken. */
    public float getConditionTotal(int conditionIndex) {
        return conditionTotals.getOrDefault(conditionIndex, 0f);
    }

    /** While paused no task is unlocked. Only known on the server, neither saved nor copied. */
    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    public Map<Integer, Float> getAllConditionTotals() {
        return new HashMap<>(conditionTotals);
    }

    public void setConditionTotal(int conditionIndex, float total) {
        conditionTotals.put(conditionIndex, total);
    }

    public boolean hasSameConditionState(QuestProgress other) {
        return elapsedSeconds == other.elapsedSeconds && conditionTotals.equals(other.conditionTotals);
    }

    public void reset() {
        taskProgress.clear();
        conditionTotals.clear();
        elapsedSeconds = 0;
        startedAtSecond = NOT_STARTED;
    }

    public QuestProgress copy() {
        QuestProgress copy = new QuestProgress(questId, taskProgress, elapsedSeconds, startedAtSecond);
        copy.conditionTotals.putAll(conditionTotals);
        return copy;
    }

    @Override
    public String toString() {
        return "QuestProgress{questId=" + questId + ", progress=" + taskProgress + "}";
    }
}
