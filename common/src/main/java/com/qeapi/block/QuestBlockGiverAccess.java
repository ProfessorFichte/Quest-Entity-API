package com.qeapi.block;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

// Lets the platform networking handlers resolve either a real entity id or a synthetic block-giver
// id (see QuestBlockGiverRegistry) into the same `Entity entity` variable they already use, so
// handleAcceptQuest/handleDismissQuest/handleClaimRewards/handleRequestQuestMenu don't need a
// parallel block-flavored copy of their logic. For a block giver, "entity" is the throwaway proxy
// from QuestBlockEntity.createGiverProxy - flushPendingGiver() must be called once after the handler
// runs to write any component changes back onto the block.
public final class QuestBlockGiverAccess {

    private QuestBlockGiverAccess() {}

    private static QuestBlockEntity pendingFlushTarget;
    private static Entity pendingFlushProxy;

    public static Entity resolveGiver(ServerPlayer player, int entityId) {
        if (!QuestBlockGiverRegistry.isBlockGiverId(entityId)) {
            return player.serverLevel().getEntity(entityId);
        }

        pendingFlushTarget = null;
        pendingFlushProxy = null;

        return QuestBlockGiverRegistry.resolve(entityId, player.getServer())
                .map(blockEntity -> {
                    Entity proxy = blockEntity.createGiverProxy();
                    pendingFlushTarget = blockEntity;
                    pendingFlushProxy = proxy;
                    return proxy;
                })
                .orElse(null);
    }

    // The giver of the handler currently running: the pending block proxy, or the real entity.
    // Unlike resolveGiver it never creates a new proxy, so the handler's changes still get flushed.
    public static Entity currentGiver(ServerPlayer player, int entityId) {
        if (!QuestBlockGiverRegistry.isBlockGiverId(entityId)) {
            return player.serverLevel().getEntity(entityId);
        }
        return pendingFlushProxy;
    }

    // no-op unless the last resolveGiver call on this thread was for a block giver
    public static void flushPendingGiver() {
        if (pendingFlushTarget != null) {
            pendingFlushTarget.flushGiverProxy(pendingFlushProxy);
            pendingFlushTarget = null;
            pendingFlushProxy = null;
        }
    }
}
