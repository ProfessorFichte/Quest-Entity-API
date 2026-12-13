package com.qeapi.data;

import com.qeapi.QuestAPI;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.util.*;

public final class EntityQuestAssignmentManager {

    private static final List<EntityQuestAssignment> ASSIGNMENTS = new ArrayList<>();
    private static final Map<ResourceLocation, List<EntityQuestAssignment>> BY_ENTITY_TYPE = new HashMap<>();

    private EntityQuestAssignmentManager() {}

    public static void clear() {
        ASSIGNMENTS.clear();
        BY_ENTITY_TYPE.clear();
        QuestAPI.LOGGER.debug("Cleared entity quest assignments");
    }

    public static void register(EntityQuestAssignment assignment) {
        ASSIGNMENTS.add(assignment);
        BY_ENTITY_TYPE.computeIfAbsent(assignment.entityId(), k -> new ArrayList<>()).add(assignment);
        QuestAPI.LOGGER.debug("Registered entity quest assignment for {} -> {}",
                assignment.entityId(), assignment.questPools());
    }

    public static List<EntityQuestAssignment> getAssignmentsForEntity(ResourceLocation entityTypeId) {
        return BY_ENTITY_TYPE.getOrDefault(entityTypeId, List.of());
    }

    public static Optional<EntityQuestAssignment> findVillagerAssignment(
            String biomeType, String profession, RandomSource random) {

        QuestAPI.LOGGER.debug("[AssignmentManager] findVillagerAssignment called: biome={}, profession={}", biomeType, profession);

        ResourceLocation villagerId = ResourceLocation.parse("minecraft:villager");
        List<EntityQuestAssignment> assignments = BY_ENTITY_TYPE.get(villagerId);

        if (assignments == null || assignments.isEmpty()) {
            QuestAPI.LOGGER.debug("[AssignmentManager] No villager assignments registered!");
            return Optional.empty();
        }

        QuestAPI.LOGGER.debug("[AssignmentManager] Total villager assignments: {}", assignments.size());
        for (int i = 0; i < assignments.size(); i++) {
            var a = assignments.get(i);
            QuestAPI.LOGGER.debug("[AssignmentManager]   [{}] pool={}, chance={}, villagerData={}",
                    i, a.questPools(), a.questChance(), a.villagerData());
        }

        List<EntityQuestAssignment> matching = new ArrayList<>();
        for (EntityQuestAssignment a : assignments) {
            boolean matches;
            if (a.villagerData().isPresent()) {
                var matcher = a.villagerData().get();
                matches = matcher.matches(biomeType, profession);
                QuestAPI.LOGGER.debug("[AssignmentManager] Checking assignment {} against biome={}, profession={}: matches={}",
                        a.questPools(), biomeType, profession, matches);
                QuestAPI.LOGGER.debug("[AssignmentManager]   Matcher: biomeType={}, profession={}",
                        matcher.biomeType(), matcher.profession());
            } else {
                matches = true;
                QuestAPI.LOGGER.debug("[AssignmentManager] Assignment {} has no villager_data, matches all", a.questPools());
            }
            if (matches) {
                matching.add(a);
            }
        }

        QuestAPI.LOGGER.debug("[AssignmentManager] Found {} matching assignments", matching.size());

        if (matching.isEmpty()) {
            QuestAPI.LOGGER.debug("[AssignmentManager] No matching assignments found!");
            return Optional.empty();
        }

        List<EntityQuestAssignment> sorted = new ArrayList<>(matching);
        sorted.sort((a, b) -> {
            int aSpecificity = getSpecificity(a);
            int bSpecificity = getSpecificity(b);
            return Integer.compare(bSpecificity, aSpecificity);
        });

        int highestSpecificity = getSpecificity(sorted.get(0));

        List<EntityQuestAssignment> mostSpecific = sorted.stream()
                .filter(a -> getSpecificity(a) == highestSpecificity)
                .toList();

        QuestAPI.LOGGER.debug("[AssignmentManager] Found {} most specific assignments (specificity={})",
                mostSpecific.size(), highestSpecificity);
        for (var a : mostSpecific) {
            QuestAPI.LOGGER.debug("[AssignmentManager]   Most specific: pool={}, chance={}", a.questPools(), a.questChance());
        }

        return rollDecisionPool(mostSpecific, random);
    }

    // Each candidate rolls its own quest_chance into a decision pool, then one is picked uniformly,
    // so several mods' assignments on one entity all get a fair shot.
    private static Optional<EntityQuestAssignment> rollDecisionPool(List<EntityQuestAssignment> candidates, RandomSource random) {
        List<EntityQuestAssignment> pool = new ArrayList<>();
        for (EntityQuestAssignment a : candidates) {
            double roll = random.nextDouble();
            boolean entered = roll < a.questChance();
            QuestAPI.LOGGER.debug("[AssignmentManager] Decision pool roll for {}: {} vs threshold {} ({}%) -> {}",
                    a.questPools(), roll, a.questChance(), a.questChance() * 100, entered ? "entered" : "skipped");
            if (entered) {
                pool.add(a);
            }
        }

        if (pool.isEmpty()) {
            QuestAPI.LOGGER.debug("[AssignmentManager] Decision pool empty after chance rolls - no assignment selected");
            return Optional.empty();
        }

        EntityQuestAssignment selected = pool.size() > 1 ? pool.get(random.nextInt(pool.size())) : pool.get(0);
        QuestAPI.LOGGER.debug("[AssignmentManager] Selected {} from a decision pool of {}", selected.questPools(), pool.size());
        return Optional.of(selected);
    }

    public static Optional<EntityQuestAssignment> findEntityAssignment(
            ResourceLocation entityTypeId, RandomSource random) {

        List<EntityQuestAssignment> assignments = BY_ENTITY_TYPE.get(entityTypeId);

        if (assignments == null || assignments.isEmpty()) {
            return Optional.empty();
        }

        List<EntityQuestAssignment> nonVillagerAssignments = assignments.stream()
                .filter(a -> a.villagerData().isEmpty())
                .toList();

        if (nonVillagerAssignments.isEmpty()) {
            return Optional.empty();
        }

        return rollDecisionPool(nonVillagerAssignments, random);
    }

    private static int getSpecificity(EntityQuestAssignment assignment) {
        if (assignment.villagerData().isEmpty()) {
            return 0;
        }

        EntityQuestAssignment.VillagerMatcher matcher = assignment.villagerData().get();
        int specificity = 0;
        if (matcher.biomeType().isPresent()) specificity++;
        if (matcher.profession().isPresent()) specificity++;
        return specificity;
    }

    public static int getAssignmentCount() {
        return ASSIGNMENTS.size();
    }

    public static void logSummary() {
        QuestAPI.LOGGER.debug("Loaded {} entity quest assignments for {} entity types",
                ASSIGNMENTS.size(), BY_ENTITY_TYPE.size());
    }
}
