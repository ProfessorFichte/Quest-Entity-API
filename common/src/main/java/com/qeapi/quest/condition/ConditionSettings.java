package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** The fields every condition has. Flat in the JSON, add {@link #MAP_CODEC} to the codec of your condition. */
public record ConditionSettings(boolean startOnAccept, boolean stopWhenTasksDone, Optional<ResourceLocation> textureOverrideId) {

    public static final ConditionSettings DEFAULT = new ConditionSettings(true, true, Optional.empty());

    public static final MapCodec<ConditionSettings> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.BOOL.optionalFieldOf("start_on_accept", true).forGetter(ConditionSettings::startOnAccept),
                    Codec.BOOL.optionalFieldOf("stop_when_tasks_done", true).forGetter(ConditionSettings::stopWhenTasksDone),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(ConditionSettings::textureOverrideId)
            ).apply(instance, ConditionSettings::new)
    );

    /** Only counts from the first progress on any task. */
    public ConditionSettings startWithFirstProgress() {
        return new ConditionSettings(false, stopWhenTasksDone, textureOverrideId);
    }

    /** Keeps counting after all tasks are done, until the rewards are claimed. */
    public ConditionSettings untilClaimed() {
        return new ConditionSettings(startOnAccept, false, textureOverrideId);
    }

    public ConditionSettings withTexture(ResourceLocation texture) {
        return new ConditionSettings(startOnAccept, stopWhenTasksDone, Optional.of(texture));
    }
}
