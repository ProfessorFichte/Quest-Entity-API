package com.qeapi.datagen;

import com.qeapi.QuestAPI;
import com.qeapi.data.MarkerTextureOverrides;
import net.minecraft.data.PackOutput;

// attaches a quest pool tag to an entity type so it's offered without any code on the entity itself; pools referenced here come from ExampleQuestProvider
public class ExampleAssignmentProvider extends AssignmentProvider {

    public ExampleAssignmentProvider(PackOutput output) {
        super(output, "quest_api");
    }

    @Override
    protected void addAssignments() {
        // forces overworld text on for this assignment regardless of the global config, with its own override text
        assign("villager_overworld_text_test", "minecraft:villager")
                .questPool("quest_api:overworld_text_test")
                .questChance(0.25)
                .overworldMessage(java.util.Optional.of(true),
                        java.util.Optional.of("quest.quest_api.overworld_text_test.assignment_available"),
                        java.util.Optional.empty())
                .add();

        // quest_marker_texture_override, assignment level - swaps the grey "active" marker for the
        // enraged one, beaten by a quest's own override (see the quest_marker_texture_test pool)
        assign("villager_marker_texture_test", "minecraft:villager")
                .questPool("quest_api:quest_marker_texture_test")
                .villagerProfession("mason")
                .markerTextureOverride(new MarkerTextureOverrides(
                        java.util.Optional.empty(),
                        java.util.Optional.of(QuestAPI.id("textures/gui/marker/quest_entity_enraged.png")),
                        java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty()))
                .add();

        // tier_gating free + rotating: 3 quests out of pool_behavior_test, new set every 2 days
        assign("trader_pool_behavior_test", "minecraft:wandering_trader")
                .questPool("quest_api:pool_behavior_test")
                .tierGating(com.qeapi.quest.PoolBehavior.TierGating.FREE)
                .rotating(3, 2)
                .add();
    }
}
