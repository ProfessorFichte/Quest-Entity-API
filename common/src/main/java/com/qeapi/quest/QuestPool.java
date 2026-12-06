package com.qeapi.quest;

import net.minecraft.resources.ResourceLocation;

import java.util.*;

// Built at runtime from the quests a tag resolves to (see QuestManager.getQuestPoolFromTag), not loaded directly from JSON.
public class QuestPool {
    private final ResourceLocation id;
    private final Map<Integer, List<Quest>> questsByTier;

    public QuestPool(ResourceLocation id, Map<Integer, List<Quest>> questsByTier) {
        this.id = id;
        this.questsByTier = new HashMap<>(questsByTier);
    }

    // Tier order is set per giver now (PoolBehavior), the flag is ignored.
    @Deprecated
    public QuestPool(ResourceLocation id, boolean followQuestOrder, Map<Integer, List<Quest>> questsByTier) {
        this(id, questsByTier);
    }

    public static QuestPool fromQuests(ResourceLocation id, List<Quest> quests) {
        Map<Integer, List<Quest>> questsByTier = new HashMap<>();
        for (Quest quest : quests) {
            questsByTier.computeIfAbsent(quest.tier(), k -> new ArrayList<>()).add(quest);
        }
        return new QuestPool(id, questsByTier);
    }

    public ResourceLocation getId() {
        return id;
    }

    public Map<Integer, List<Quest>> getQuestsByTier() {
        return Collections.unmodifiableMap(questsByTier);
    }

    public Set<Integer> getAvailableTiers() {
        return questsByTier.keySet();
    }

    // Filtered by mod availability.
    public List<Quest> getQuestsForTier(int tier) {
        return questsByTier.getOrDefault(tier, List.of()).stream()
                .filter(Quest::isModLoaded)
                .toList();
    }

    // Unfiltered by mod-loaded status, for admin/debug tooling.
    public List<Quest> getAllQuests() {
        List<Quest> all = new ArrayList<>();
        for (List<Quest> tierQuests : questsByTier.values()) {
            all.addAll(tierQuests);
        }
        return all;
    }
}
