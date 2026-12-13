package com.qeapi.mixin;

import com.qeapi.util.NoDamageFireworks;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Vanilla damages nearby entities on any firework detonation, skip it for the decorative claim firework.
@Mixin(FireworkRocketEntity.class)
public abstract class FireworkRocketEntityMixin {

    @Inject(method = "dealExplosionDamage()V", at = @At("HEAD"), cancellable = true)
    private void quest_api$skipDecorativeDamage(CallbackInfo ci) {
        FireworkRocketEntity self = (FireworkRocketEntity) (Object) this;
        if (NoDamageFireworks.isMarked(self)) {
            ci.cancel();
        }
    }
}
