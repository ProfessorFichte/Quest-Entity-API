package com.qeapi.neoforge.mixin;

import com.qeapi.event.QuestEventHandler;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Stack;

// Tracks dealt damage for deal_damage_amount tasks: after armor, before absorption.
// The damage argument of actuallyHurt is never updated here, the value lives in the damage container.
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin {
    @Shadow(remap = false) protected Stack<DamageContainer> damageContainers;

    @Inject(method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V", at = @At("TAIL"))
    private void quest_api$onActuallyHurt(DamageSource source, float amount, CallbackInfo ci) {
        if (damageContainers.isEmpty()) return;
        DamageContainer container = damageContainers.peek();
        float damage = container.getNewDamage() + container.getReduction(DamageContainer.Reduction.ABSORPTION);
        QuestEventHandler.onDamageDealt((LivingEntity) (Object) this, source, damage);
    }
}
