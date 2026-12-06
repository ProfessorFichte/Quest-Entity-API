package com.qeapi.quest.task;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.quest.QuestProgress;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * Placeholder for a task that needs a mod which isn't loaded (see QuestModGate). Always complete,
 * never shown, and it keeps the task's index so saved progress, task_order and {amount_i} stay aligned.
 */
public record SkippedTask(String originalType, String requiredMod) implements QuestTask {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("skipped");

    public static final MapCodec<SkippedTask> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.STRING.optionalFieldOf("original_type", "").forGetter(SkippedTask::originalType),
                    Codec.STRING.optionalFieldOf("required_mod", "").forGetter(SkippedTask::requiredMod)
            ).apply(instance, SkippedTask::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public Component getDisplayText(QuestProgress progress, int taskIndex) {
        return Component.empty();
    }

    @Override
    public String getDefaultTranslationKey() {
        return "task.quest_api.skipped";
    }

    @Override
    public boolean isComplete(QuestProgress progress, int taskIndex) {
        return true;
    }

    @Override
    public int getTargetAmount() {
        return 0;
    }

    @Override
    public Optional<ResourceLocation> textureOverrideId() {
        return Optional.empty();
    }

    @Override
    public Optional<Integer> taskOrder() {
        return Optional.empty();
    }

    @Override
    public Optional<String> choiceGroup() {
        return Optional.empty();
    }
}
