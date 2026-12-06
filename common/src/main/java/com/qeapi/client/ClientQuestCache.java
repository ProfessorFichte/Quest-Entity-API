package com.qeapi.client;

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

// Client-side cache for quest entity data; used for rendering quest markers and tracking local state.
public final class ClientQuestCache {

    private static final Set<UUID> ENTITIES_WITH_QUESTS = ConcurrentHashMap.newKeySet();

    private static final Set<UUID> ENTITIES_WITH_ACTIVE_QUEST = ConcurrentHashMap.newKeySet();

    private static final Set<UUID> ENTITIES_WITH_COMPLETE_QUEST = ConcurrentHashMap.newKeySet();

    // Nothing left to accept - distinct from ENTITIES_WITH_COMPLETE_QUEST, which is per active quest.
    private static final Set<UUID> ENTITIES_ALL_QUESTS_COMPLETE = ConcurrentHashMap.newKeySet();

    // On hit cooldown, not actually hostile
    private static final Set<UUID> ENTITIES_ENRAGED = ConcurrentHashMap.newKeySet();

    private static final Map<Integer, EntityQuestComponent> ENTITY_COMPONENTS = new ConcurrentHashMap<>();

    private static final Map<UUID, Integer> UUID_TO_ID = new ConcurrentHashMap<>();

    // QuestEntity givers whose marker the server says to hide right now (shouldShowQuestMarker false)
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

    // used by sync packets that only carry basic quest state, not the full component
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
        OVERWORLD_AVAILABLE_TEXT.clear();
        OVERWORLD_FINISHED_TEXT.clear();
        OVERWORLD_AVAILABLE_PROGRESS.clear();
        OVERWORLD_FINISHED_PROGRESS.clear();
    }

    // deliberately leaves the overworld message progress maps alone - an entity going out of and
    // back into render/sync range shouldn't re-trigger the typewriter, only a fresh client session does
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

    // ==================== Delivery Target Marker (deliver_item) ====================

    // For the floating item marker - see QuestMarkerRenderer.renderDeliveryItem and SyncDeliveryTargetPacket.
    private static final Map<UUID, ItemStack> DELIVERY_TARGET_ITEMS = new ConcurrentHashMap<>();

    public static void setDeliveryTarget(UUID entityUuid, ItemStack item) {
        DELIVERY_TARGET_ITEMS.put(entityUuid, item);
    }

    public static void clearDeliveryTarget(UUID entityUuid) {
        DELIVERY_TARGET_ITEMS.remove(entityUuid);
    }

    // null if this entity isn't (currently known to be) a delivery target
    public static ItemStack getDeliveryTargetItem(UUID entityUuid) {
        return DELIVERY_TARGET_ITEMS.get(entityUuid);
    }

    // ==================== Scroll Position Caching ====================

    // Preserved when the screen is refreshed
    private static final Map<Integer, ScrollPositions> SCROLL_POSITIONS = new ConcurrentHashMap<>();

    public record ScrollPositions(int questScrollOffset, int infoScrollOffset, int selectedQuestIndex) {}

    public static void saveScrollPositions(int entityId, int questScroll, int infoScroll, int selectedIndex) {
        SCROLL_POSITIONS.put(entityId, new ScrollPositions(questScroll, infoScroll, selectedIndex));
    }

    public static ScrollPositions getScrollPositions(int entityId) {
        return SCROLL_POSITIONS.get(entityId);
    }

    public static void clearScrollPositions(int entityId) {
        SCROLL_POSITIONS.remove(entityId);
    }

    // ==================== Merchant Tracking ====================

    private static int lastMerchantEntityId = -1;
    private static UUID lastMerchantEntityUuid = null;
    // Needed so the quest screen's back button can reopen the trading menu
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

    // ==================== Overworld Text ====================

    // fully resolved by the server (see OverworldMessageResolver) - absent means don't render for that kind
    private static final Map<UUID, Component> OVERWORLD_AVAILABLE_TEXT = new ConcurrentHashMap<>();
    private static final Map<UUID, Component> OVERWORLD_FINISHED_TEXT = new ConcurrentHashMap<>();

    // startMs: when this entity+kind's typewriter reveal began; fullyShownAtMs: -1 until the reveal
    // finishes, then the ms timestamp the 15s post-reveal visible window started from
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
