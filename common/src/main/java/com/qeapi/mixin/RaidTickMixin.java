package com.qeapi.mixin;

import com.qeapi.event.QuestEventHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.raid.Raid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Raid has no completion event and the victory transition is a private field write in tick(),
// so isVictory() is diffed against the previous tick.
@Mixin(Raid.class)
public abstract class RaidTickMixin {

    @Unique
    private boolean quest_api$wasVictory = false;

    @Inject(method = "tick", at = @At("TAIL"))
    private void quest_api$onRaidTick(CallbackInfo ci) {
        Raid self = (Raid) (Object) this;

        boolean isVictory = self.isVictory();
        if (isVictory && !quest_api$wasVictory && self.getLevel() instanceof ServerLevel serverLevel) {
            QuestEventHandler.onRaidComplete(serverLevel, self.getCenter(), self.getRaidOmenLevel());
        }
        quest_api$wasVictory = isVictory;
    }
}
