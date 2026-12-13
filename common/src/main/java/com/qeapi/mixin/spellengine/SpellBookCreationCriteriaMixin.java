package com.qeapi.mixin.spellengine;

import com.qeapi.event.QuestEventHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Spell Engine has no event for a directly created pre-made spellbook, so SpellBookCreationCriteria is hooked.
@Mixin(targets = "net.spell_engine.spellbinding.SpellBookCreationCriteria", remap = false)
public abstract class SpellBookCreationCriteriaMixin {

    @Inject(method = "trigger", at = @At("TAIL"))
    private void quest_api$onSpellBookCreated(ServerPlayer player, ResourceLocation spellPoolId, CallbackInfo ci) {
        QuestEventHandler.onSpellPoolCompleted(player, spellPoolId);
    }
}
