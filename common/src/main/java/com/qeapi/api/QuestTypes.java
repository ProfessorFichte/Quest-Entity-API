package com.qeapi.api;

import com.mojang.serialization.MapCodec;
import com.qeapi.quest.condition.QuestCondition;
import com.qeapi.quest.requirement.QuestRequirement;
import com.qeapi.quest.reward.QuestReward;
import com.qeapi.quest.task.QuestTask;
import net.minecraft.resources.ResourceLocation;

/**
 * Here other mods can register their own quest task, reward, requirement and condition types.
 * Register in common init so client and server both know the type, quests are synced with these codecs.
 * Lang keys: task.&lt;ns&gt;.&lt;id&gt;, reward.&lt;ns&gt;.&lt;id&gt;, requirement.&lt;ns&gt;.&lt;id&gt; (+ ".failure").
 */
public final class QuestTypes {
    private QuestTypes() {
    }

    public static <T extends QuestTask> void registerTask(ResourceLocation id, MapCodec<T> codec) {
        QuestTask.registerType(id, codec);
    }

    public static <T extends QuestReward> void registerReward(ResourceLocation id, MapCodec<T> codec) {
        QuestReward.registerType(id, codec);
    }

    public static <T extends QuestRequirement> void registerRequirement(ResourceLocation id, MapCodec<T> codec) {
        QuestRequirement.registerType(id, codec);
    }

    public static <T extends QuestCondition> void registerCondition(ResourceLocation id, MapCodec<T> codec) {
        QuestCondition.registerType(id, codec);
    }
}
