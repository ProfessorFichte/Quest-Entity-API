package com.qeapi.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.quest.QuestProgress;
import com.qeapi.util.EntityNameResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;

import java.util.*;

public class PlayerQuestData {
    private final Map<UUID, QuestProgress> entityProgress;

    // Deliberately not cleared with entityProgress, otherwise accepting and dismissing repeatedly farms duplicate maps.
    private final Set<String> mapsGranted;

    private final Map<UUID, QuestGiverLocation> entityLocations;

    private final Map<UUID, DeliveryTargets> deliveryTargets;

    public record DeliveryTargets(List<UUID> pending, List<UUID> delivered) {
        static final DeliveryTargets EMPTY = new DeliveryTargets(List.of(), List.of());

        private static final Codec<DeliveryTargets> RECORD_CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("pending", List.of()).forGetter(DeliveryTargets::pending),
                        UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("delivered", List.of()).forGetter(DeliveryTargets::delivered)
                ).apply(instance, DeliveryTargets::new)
        );

        public static final Codec<DeliveryTargets> CODEC = Codec.withAlternative(RECORD_CODEC, UUIDUtil.STRING_CODEC,
                target -> new DeliveryTargets(List.of(target), List.of()));

        boolean knows(UUID target) {
            return pending.contains(target) || delivered.contains(target);
        }
    }

    private final Map<UUID, Map<Integer, Set<ResourceLocation>>> visitedBiomes;

    // Not cleared with entityProgress: resolvedLines must survive a line quest's completion/dismissal.
    private final Map<UUID, LineSelectionState> lineSelections;

    private final Map<ResourceLocation, CompletedQuestRecord> completedQuestHistory;
    private static final int MAX_COMPLETED_HISTORY = 2000;

    // Never trimmed, unlike completedQuestHistory, so pool-completion checks stay valid.
    private final Set<ResourceLocation> claimedQuests;

    private Collection<FavoriteQuestRef> favoriteQuests;

    private Optional<FavoriteQuestRef> trackedQuest = Optional.empty();
    private final List<CompletedQuestRecord> failedQuests = new ArrayList<>();

    public record FavoriteQuestRef(UUID giverUuid, ResourceLocation questId) {
        public static final Codec<FavoriteQuestRef> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        UUIDUtil.STRING_CODEC.fieldOf("giver_uuid").forGetter(FavoriteQuestRef::giverUuid),
                        ResourceLocation.CODEC.fieldOf("quest_id").forGetter(FavoriteQuestRef::questId)
                ).apply(instance, FavoriteQuestRef::new)
        );
    }

    public record LineSelectionState(Optional<String> activeLine, Set<String> resolvedLines,
                                      Set<ResourceLocation> claimedRoots, Set<ResourceLocation> acceptedRoots) {
        public static final Codec<LineSelectionState> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        Codec.STRING.optionalFieldOf("active_line").forGetter(LineSelectionState::activeLine),
                        Codec.STRING.listOf().optionalFieldOf("resolved_lines", List.of())
                                .forGetter(state -> new ArrayList<>(state.resolvedLines)),
                        ResourceLocation.CODEC.listOf().optionalFieldOf("claimed_roots", List.of())
                                .forGetter(state -> new ArrayList<>(state.claimedRoots)),
                        ResourceLocation.CODEC.listOf().optionalFieldOf("accepted_roots", List.of())
                                .forGetter(state -> new ArrayList<>(state.acceptedRoots))
                ).apply(instance, (activeLine, resolvedLines, claimedRoots, acceptedRoots) ->
                        new LineSelectionState(activeLine, new HashSet<>(resolvedLines), new HashSet<>(claimedRoots),
                                new HashSet<>(acceptedRoots)))
        );

        public static LineSelectionState empty() {
            return new LineSelectionState(Optional.empty(), Set.of(), Set.of(), Set.of());
        }

        public LineSelectionState withActiveLine(String lineId) {
            return new LineSelectionState(Optional.of(lineId), resolvedLines, claimedRoots, acceptedRoots);
        }

        public LineSelectionState withoutActiveLine() {
            return new LineSelectionState(Optional.empty(), resolvedLines, claimedRoots, acceptedRoots);
        }

        public LineSelectionState withResolvedLine(String lineId) {
            Set<String> newResolved = new HashSet<>(resolvedLines);
            newResolved.add(lineId);
            return new LineSelectionState(Optional.empty(), newResolved, claimedRoots, acceptedRoots);
        }

        public LineSelectionState withClaimedRoot(ResourceLocation rootQuestId) {
            Set<ResourceLocation> newClaimedRoots = new HashSet<>(claimedRoots);
            newClaimedRoots.add(rootQuestId);
            return new LineSelectionState(activeLine, resolvedLines, newClaimedRoots, acceptedRoots);
        }

        public LineSelectionState withAcceptedRoot(ResourceLocation rootQuestId) {
            Set<ResourceLocation> newAcceptedRoots = new HashSet<>(acceptedRoots);
            newAcceptedRoots.add(rootQuestId);
            return new LineSelectionState(activeLine, resolvedLines, claimedRoots, newAcceptedRoots);
        }

        public LineSelectionState withoutAcceptedRoot(ResourceLocation rootQuestId) {
            Set<ResourceLocation> newAcceptedRoots = new HashSet<>(acceptedRoots);
            newAcceptedRoots.remove(rootQuestId);
            return new LineSelectionState(activeLine, resolvedLines, claimedRoots, newAcceptedRoots);
        }

        public LineSelectionState copy() {
            return new LineSelectionState(activeLine, new HashSet<>(resolvedLines), new HashSet<>(claimedRoots),
                    new HashSet<>(acceptedRoots));
        }
    }

    public record QuestGiverLocation(ResourceLocation entityType, ResourceLocation dimension, BlockPos pos,
                                      String displayName, Optional<ResourceLocation> villagerProfession) {
        public static final Codec<QuestGiverLocation> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        ResourceLocation.CODEC.fieldOf("entity_type").forGetter(QuestGiverLocation::entityType),
                        ResourceLocation.CODEC.fieldOf("dimension").forGetter(QuestGiverLocation::dimension),
                        BlockPos.CODEC.fieldOf("pos").forGetter(QuestGiverLocation::pos),
                        Codec.STRING.optionalFieldOf("display_name", "").forGetter(QuestGiverLocation::displayName),
                        ResourceLocation.CODEC.optionalFieldOf("villager_profession").forGetter(QuestGiverLocation::villagerProfession)
                ).apply(instance, QuestGiverLocation::new)
        );

        public static QuestGiverLocation of(Entity entity) {
            Optional<ResourceLocation> profession = Optional.empty();
            if (entity instanceof Villager villager && villager.getVillagerData().getProfession() != VillagerProfession.NONE) {
                profession = Optional.ofNullable(BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession()));
            }
            return new QuestGiverLocation(
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    entity.level().dimension().location(),
                    entity.blockPosition(),
                    EntityNameResolver.resolve(entity),
                    profession
            );
        }
    }

    public record CompletedQuestRecord(
            ResourceLocation questId,
            UUID giverUuid,
            QuestGiverLocation giverLocation,
            int tier,
            long completedAtMillis
    ) {
        public static final Codec<CompletedQuestRecord> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        ResourceLocation.CODEC.fieldOf("quest_id").forGetter(CompletedQuestRecord::questId),
                        UUIDUtil.STRING_CODEC.fieldOf("giver_uuid").forGetter(CompletedQuestRecord::giverUuid),
                        QuestGiverLocation.CODEC.fieldOf("giver_location").forGetter(CompletedQuestRecord::giverLocation),
                        Codec.INT.fieldOf("tier").forGetter(CompletedQuestRecord::tier),
                        Codec.LONG.fieldOf("completed_at").forGetter(CompletedQuestRecord::completedAtMillis)
                ).apply(instance, CompletedQuestRecord::new)
        );
    }

    private static final Codec<Set<ResourceLocation>> BIOME_SET_CODEC = ResourceLocation.CODEC.listOf()
            .xmap(HashSet::new, ArrayList::new);

    private static final Codec<Map<Integer, Set<ResourceLocation>>> TASK_VISITED_BIOMES_CODEC =
            Codec.unboundedMap(Codec.STRING, BIOME_SET_CODEC).xmap(
                    stringMap -> {
                        Map<Integer, Set<ResourceLocation>> intMap = new HashMap<>();
                        stringMap.forEach((k, v) -> intMap.put(Integer.parseInt(k), v));
                        return intMap;
                    },
                    intMap -> {
                        Map<String, Set<ResourceLocation>> stringMap = new HashMap<>();
                        intMap.forEach((k, v) -> stringMap.put(String.valueOf(k), v));
                        return stringMap;
                    }
            );

    public static final Codec<PlayerQuestData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.unboundedMap(UUIDUtil.STRING_CODEC, QuestProgress.CODEC)
                            .optionalFieldOf("entity_progress", Map.of())
                            .forGetter(d -> d.entityProgress),
                    Codec.STRING.listOf().optionalFieldOf("maps_granted", List.of())
                            .forGetter(d -> new ArrayList<>(d.mapsGranted)),
                    Codec.unboundedMap(UUIDUtil.STRING_CODEC, QuestGiverLocation.CODEC)
                            .optionalFieldOf("entity_locations", Map.of())
                            .forGetter(d -> d.entityLocations),
                    Codec.unboundedMap(UUIDUtil.STRING_CODEC, DeliveryTargets.CODEC)
                            .optionalFieldOf("delivery_targets", Map.of())
                            .forGetter(d -> d.deliveryTargets),
                    Codec.unboundedMap(UUIDUtil.STRING_CODEC, TASK_VISITED_BIOMES_CODEC)
                            .optionalFieldOf("visited_biomes", Map.of())
                            .forGetter(d -> d.visitedBiomes),
                    Codec.unboundedMap(UUIDUtil.STRING_CODEC, LineSelectionState.CODEC)
                            .optionalFieldOf("line_selections", Map.of())
                            .forGetter(d -> d.lineSelections),
                    Codec.unboundedMap(ResourceLocation.CODEC, CompletedQuestRecord.CODEC)
                            .optionalFieldOf("completed_quest_history", Map.of())
                            .forGetter(d -> d.completedQuestHistory),
                    FavoriteQuestRef.CODEC.listOf().optionalFieldOf("favorite_quests", List.of())
                            .forGetter(d -> new ArrayList<>(d.favoriteQuests)),
                    ResourceLocation.CODEC.listOf().optionalFieldOf("claimed_quests", List.of())
                            .forGetter(d -> new ArrayList<>(d.claimedQuests)),
                    FavoriteQuestRef.CODEC.optionalFieldOf("tracked_quest")
                            .forGetter(d -> d.trackedQuest),
                    CompletedQuestRecord.CODEC.listOf().optionalFieldOf("failed_quests", List.of())
                            .forGetter(PlayerQuestData::getFailedQuests)
            ).apply(instance, PlayerQuestData::new)
    );

    public PlayerQuestData() {
        this.entityProgress = new HashMap<>();
        this.mapsGranted = new HashSet<>();
        this.entityLocations = new HashMap<>();
        this.deliveryTargets = new HashMap<>();
        this.visitedBiomes = new HashMap<>();
        this.lineSelections = new HashMap<>();
        this.completedQuestHistory = new LinkedHashMap<>();
        this.favoriteQuests = new LinkedHashSet<>();
        this.claimedQuests = new HashSet<>();
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress) {
        this.entityProgress = new HashMap<>(entityProgress);
        this.mapsGranted = new HashSet<>();
        this.entityLocations = new HashMap<>();
        this.deliveryTargets = new HashMap<>();
        this.visitedBiomes = new HashMap<>();
        this.lineSelections = new HashMap<>();
        this.completedQuestHistory = new LinkedHashMap<>();
        this.favoriteQuests = new LinkedHashSet<>();
        this.claimedQuests = new HashSet<>();
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress, List<String> mapsGranted) {
        this.entityProgress = new HashMap<>(entityProgress);
        this.mapsGranted = new HashSet<>(mapsGranted);
        this.entityLocations = new HashMap<>();
        this.deliveryTargets = new HashMap<>();
        this.visitedBiomes = new HashMap<>();
        this.lineSelections = new HashMap<>();
        this.completedQuestHistory = new LinkedHashMap<>();
        this.favoriteQuests = new LinkedHashSet<>();
        this.claimedQuests = new HashSet<>();
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress, List<String> mapsGranted,
                            Map<UUID, QuestGiverLocation> entityLocations) {
        this.entityProgress = new HashMap<>(entityProgress);
        this.mapsGranted = new HashSet<>(mapsGranted);
        this.entityLocations = new HashMap<>(entityLocations);
        this.deliveryTargets = new HashMap<>();
        this.visitedBiomes = new HashMap<>();
        this.lineSelections = new HashMap<>();
        this.completedQuestHistory = new LinkedHashMap<>();
        this.favoriteQuests = new LinkedHashSet<>();
        this.claimedQuests = new HashSet<>();
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress, List<String> mapsGranted,
                            Map<UUID, QuestGiverLocation> entityLocations, Map<UUID, DeliveryTargets> deliveryTargets) {
        this.entityProgress = new HashMap<>(entityProgress);
        this.mapsGranted = new HashSet<>(mapsGranted);
        this.entityLocations = new HashMap<>(entityLocations);
        this.deliveryTargets = new HashMap<>(deliveryTargets);
        this.visitedBiomes = new HashMap<>();
        this.lineSelections = new HashMap<>();
        this.completedQuestHistory = new LinkedHashMap<>();
        this.favoriteQuests = new LinkedHashSet<>();
        this.claimedQuests = new HashSet<>();
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress, List<String> mapsGranted,
                            Map<UUID, QuestGiverLocation> entityLocations, Map<UUID, DeliveryTargets> deliveryTargets,
                            Map<UUID, Map<Integer, Set<ResourceLocation>>> visitedBiomes) {
        this.entityProgress = new HashMap<>(entityProgress);
        this.mapsGranted = new HashSet<>(mapsGranted);
        this.entityLocations = new HashMap<>(entityLocations);
        this.deliveryTargets = new HashMap<>(deliveryTargets);
        this.visitedBiomes = new HashMap<>(visitedBiomes);
        this.lineSelections = new HashMap<>();
        this.completedQuestHistory = new LinkedHashMap<>();
        this.favoriteQuests = new LinkedHashSet<>();
        this.claimedQuests = new HashSet<>();
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress, List<String> mapsGranted,
                            Map<UUID, QuestGiverLocation> entityLocations, Map<UUID, DeliveryTargets> deliveryTargets,
                            Map<UUID, Map<Integer, Set<ResourceLocation>>> visitedBiomes,
                            Map<UUID, LineSelectionState> lineSelections) {
        this.entityProgress = new HashMap<>(entityProgress);
        this.mapsGranted = new HashSet<>(mapsGranted);
        this.entityLocations = new HashMap<>(entityLocations);
        this.deliveryTargets = new HashMap<>(deliveryTargets);
        this.visitedBiomes = new HashMap<>(visitedBiomes);
        this.lineSelections = new HashMap<>(lineSelections);
        this.completedQuestHistory = new LinkedHashMap<>();
        this.favoriteQuests = new LinkedHashSet<>();
        this.claimedQuests = new HashSet<>();
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress, List<String> mapsGranted,
                            Map<UUID, QuestGiverLocation> entityLocations, Map<UUID, DeliveryTargets> deliveryTargets,
                            Map<UUID, Map<Integer, Set<ResourceLocation>>> visitedBiomes,
                            Map<UUID, LineSelectionState> lineSelections,
                            Map<ResourceLocation, CompletedQuestRecord> completedQuestHistory) {
        this(entityProgress, mapsGranted, entityLocations, deliveryTargets, visitedBiomes, lineSelections,
                completedQuestHistory, List.of());
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress, List<String> mapsGranted,
                            Map<UUID, QuestGiverLocation> entityLocations, Map<UUID, DeliveryTargets> deliveryTargets,
                            Map<UUID, Map<Integer, Set<ResourceLocation>>> visitedBiomes,
                            Map<UUID, LineSelectionState> lineSelections,
                            Map<ResourceLocation, CompletedQuestRecord> completedQuestHistory,
                            Collection<FavoriteQuestRef> favoriteQuests) {
        this(entityProgress, mapsGranted, entityLocations, deliveryTargets, visitedBiomes, lineSelections,
                completedQuestHistory, favoriteQuests, List.of());
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress, List<String> mapsGranted,
                            Map<UUID, QuestGiverLocation> entityLocations, Map<UUID, DeliveryTargets> deliveryTargets,
                            Map<UUID, Map<Integer, Set<ResourceLocation>>> visitedBiomes,
                            Map<UUID, LineSelectionState> lineSelections,
                            Map<ResourceLocation, CompletedQuestRecord> completedQuestHistory,
                            Collection<FavoriteQuestRef> favoriteQuests, Collection<ResourceLocation> claimedQuests) {
        this.entityProgress = new HashMap<>(entityProgress);
        this.mapsGranted = new HashSet<>(mapsGranted);
        this.entityLocations = new HashMap<>(entityLocations);
        this.deliveryTargets = new HashMap<>(deliveryTargets);
        this.visitedBiomes = new HashMap<>(visitedBiomes);
        this.lineSelections = new HashMap<>(lineSelections);
        this.completedQuestHistory = new LinkedHashMap<>(completedQuestHistory);
        this.favoriteQuests = new LinkedHashSet<>(favoriteQuests);
        this.claimedQuests = new HashSet<>(claimedQuests);
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress, List<String> mapsGranted,
                            Map<UUID, QuestGiverLocation> entityLocations, Map<UUID, DeliveryTargets> deliveryTargets,
                            Map<UUID, Map<Integer, Set<ResourceLocation>>> visitedBiomes,
                            Map<UUID, LineSelectionState> lineSelections,
                            Map<ResourceLocation, CompletedQuestRecord> completedQuestHistory,
                            Collection<FavoriteQuestRef> favoriteQuests, Collection<ResourceLocation> claimedQuests,
                            Optional<FavoriteQuestRef> trackedQuest) {
        this(entityProgress, mapsGranted, entityLocations, deliveryTargets, visitedBiomes, lineSelections,
                completedQuestHistory, favoriteQuests, claimedQuests);
        this.trackedQuest = trackedQuest;
    }

    public PlayerQuestData(Map<UUID, QuestProgress> entityProgress, List<String> mapsGranted,
                            Map<UUID, QuestGiverLocation> entityLocations, Map<UUID, DeliveryTargets> deliveryTargets,
                            Map<UUID, Map<Integer, Set<ResourceLocation>>> visitedBiomes,
                            Map<UUID, LineSelectionState> lineSelections,
                            Map<ResourceLocation, CompletedQuestRecord> completedQuestHistory,
                            Collection<FavoriteQuestRef> favoriteQuests, Collection<ResourceLocation> claimedQuests,
                            Optional<FavoriteQuestRef> trackedQuest, Collection<CompletedQuestRecord> failedQuests) {
        this(entityProgress, mapsGranted, entityLocations, deliveryTargets, visitedBiomes, lineSelections,
                completedQuestHistory, favoriteQuests, claimedQuests, trackedQuest);
        this.failedQuests.addAll(failedQuests);
    }

    public void recordEntityLocation(UUID entityUuid, QuestGiverLocation location) {
        entityLocations.put(entityUuid, location);
    }

    public void recordEntityLocation(Entity entity) {
        entityLocations.put(entity.getUUID(), QuestGiverLocation.of(entity));
    }

    public Optional<QuestGiverLocation> getEntityLocation(UUID entityUuid) {
        return Optional.ofNullable(entityLocations.get(entityUuid));
    }

    public void addDeliveryTarget(UUID giverUuid, UUID targetUuid) {
        DeliveryTargets targets = deliveryTargets.getOrDefault(giverUuid, DeliveryTargets.EMPTY);
        if (targets.knows(targetUuid)) return;
        List<UUID> pending = new ArrayList<>(targets.pending());
        pending.add(targetUuid);
        deliveryTargets.put(giverUuid, new DeliveryTargets(pending, targets.delivered()));
    }

    public List<UUID> getPendingDeliveryTargets(UUID giverUuid) {
        return deliveryTargets.getOrDefault(giverUuid, DeliveryTargets.EMPTY).pending();
    }

    public boolean isDeliveryTargetKnown(UUID giverUuid, UUID targetUuid) {
        return deliveryTargets.getOrDefault(giverUuid, DeliveryTargets.EMPTY).knows(targetUuid);
    }

    public void markDelivered(UUID giverUuid, UUID targetUuid) {
        DeliveryTargets targets = deliveryTargets.get(giverUuid);
        if (targets == null || !targets.pending().contains(targetUuid)) return;
        List<UUID> pending = new ArrayList<>(targets.pending());
        pending.remove(targetUuid);
        List<UUID> delivered = new ArrayList<>(targets.delivered());
        delivered.add(targetUuid);
        deliveryTargets.put(giverUuid, new DeliveryTargets(pending, delivered));
    }

    public void removeDeliveryTarget(UUID giverUuid, UUID targetUuid) {
        DeliveryTargets targets = deliveryTargets.get(giverUuid);
        if (targets == null || !targets.pending().contains(targetUuid)) return;
        List<UUID> pending = new ArrayList<>(targets.pending());
        pending.remove(targetUuid);
        deliveryTargets.put(giverUuid, new DeliveryTargets(pending, targets.delivered()));
    }

    public List<UUID> getDeliveredTargets(UUID giverUuid) {
        return deliveryTargets.getOrDefault(giverUuid, DeliveryTargets.EMPTY).delivered();
    }

    public void clearDeliveryTargets(UUID giverUuid) {
        deliveryTargets.remove(giverUuid);
    }

    public List<UUID> giversWaitingOn(UUID targetUuid) {
        List<UUID> givers = new ArrayList<>();
        deliveryTargets.forEach((giverUuid, targets) -> {
            if (targets.pending().contains(targetUuid)) givers.add(giverUuid);
        });
        return givers;
    }

    public boolean hasDeliveryTargetValue(UUID targetUuid) {
        if (deliveryTargets.isEmpty()) return false;
        for (DeliveryTargets targets : deliveryTargets.values()) {
            if (targets.pending().contains(targetUuid)) return true;
        }
        return false;
    }

    public boolean hasMapBeenGranted(String taskKey) {
        return mapsGranted.contains(taskKey);
    }

    public void markMapGranted(String taskKey) {
        mapsGranted.add(taskKey);
    }

    public Optional<QuestProgress> getProgressForEntity(UUID entityUuid) {
        return Optional.ofNullable(entityProgress.get(entityUuid));
    }

    public void setProgressForEntity(UUID entityUuid, QuestProgress progress) {
        entityProgress.put(entityUuid, progress);
    }

    public QuestProgress startQuest(UUID entityUuid, ResourceLocation questId) {
        QuestProgress progress = new QuestProgress(questId);
        entityProgress.put(entityUuid, progress);
        return progress;
    }

    public boolean pruneEndedQuests() {
        boolean changed = entityLocations.keySet().retainAll(entityProgress.keySet());
        changed |= deliveryTargets.keySet().retainAll(entityProgress.keySet());
        changed |= visitedBiomes.keySet().retainAll(entityProgress.keySet());
        return changed;
    }

    public void clearEntityProgress(UUID entityUuid) {
        entityProgress.remove(entityUuid);
        entityLocations.remove(entityUuid);
        deliveryTargets.remove(entityUuid);
        visitedBiomes.remove(entityUuid);
    }

    public Set<ResourceLocation> getVisitedBiomes(UUID giverUuid, int taskIndex) {
        return visitedBiomes
                .getOrDefault(giverUuid, Map.of())
                .getOrDefault(taskIndex, Set.of());
    }

    public boolean recordVisitedBiome(UUID giverUuid, int taskIndex, ResourceLocation biomeId) {
        Set<ResourceLocation> visited = visitedBiomes
                .computeIfAbsent(giverUuid, k -> new HashMap<>())
                .computeIfAbsent(taskIndex, k -> new HashSet<>());
        return visited.add(biomeId);
    }

    public LineSelectionState getLineSelection(UUID giverUuid) {
        return lineSelections.getOrDefault(giverUuid, LineSelectionState.empty());
    }

    public void setLineSelection(UUID giverUuid, LineSelectionState state) {
        lineSelections.put(giverUuid, state);
    }

    public Map<UUID, QuestProgress> getAllProgress() {
        return Collections.unmodifiableMap(entityProgress);
    }

    public boolean hasActiveQuestForEntity(UUID entityUuid) {
        return entityProgress.containsKey(entityUuid);
    }

    public Optional<ResourceLocation> getActiveQuestId(UUID entityUuid) {
        QuestProgress progress = entityProgress.get(entityUuid);
        return progress != null ? Optional.of(progress.getQuestId()) : Optional.empty();
    }

    // Removing before re-inserting moves the entry to the most recent end, so repeatable quests keep one entry.
    public void recordCompletedQuest(ResourceLocation questId, UUID giverUuid, QuestGiverLocation giverLocation,
                                      int tier, long completedAtMillis) {
        claimedQuests.add(questId);
        failedQuests.removeIf(failed -> failed.giverUuid().equals(giverUuid) && failed.questId().equals(questId));
        completedQuestHistory.remove(questId);
        completedQuestHistory.put(questId, new CompletedQuestRecord(questId, giverUuid, giverLocation, tier, completedAtMillis));
        while (completedQuestHistory.size() > MAX_COMPLETED_HISTORY) {
            Iterator<ResourceLocation> it = completedQuestHistory.keySet().iterator();
            it.next();
            it.remove();
        }
    }

    // Only quests with retry_after_fail: false end up here.
    public void recordFailedQuest(ResourceLocation questId, UUID giverUuid, QuestGiverLocation giverLocation,
                                   int tier, long failedAtMillis) {
        failedQuests.add(new CompletedQuestRecord(questId, giverUuid, giverLocation, tier, failedAtMillis));
    }

    public List<CompletedQuestRecord> getFailedQuests() {
        return Collections.unmodifiableList(failedQuests);
    }

    public Set<ResourceLocation> getFailedQuestIds(UUID giverUuid) {
        Set<ResourceLocation> ids = new HashSet<>();
        for (CompletedQuestRecord failed : failedQuests) {
            if (failed.giverUuid().equals(giverUuid)) ids.add(failed.questId());
        }
        return ids;
    }

    public void clearFailedQuests(UUID giverUuid) {
        failedQuests.removeIf(failed -> failed.giverUuid().equals(giverUuid));
    }

    public boolean hasClaimedQuest(ResourceLocation questId) {
        return claimedQuests.contains(questId) || completedQuestHistory.containsKey(questId);
    }

    public Set<ResourceLocation> getClaimedQuests() {
        return Collections.unmodifiableSet(claimedQuests);
    }

    public Collection<CompletedQuestRecord> getCompletedQuestHistory() {
        return Collections.unmodifiableCollection(completedQuestHistory.values());
    }

    public boolean isFavoriteQuest(UUID giverUuid, ResourceLocation questId) {
        return favoriteQuests.contains(new FavoriteQuestRef(giverUuid, questId));
    }

    public boolean toggleFavoriteQuest(UUID giverUuid, ResourceLocation questId, int maxFavorites) {
        FavoriteQuestRef ref = new FavoriteQuestRef(giverUuid, questId);
        if (favoriteQuests.remove(ref)) {
            return true;
        }
        if (maxFavorites > 0 && favoriteQuests.size() >= maxFavorites) {
            return false;
        }
        favoriteQuests.add(ref);
        return true;
    }

    public boolean pruneFavorites(java.util.function.Predicate<ResourceLocation> questExists) {
        return favoriteQuests.removeIf(ref -> {
            if (!questExists.test(ref.questId())) return true;
            QuestProgress progress = entityProgress.get(ref.giverUuid());
            if (progress != null && progress.getQuestId().equals(ref.questId())) return false;
            if (getFailedQuestIds(ref.giverUuid()).contains(ref.questId())) return false;
            CompletedQuestRecord record = completedQuestHistory.get(ref.questId());
            return record == null || !record.giverUuid().equals(ref.giverUuid());
        });
    }

    public Optional<FavoriteQuestRef> getTrackedQuest() {
        return trackedQuest;
    }

    public boolean isTrackedQuest(UUID giverUuid, ResourceLocation questId) {
        return trackedQuest.equals(Optional.of(new FavoriteQuestRef(giverUuid, questId)));
    }

    public void setTrackedQuest(UUID giverUuid, ResourceLocation questId) {
        trackedQuest = Optional.of(new FavoriteQuestRef(giverUuid, questId));
    }

    public void clearTrackedQuest() {
        trackedQuest = Optional.empty();
    }

    public boolean pruneTracked(java.util.function.Predicate<ResourceLocation> questExists) {
        if (trackedQuest.isEmpty()) return false;
        FavoriteQuestRef ref = trackedQuest.get();
        QuestProgress progress = entityProgress.get(ref.giverUuid());
        if (questExists.test(ref.questId()) && progress != null && progress.getQuestId().equals(ref.questId())) {
            return false;
        }
        trackedQuest = Optional.empty();
        return true;
    }

    public PlayerQuestData copy() {
        Map<UUID, QuestProgress> newProgress = new HashMap<>();
        entityProgress.forEach((k, v) -> newProgress.put(k, v.copy()));

        Map<UUID, Map<Integer, Set<ResourceLocation>>> newVisitedBiomes = new HashMap<>();
        visitedBiomes.forEach((giver, byTask) -> {
            Map<Integer, Set<ResourceLocation>> copiedByTask = new HashMap<>();
            byTask.forEach((taskIndex, biomes) -> copiedByTask.put(taskIndex, new HashSet<>(biomes)));
            newVisitedBiomes.put(giver, copiedByTask);
        });

        Map<UUID, LineSelectionState> newLineSelections = new HashMap<>();
        lineSelections.forEach((k, v) -> newLineSelections.put(k, v.copy()));

        return new PlayerQuestData(newProgress, new ArrayList<>(mapsGranted), new HashMap<>(entityLocations),
                new HashMap<>(deliveryTargets), newVisitedBiomes, newLineSelections,
                new LinkedHashMap<>(completedQuestHistory), favoriteQuests, claimedQuests, trackedQuest, failedQuests);
    }

    public boolean isEmpty() {
        return entityProgress.isEmpty();
    }
}
