package com.qeapi.quest.reward;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

// Secondary capability for rewards that need the granting entity, not just the player.
public interface EntityAwareReward {
    void grantWithEntity(ServerPlayer player, Entity entity);
}
