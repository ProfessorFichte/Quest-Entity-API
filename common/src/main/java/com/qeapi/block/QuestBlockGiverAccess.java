package com.qeapi.block;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

// For a block giver the entity is a throwaway proxy, flushPendingGiver() must run once after the handler to write changes back.
public final class QuestBlockGiverAccess {

    private QuestBlockGiverAccess() {}

    private static QuestBlockEntity pendingFlushTarget;
    private static Entity pendingFlushProxy;

    public static Entity resolveGiver(ServerPlayer player, int entityId) {
        if (!QuestBlockGiverRegistry.isBlockGiverId(entityId)) {
            Entity entity = player.serverLevel().getEntity(entityId);
            return entity instanceof LivingEntity living && living.isDeadOrDying() ? null : entity;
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

    public static Entity currentGiver(ServerPlayer player, int entityId) {
        if (!QuestBlockGiverRegistry.isBlockGiverId(entityId)) {
            return player.serverLevel().getEntity(entityId);
        }
        return pendingFlushProxy;
    }

    public static void flushPendingGiver() {
        if (pendingFlushTarget != null) {
            pendingFlushTarget.flushGiverProxy(pendingFlushProxy);
            pendingFlushTarget = null;
            pendingFlushProxy = null;
        }
    }
}
