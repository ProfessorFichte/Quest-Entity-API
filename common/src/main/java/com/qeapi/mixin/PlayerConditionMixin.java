package com.qeapi.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.qeapi.event.QuestConditionHandler;
import com.qeapi.quest.condition.ConditionEvent;
import com.qeapi.quest.condition.NoMovementCondition;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerConditionMixin {

    // Player overrides actuallyHurt without calling super, so LivingEntityDamageMixin never sees damage to players.
    @WrapMethod(method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V")
    private void quest_api$onDamageTaken(DamageSource source, float amount, Operation<Void> original) {
        if (!((Object) this instanceof ServerPlayer player)) {
            original.call(source, amount);
            return;
        }
        float before = player.getHealth() + player.getAbsorptionAmount();
        original.call(source, amount);
        float lost = before - player.getHealth() - player.getAbsorptionAmount();
        if (lost > 0) QuestConditionHandler.onPlayerDamaged(player, source, lost);
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"))
    private void quest_api$onJump(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            QuestConditionHandler.post(player, new ConditionEvent.Moved(NoMovementCondition.Movement.JUMP));
        }
    }

    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;heal(F)V"))
    private void quest_api$onPeacefulRegeneration(Player self, float amount, Operation<Void> original) {
        QuestConditionHandler.runNaturalRegeneration(self, () -> original.call(self, amount));
    }
}
