package com.qeapi.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.qeapi.event.QuestConditionHandler;
import com.qeapi.event.QuestEventHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// heal(float) has no source param, so attributing healing of others is a heuristic in QuestEventHandler.onEntityHealed.
@Mixin(LivingEntity.class)
public abstract class LivingEntityHealMixin {

    @WrapMethod(method = "heal(F)V")
    private void quest_api$measureHealing(float amount, Operation<Void> original) {
        LivingEntity self = (LivingEntity) (Object) this;
        float before = self.getHealth();
        original.call(amount);
        if (self instanceof ServerPlayer player && player.getHealth() > before) {
            QuestConditionHandler.onHealed(player, player.getHealth() - before);
        }
    }

    @Inject(method = "heal(F)V", at = @At("TAIL"))
    private void quest_api$onHeal(float amount, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        QuestEventHandler.onEntityHealed(self, amount);
    }
}
