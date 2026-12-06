package com.qeapi.quest.task;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * The fields every task has: task_order, choice_group, texture_override_id.
 * Custom tasks can pull them in with {@code TaskBase.MAP_CODEC.forGetter(MyTask::base)}.
 */
public record TaskBase(Optional<Integer> taskOrder, Optional<String> choiceGroup, Optional<ResourceLocation> textureOverrideId) {
    public static final TaskBase EMPTY = new TaskBase(Optional.empty(), Optional.empty(), Optional.empty());

    public static final MapCodec<TaskBase> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("task_order").forGetter(TaskBase::taskOrder),
            Codec.STRING.optionalFieldOf("choice_group").forGetter(TaskBase::choiceGroup),
            ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(TaskBase::textureOverrideId)
    ).apply(i, TaskBase::new));
}
