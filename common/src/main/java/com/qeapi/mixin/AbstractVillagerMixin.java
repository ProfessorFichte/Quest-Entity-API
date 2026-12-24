package com.qeapi.mixin;

import com.qeapi.api.QuestTaskProgress;
import com.qeapi.event.QuestConditionHandler;
import com.qeapi.quest.condition.ConditionEvent;
import com.qeapi.quest.task.TradeWithVillagerTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractVillager.class)
public abstract class AbstractVillagerMixin {

    @Inject(method = "notifyTrade", at = @At("HEAD"))
    private void quest_api$onTrade(MerchantOffer offer, CallbackInfo ci) {
        AbstractVillager self = (AbstractVillager) (Object) this;
        if (self.getTradingPlayer() instanceof ServerPlayer player) {
            QuestConditionHandler.post(player, new ConditionEvent.Traded(self));
            QuestTaskProgress.add(player, TradeWithVillagerTask.class, task -> task.matches(self), 1);
        }
    }
}
