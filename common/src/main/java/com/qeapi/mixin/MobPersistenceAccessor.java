package com.qeapi.mixin;

import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Mob.class)
public interface MobPersistenceAccessor {

    @Accessor("persistenceRequired")
    void quest_api$setPersistenceRequired(boolean value);
}
