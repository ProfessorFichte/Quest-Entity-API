package com.qeapi.data;

import com.qeapi.QuestAPI;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Manages block quest assignments loaded from data files, indexed by block id.
public final class BlockQuestAssignmentManager {

    private static final List<BlockQuestAssignment> ASSIGNMENTS = new ArrayList<>();
    private static final Map<ResourceLocation, List<BlockQuestAssignment>> BY_BLOCK = new HashMap<>();

    private BlockQuestAssignmentManager() {}

    public static void clear() {
        ASSIGNMENTS.clear();
        BY_BLOCK.clear();
        QuestAPI.LOGGER.debug("Cleared block quest assignments");
    }

    public static void register(BlockQuestAssignment assignment) {
        ASSIGNMENTS.add(assignment);
        BY_BLOCK.computeIfAbsent(assignment.blockId(), k -> new ArrayList<>()).add(assignment);
        QuestAPI.LOGGER.debug("Registered block quest assignment for {} -> {}",
                assignment.blockId(), assignment.questPools());
    }

    public static List<BlockQuestAssignment> getAssignmentsForBlock(ResourceLocation blockId) {
        return BY_BLOCK.getOrDefault(blockId, List.of());
    }

    public static int getAssignmentCount() {
        return ASSIGNMENTS.size();
    }

    public static void logSummary() {
        QuestAPI.LOGGER.debug("Loaded {} block quest assignments for {} block types",
                ASSIGNMENTS.size(), BY_BLOCK.size());
    }
}
