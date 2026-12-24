package com.qeapi.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.qeapi.QuestAPI;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Map;

public class BlockQuestAssignmentLoader extends SimpleJsonResourceReloadListener {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String DIRECTORY = "block_quest_assignment";

    public BlockQuestAssignmentLoader() {
        super(GSON, DIRECTORY);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> jsons, ResourceManager resourceManager, ProfilerFiller profiler) {
        QuestAPI.LOGGER.debug("[BlockAssignmentLoader] Loading block quest assignments...");

        BlockQuestAssignmentManager.clear();

        int successCount = 0;
        int failCount = 0;

        for (Map.Entry<ResourceLocation, JsonElement> entry : jsons.entrySet()) {
            ResourceLocation id = entry.getKey();
            JsonElement json = entry.getValue();

            if (QuestLoader.isDisabled(json)) {
                QuestAPI.LOGGER.debug("[BlockAssignmentLoader] {} is disabled by an empty file", id);
                continue;
            }

            try {
                var result = BlockQuestAssignment.CODEC.parse(JsonOps.INSTANCE, json);

                if (result.result().isPresent()) {
                    BlockQuestAssignment assignment = result.result().get();

                    if (assignment.questPools().isEmpty()) {
                        QuestAPI.LOGGER.debug("[BlockAssignmentLoader] {} is disabled by an empty quest_pool", id);
                        continue;
                    }

                    for (String questPoolRef : assignment.questPools()) {
                        if (questPoolRef == null || questPoolRef.isEmpty()) {
                            continue;
                        }

                        ResourceLocation tagId = ResourceLocation.parse(questPoolRef);
                        if (!QuestManager.hasEntityQuestTag(tagId)) {
                            QuestAPI.LOGGER.warn("[BlockAssignmentLoader] Assignment {} references non-existent tag: {}. " +
                                            "Expected: data/{}/tags/quests/{}.json",
                                    id, tagId, tagId.getNamespace(), tagId.getPath());
                        }
                    }

                    BlockQuestAssignmentManager.register(assignment);
                    successCount++;

                    QuestAPI.LOGGER.debug("[BlockAssignmentLoader] Loaded assignment: {} -> block={}, pool={}",
                            id, assignment.blockId(), assignment.questPools());
                } else {
                    String error = result.error().map(e -> e.message()).orElse("Unknown error");
                    QuestAPI.LOGGER.error("[BlockAssignmentLoader] Failed to parse {}: {}", id, error);
                    failCount++;
                }
            } catch (Exception e) {
                QuestAPI.LOGGER.error("[BlockAssignmentLoader] Exception loading {}: {}", id, e.getMessage());
                failCount++;
            }
        }

        BlockQuestAssignmentManager.logSummary();
        QuestAPI.LOGGER.debug("[BlockAssignmentLoader] Loaded {} block quest assignments ({} failed)", successCount, failCount);
    }

    public static ResourceLocation getId() {
        return QuestAPI.id("block_quest_assignment_loader");
    }
}
