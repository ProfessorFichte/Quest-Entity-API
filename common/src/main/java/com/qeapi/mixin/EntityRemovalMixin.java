package com.qeapi.mixin;

import com.qeapi.event.QuestEventHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Catches delivery targets that leave without dying (discard, conversion, portal).
// Runs for every removed entity, so the persistence check comes first.
@Mixin(Entity.class)
public abstract class EntityRemovalMixin {

    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void quest_api$onRemoved(Entity.RemovalReason reason, CallbackInfo ci) {
        if (reason != Entity.RemovalReason.DISCARDED && reason != Entity.RemovalReason.CHANGED_DIMENSION) return;
        Entity self = (Entity) (Object) this;
        if (!(self instanceof Mob mob) || !mob.isPersistenceRequired() || self.level().isClientSide()) return;
        QuestEventHandler.onPersistentMobRemoved(self, reason);
    }
}
