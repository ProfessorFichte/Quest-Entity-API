package com.qeapi.mixin;

import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// Exposes Villager's private level-up logic, vanilla only runs it from rewardTradeXp() deferred 40 ticks after a trade.
@Mixin(Villager.class)
public interface VillagerXpAccessor {

    @Invoker("shouldIncreaseLevel")
    boolean quest_api$shouldIncreaseLevel();

    @Invoker("increaseMerchantCareer")
    void quest_api$increaseMerchantCareer();
}
