package com.qeapi.client;

import com.qeapi.client.gui.widget.SortOrder;
import com.qeapi.component.EntityQuestComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientQuestCache {

    private static final Set<UUID> ENTITIES_WITH_QUESTS = ConcurrentHashMap.newKeySet();

    private static final Set<UUID> ENTITIES_WITH_ACTIVE_QUEST = ConcurrentHashMap.newKeySet();

    private static final Set<UUID> ENTITIES_WITH_COMPLETE_QUEST = ConcurrentHashMap.newKeySet();

    private static final Set<UUID> ENTITIES_ALL_QUESTS_COMPLETE = ConcurrentHashMap.newKeySet();

    private static final Set<UUID> ENTITIES_ENRAGED = ConcurrentHashMap.newKeySet();

    private static final Map<Integer, EntityQuestComponent> ENTITY_COMPONENTS = new ConcurrentHashMap<>();

    private static final Map<UUID, Integer> UUID_TO_ID = new ConcurrentHashMap<>();

    private static final Set<UUID> MARKER_HIDDEN = ConcurrentHashMap.newKeySet();

    private ClientQuestCache() {}

    public static void markEntityHasQuests(UUID entityUuid, int entityId, EntityQuestComponent component) {
        ENTITIES_WITH_QUESTS.add(entityUuid);
        ENTITY_COMPONENTS.put(entityId, component);
        UUID_TO_ID.put(entityUuid, entityId);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && component.hasActiveQuest(mc.player.getUUID())) {
            ENTITIES_WITH_ACTIVE_QUEST.add(entityUuid);
        } else {
            ENTITIES_WITH_ACTIVE_QUEST.remove(entityUuid);
        }
    }

    public static void markEntityHasQuestsSimple(UUID entityUuid, int entityId, boolean hasActiveQuest, boolean isQuestComplete,
                                                  boolean allQuestsCompleted, boolean enraged) {
        ENTITIES_WITH_QUESTS.add(entityUuid);
        UUID_TO_ID.put(entityUuid, entityId);

        if (hasActiveQuest) {
            ENTITIES_WITH_ACTIVE_QUEST.add(entityUuid);
        } else {
            ENTITIES_WITH_ACTIVE_QUEST.remove(entityUuid);
        }

        if (isQuestComplete) {
            ENTITIES_WITH_COMPLETE_QUEST.add(entityUuid);
        } else {
            ENTITIES_WITH_COMPLETE_QUEST.remove(entityUuid);
        }

        if (allQuestsCompleted) {
            ENTITIES_ALL_QUESTS_COMPLETE.add(entityUuid);
        } else {
            ENTITIES_ALL_QUESTS_COMPLETE.remove(entityUuid);
        }

        if (enraged) {
            ENTITIES_ENRAGED.add(entityUuid);
        } else {
            ENTITIES_ENRAGED.remove(entityUuid);
        }
    }

    public static void setMarkerHidden(UUID entityUuid, boolean hidden) {
        if (hidden) MARKER_HIDDEN.add(entityUuid); else MARKER_HIDDEN.remove(entityUuid);
    }

    public static boolean isMarkerHidden(UUID entityUuid) {
        return MARKER_HIDDEN.contains(entityUuid);
    }

    public static boolean hasQuests(UUID entityUuid) {
        return ENTITIES_WITH_QUESTS.contains(entityUuid);
    }

    public static boolean hasActiveQuest(UUID entityUuid) {
        return ENTITIES_WITH_ACTIVE_QUEST.contains(entityUuid);
    }

    public static boolean isQuestReadyToClaim(UUID entityUuid) {
        return ENTITIES_WITH_COMPLETE_QUEST.contains(entityUuid);
    }

    public static boolean allQuestsCompleted(UUID entityUuid) {
        return ENTITIES_ALL_QUESTS_COMPLETE.contains(entityUuid);
    }

    public static boolean isEnraged(UUID entityUuid) {
        return ENTITIES_ENRAGED.contains(entityUuid);
    }

    public static void setActiveQuest(UUID entityUuid, boolean active) {
        if (active) {
            ENTITIES_WITH_ACTIVE_QUEST.add(entityUuid);
        } else {
            ENTITIES_WITH_ACTIVE_QUEST.remove(entityUuid);
        }
    }

    public static EntityQuestComponent getComponent(int entityId) {
        return ENTITY_COMPONENTS.get(entityId);
    }

    public static Integer getEntityId(UUID entityUuid) {
        return UUID_TO_ID.get(entityUuid);
    }

    public static void clear() {
        ENTITIES_WITH_QUESTS.clear();
        ENTITIES_WITH_ACTIVE_QUEST.clear();
        ENTITIES_WITH_COMPLETE_QUEST.clear();
        ENTITIES_ALL_QUESTS_COMPLETE.clear();
        ENTITIES_ENRAGED.clear();
        MARKER_HIDDEN.clear();
        ENTITY_COMPONENTS.clear();
        UUID_TO_ID.clear();
        DELIVERY_TARGET_ITEMS.clear();
        killTargets = Set.of();
        OVERWORLD_AVAILABLE_TEXT.clear();
        OVERWORLD_FINISHED_TEXT.clear();
        OVERWORLD_AVAILABLE_PROGRESS.clear();
        OVERWORLD_FINISHED_PROGRESS.clear();
    }

    // Deliberately leaves the overworld message progress maps alone, so re-entering range doesn't replay the typewriter.
    public static void removeEntity(UUID entityUuid, int entityId) {
        ENTITIES_WITH_QUESTS.remove(entityUuid);
        ENTITIES_WITH_ACTIVE_QUEST.remove(entityUuid);
        ENTITIES_WITH_COMPLETE_QUEST.remove(entityUuid);
        ENTITIES_ALL_QUESTS_COMPLETE.remove(entityUuid);
        ENTITIES_ENRAGED.remove(entityUuid);
        MARKER_HIDDEN.remove(entityUuid);
        ENTITY_COMPONENTS.remove(entityId);
        UUID_TO_ID.remove(entityUuid);
        DELIVERY_TARGET_ITEMS.remove(entityUuid);
        OVERWORLD_AVAILABLE_TEXT.remove(entityUuid);
        OVERWORLD_FINISHED_TEXT.remove(entityUuid);
    }

    private static volatile Set<UUID> killTargets = Set.of();

    public static void setKillTargets(java.util.Collection<UUID> targets) {
        killTargets = Set.copyOf(targets);
    }

    public static boolean isKillTarget(UUID entityUuid) {
        return killTargets.contains(entityUuid);
    }

    private static final Map<UUID, ItemStack> DELIVERY_TARGET_ITEMS = new ConcurrentHashMap<>();

    public static void setDeliveryTarget(UUID entityUuid, ItemStack item) {
        DELIVERY_TARGET_ITEMS.put(entityUuid, item);
    }

    public static void clearDeliveryTarget(UUID entityUuid) {
        DELIVERY_TARGET_ITEMS.remove(entityUuid);
    }

    public static ItemStack getDeliveryTargetItem(UUID entityUuid) {
        return DELIVERY_TARGET_ITEMS.get(entityUuid);
    }

    private static final Map<Integer, ScrollPositions> SCROLL_POSITIONS = new ConcurrentHashMap<>();

    public record ScrollPositions(int questScrollOffset, int infoScrollOffset, int selectedQuestIndex,
                                  ResourceLocation selectedQuestId, boolean dialogueOpen, String search,
                                  int rewardStripOffset, Set<String> filterStatuses, SortOrder sortOrder) {
        public ScrollPositions withDialogueOpen(boolean open) {
            return new ScrollPositions(questScrollOffset, infoScrollOffset, selectedQuestIndex, selectedQuestId, open,
                    search, rewardStripOffset, filterStatuses, sortOrder);
        }
    }

    public static void saveScrollPositions(int entityId, ScrollPositions positions) {
        SCROLL_POSITIONS.put(entityId, positions);
    }

    public static void closeQuestDialogue(int entityId) {
        SCROLL_POSITIONS.computeIfPresent(entityId, (id, positions) -> positions.withDialogueOpen(false));
    }

    public static ScrollPositions getScrollPositions(int entityId) {
        return SCROLL_POSITIONS.get(entityId);
    }

    public static void clearScrollPositions(int entityId) {
        SCROLL_POSITIONS.remove(entityId);
    }

    private static int lastMerchantEntityId = -1;
    private static UUID lastMerchantEntityUuid = null;
    private static boolean openedFromMerchant = false;

    public static void setLastMerchantEntity(int entityId, UUID entityUuid) {
        lastMerchantEntityId = entityId;
        lastMerchantEntityUuid = entityUuid;
    }

    public static int getLastMerchantEntityId() {
        return lastMerchantEntityId;
    }

    public static UUID getLastMerchantEntityUuid() {
        return lastMerchantEntityUuid;
    }

    public static void clearLastMerchantEntity() {
        lastMerchantEntityId = -1;
        lastMerchantEntityUuid = null;
        openedFromMerchant = false;
    }

    public static void setOpenedFromMerchant(boolean value) {
        openedFromMerchant = value;
    }

    public static boolean wasOpenedFromMerchant() {
        return openedFromMerchant;
    }

    private static final Map<UUID, Component> OVERWORLD_AVAILABLE_TEXT = new ConcurrentHashMap<>();
    private static final Map<UUID, Component> OVERWORLD_FINISHED_TEXT = new ConcurrentHashMap<>();

    public record OverworldMessageProgress(long startMs, long fullyShownAtMs) {}

    private static final Map<UUID, OverworldMessageProgress> OVERWORLD_AVAILABLE_PROGRESS = new ConcurrentHashMap<>();
    private static final Map<UUID, OverworldMessageProgress> OVERWORLD_FINISHED_PROGRESS = new ConcurrentHashMap<>();

    public static void setOverworldText(UUID entityUuid, Optional<Component> availableText, Optional<Component> finishedText) {
        if (availableText.isPresent()) {
            OVERWORLD_AVAILABLE_TEXT.put(entityUuid, availableText.get());
        } else {
            OVERWORLD_AVAILABLE_TEXT.remove(entityUuid);
        }
        if (finishedText.isPresent()) {
            OVERWORLD_FINISHED_TEXT.put(entityUuid, finishedText.get());
        } else {
            OVERWORLD_FINISHED_TEXT.remove(entityUuid);
        }
    }

    public static Component getOverworldAvailableText(UUID entityUuid) {
        return OVERWORLD_AVAILABLE_TEXT.get(entityUuid);
    }

    private static final Map<UUID, ResourceLocation> MARKER_TEXTURE_OVERRIDES = new ConcurrentHashMap<>();

    public static void setMarkerTextureOverride(UUID entityUuid, Optional<ResourceLocation> textureOverride) {
        if (textureOverride.isPresent()) {
            MARKER_TEXTURE_OVERRIDES.put(entityUuid, textureOverride.get());
        } else {
            MARKER_TEXTURE_OVERRIDES.remove(entityUuid);
        }
    }

    public static Optional<ResourceLocation> getMarkerTextureOverride(UUID entityUuid) {
        return Optional.ofNullable(MARKER_TEXTURE_OVERRIDES.get(entityUuid));
    }

    public static Component getOverworldFinishedText(UUID entityUuid) {
        return OVERWORLD_FINISHED_TEXT.get(entityUuid);
    }

    public static OverworldMessageProgress getOverworldAvailableProgress(UUID entityUuid) {
        return OVERWORLD_AVAILABLE_PROGRESS.get(entityUuid);
    }

    public static void setOverworldAvailableProgress(UUID entityUuid, OverworldMessageProgress progress) {
        OVERWORLD_AVAILABLE_PROGRESS.put(entityUuid, progress);
    }

    public static OverworldMessageProgress getOverworldFinishedProgress(UUID entityUuid) {
        return OVERWORLD_FINISHED_PROGRESS.get(entityUuid);
    }

    public static void setOverworldFinishedProgress(UUID entityUuid, OverworldMessageProgress progress) {
        OVERWORLD_FINISHED_PROGRESS.put(entityUuid, progress);
    }
}
