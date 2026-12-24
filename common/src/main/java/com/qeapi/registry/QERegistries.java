package com.qeapi.registry;

import com.qeapi.QuestAPI;
import com.qeapi.quest.requirement.QuestRequirement;
import com.qeapi.quest.reward.QuestReward;
import com.qeapi.quest.task.QuestTask;

public final class QERegistries {

    private QERegistries() {}

    public static void init() {
        QuestAPI.LOGGER.debug("Registering Quest API types");

        QuestTask.registerBuiltInTypes();
        QuestRequirement.registerBuiltInTypes();
        com.qeapi.quest.condition.QuestCondition.registerBuiltInTypes();
        QuestReward.registerBuiltInTypes();
    }
}
