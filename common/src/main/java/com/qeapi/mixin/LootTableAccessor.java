package com.qeapi.mixin;

import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

// NeoForge's LootTableLoadEvent hands out the built table (Fabric's MODIFY gives a Builder), so the pool is appended via this accessor.
@Mixin(LootTable.class)
public interface LootTableAccessor {

    @Accessor("pools")
    List<LootPool> quest_api$getPools();

    @Accessor("pools")
    @Mutable
    void quest_api$setPools(List<LootPool> pools);
}
