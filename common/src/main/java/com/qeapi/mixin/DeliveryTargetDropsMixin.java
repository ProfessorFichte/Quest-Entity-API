package com.qeapi.mixin;

import com.qeapi.event.QuestEventHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class DeliveryTargetDropsMixin {

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
    private void quest_api$noDropsForDeliveryTargets(ServerLevel level, DamageSource source, CallbackInfo ci) {
        if (((LivingEntity) (Object) this).getTags().contains(QuestEventHandler.DELIVERY_TARGET_TAG)) {
            ci.cancel();
        }
    }
}
