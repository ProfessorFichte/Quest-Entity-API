package com.qeapi.fabric.mixin;

import com.qeapi.event.QuestEventHandler;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Tracks dealt damage for deal_damage_amount tasks: after armor and enchantments, before absorption.
// No generic
// "damage dealt" hook exists (Fabric events only cover death, not every hit).
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin {

    @Inject(method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V", at = @At("TAIL"))
    private void quest_api$onActuallyHurt(DamageSource source, float amount, CallbackInfo ci) {
        QuestEventHandler.onDamageDealt((LivingEntity) (Object) this, source, amount);
    }
}
