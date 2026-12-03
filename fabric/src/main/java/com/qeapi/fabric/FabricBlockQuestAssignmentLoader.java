package com.qeapi.fabric;

import com.qeapi.QuestAPI;
import com.qeapi.data.BlockQuestAssignmentLoader;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.List;

// Assignments load after quests and tags so references can be validated.
public class FabricBlockQuestAssignmentLoader extends BlockQuestAssignmentLoader
        implements IdentifiableResourceReloadListener {

    @Override
    public ResourceLocation getFabricId() {
        return QuestAPI.id("block_quest_assignment_loader");
    }

    @Override
    public Collection<ResourceLocation> getFabricDependencies() {
        return List.of(
                QuestAPI.id("quest_loader"),
                QuestAPI.id("entity_quest_tag_loader")
        );
    }
}
