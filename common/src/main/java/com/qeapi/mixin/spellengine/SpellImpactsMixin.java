package com.qeapi.mixin.spellengine;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.qeapi.compat.SpellEngineCompat;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellExecution;
import org.spongepowered.asm.mixin.Mixin;

import java.util.Collection;

// Lets kills, damage and healing that happen during an impact know exactly which spell caused them.
@Mixin(targets = "net.spell_engine.internals.impact.SpellImpacts", remap = false)
public abstract class SpellImpactsMixin {

    @WrapMethod(method = "performImpact")
    private static boolean quest_api$trackImpact(Level world, LivingEntity caster, Entity target, Holder<Spell> spell, Spell.Impact impact, SpellExecution.ImpactContext context, Collection<ServerPlayer> trackers, Operation<Boolean> original) {
        SpellEngineCompat.enterImpact(caster, spell);
        try {
            return original.call(world, caster, target, spell, impact, context, trackers);
        } finally {
            SpellEngineCompat.exitImpact();
        }
    }
}
