package com.qeapi.api;

import com.qeapi.quest.PoolBehavior;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Interface for entities that can provide quests to players.
 * Implement on a custom entity to enable quest functionality.
 */
public interface QuestEntity {

    /**
     * Quest pool tag ID for this entity, referencing
     * data/[namespace]/tags/quests/[path].json.
     */
    ResourceLocation getQuestPoolId();

    /**
     * Whether this entity can currently offer quests.
     * Override to add conditions (time of day, entity state, etc).
     */
    default boolean canProvideQuests() {
        return true;
    }

    /**
     * Called when a player interacts with this entity to access quests.
     * Default opens the quest GUI.
     */
    default void onQuestInteraction(ServerPlayer player) {
        if (this instanceof Entity entity) {
            QuestEntityAccess.openQuestMenu(player, entity);
        }
    }

    /**
     * Whether to show the quest marker above this entity's head.
     * Evaluated on the server during the proximity scan; changes reach the client within about a second.
     */
    default boolean shouldShowQuestMarker() {
        return canProvideQuests();
    }

    /**
     * Decides which right-click opens the quests.
     * 0 or higher: a normal right-click calls {@link #onQuestInteraction}, the entity's own interaction is skipped.
     * Below 0: the entity keeps its own right-click, quests open with sneak + right-click.
     */
    default int getQuestInteractionPriority() {
        return 0;
    }

    /**
     * How this entity's pool is offered (tier gating, selection).
     * Copied into the quest data when it is first created, so later changes only affect new entities.
     */
    default PoolBehavior getPoolBehavior() {
        return PoolBehavior.DEFAULT;
    }
}
