package com.qeapi.testing;

import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;

// Dev-only entity for testing the QuestEntity interface. Never registered in a release build.
// It only hands out quests during the day, so canProvideQuests can be checked in game.
public class TestQuestGiver extends Villager implements QuestEntity {

    public static final ResourceLocation ID = QuestAPI.id("test_quest_giver");
    public static final ResourceLocation QUEST_POOL = QuestAPI.id("apprentice_basics");

    // null outside a dev environment
    public static EntityType<TestQuestGiver> TYPE;

    public TestQuestGiver(EntityType<? extends Villager> type, Level level) {
        super(type, level);
    }

    public static EntityType<TestQuestGiver> createType() {
        TYPE = EntityType.Builder.<TestQuestGiver>of(TestQuestGiver::new, MobCategory.MISC)
                .sized(0.6f, 1.95f)
                .clientTrackingRange(10)
                .build(ID.toString());
        return TYPE;
    }

    @Override
    public ResourceLocation getQuestPoolId() {
        return QUEST_POOL;
    }

    @Override
    public boolean canProvideQuests() {
        return level().isDay();
    }

    @Override
    public int getQuestInteractionPriority() {
        return 1;
    }
}
