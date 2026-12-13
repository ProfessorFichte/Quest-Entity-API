package com.qeapi.data;

import com.qeapi.QuestAPI;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestPool;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public final class QuestManager {

    private static final Map<ResourceLocation, Quest> QUESTS = new HashMap<>();
    private static final Map<ResourceLocation, EntityQuestTag> ENTITY_QUEST_TAGS = new HashMap<>();
    private static final Map<ResourceLocation, Optional<QuestPool>> TAG_POOL_CACHE = new HashMap<>();

    private QuestManager() {}

    public static void clear() {
        QUESTS.clear();
        TAG_POOL_CACHE.clear();
        QuestAPI.LOGGER.debug("Cleared quest data");
    }

    public static void clearTags() {
        ENTITY_QUEST_TAGS.clear();
        TAG_POOL_CACHE.clear();
        QuestAPI.LOGGER.debug("Cleared entity quest tags");
    }

    public static void registerQuest(Quest quest) {
        QUESTS.put(quest.id(), quest);
        TAG_POOL_CACHE.clear();
        QuestAPI.LOGGER.debug("Registered quest: {}", quest.id());
    }

    public static Optional<Quest> getQuest(ResourceLocation id) {
        return Optional.ofNullable(QUESTS.get(id));
    }

    public static Collection<Quest> getAllQuests() {
        return Collections.unmodifiableCollection(QUESTS.values());
    }

    public static void logSummary() {
        QuestAPI.LOGGER.debug("Loaded {} quests, {} entity quest tags",
                QUESTS.size(), ENTITY_QUEST_TAGS.size());
    }

    public static void registerEntityQuestTag(EntityQuestTag tag) {
        ENTITY_QUEST_TAGS.put(tag.getId(), tag);
        TAG_POOL_CACHE.clear();
        QuestAPI.LOGGER.debug("Registered entity quest tag: {}", tag.getId());
    }

    public static Optional<EntityQuestTag> getEntityQuestTag(ResourceLocation id) {
        return Optional.ofNullable(ENTITY_QUEST_TAGS.get(id));
    }

    public static boolean hasEntityQuestTag(ResourceLocation id) {
        return ENTITY_QUEST_TAGS.containsKey(id);
    }

    public static Collection<EntityQuestTag> getAllEntityQuestTags() {
        return Collections.unmodifiableCollection(ENTITY_QUEST_TAGS.values());
    }

    public static Optional<QuestPool> getQuestPoolFromTag(ResourceLocation tagId) {
        return TAG_POOL_CACHE.computeIfAbsent(tagId, QuestManager::buildQuestPoolFromTag);
    }

    private static final String SINGLE_QUEST_PREFIX = "single_quest/";

    /**
     * Pool id that resolves to just this one quest, without its requirements, group or line.
     * Works like any other pool id, so a giver can keep it across saves and reloads.
     */
    public static ResourceLocation singleQuestPoolId(ResourceLocation questId) {
        return QuestAPI.id(SINGLE_QUEST_PREFIX + questId.getNamespace() + "/" + questId.getPath());
    }

    public static boolean isSingleQuestPool(ResourceLocation poolId) {
        return poolId.getNamespace().equals(QuestAPI.MOD_ID) && poolId.getPath().startsWith(SINGLE_QUEST_PREFIX);
    }

    private static Optional<QuestPool> buildSingleQuestPool(ResourceLocation poolId) {
        String[] parts = poolId.getPath().substring(SINGLE_QUEST_PREFIX.length()).split("/", 2);
        if (parts.length < 2) return Optional.empty();
        return getQuest(ResourceLocation.fromNamespaceAndPath(parts[0], parts[1]))
                .map(quest -> QuestPool.fromQuests(poolId, List.of(quest.withoutGates())));
    }

    private static Optional<QuestPool> buildQuestPoolFromTag(ResourceLocation tagId) {
        if (isSingleQuestPool(tagId)) return buildSingleQuestPool(tagId);
        List<Quest> quests = resolveTagToQuests(tagId, new HashSet<>());
        if (quests.isEmpty()) {
            QuestAPI.LOGGER.warn("[QuestManager] Tag {} resolved to no quests!", tagId);
            return Optional.empty();
        }
        return Optional.of(QuestPool.fromQuests(tagId, quests));
    }

    private static List<Quest> resolveTagToQuests(ResourceLocation tagId, Set<ResourceLocation> visited) {
        if (!visited.add(tagId)) {
            QuestAPI.LOGGER.warn("[QuestManager] Circular tag reference detected involving {}", tagId);
            return List.of();
        }

        Optional<EntityQuestTag> tagOpt = getEntityQuestTag(tagId);
        if (tagOpt.isEmpty()) {
            QuestAPI.LOGGER.warn("[QuestManager] Tag {} not found! Available tags: {}",
                    tagId, ENTITY_QUEST_TAGS.keySet());
            return List.of();
        }

        EntityQuestTag tag = tagOpt.get();
        List<Quest> result = new ArrayList<>();

        for (ResourceLocation questId : tag.getQuestIds()) {
            getQuest(questId).ifPresentOrElse(result::add,
                    () -> QuestAPI.LOGGER.warn("[QuestManager] Quest {} referenced in tag {} does not exist!",
                            questId, tagId));
        }

        for (ResourceLocation nestedTagId : tag.getReferencedTags()) {
            result.addAll(resolveTagToQuests(nestedTagId, visited));
        }

        return result;
    }

    public static void debugPrintAll() {
        QuestAPI.LOGGER.debug("=== QuestManager Debug Info ===");
        QuestAPI.LOGGER.debug("Registered quests ({}):", QUESTS.size());
        for (ResourceLocation questId : QUESTS.keySet()) {
            QuestAPI.LOGGER.debug("  - {} (tier {})", questId, QUESTS.get(questId).tier());
        }
        QuestAPI.LOGGER.debug("Registered entity quest tags ({}):", ENTITY_QUEST_TAGS.size());
        for (ResourceLocation tagId : ENTITY_QUEST_TAGS.keySet()) {
            EntityQuestTag tag = ENTITY_QUEST_TAGS.get(tagId);
            QuestAPI.LOGGER.debug("  - {} -> quests: {}", tagId, tag.getQuestIds());
        }
        QuestAPI.LOGGER.debug("=== End Debug Info ===");
    }
}
