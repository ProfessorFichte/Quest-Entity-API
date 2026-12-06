package com.qeapi.mixin;

import com.qeapi.event.QuestEventHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Tracks Smithing Table results for SmithingTask. onTake only fires once mayPickup confirmed a
// matching recipe, so itemStack here is always the actual smithed result.
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuMixin {

    // Shift-click (quickMoveStack) calls onTake only after moving the result out, so the stack passed
    // in is already empty; the last computed result is kept here as the real taken item.
    @Unique
    private ItemStack quest_api$lastResult = ItemStack.EMPTY;

    @Inject(method = "createResult", at = @At("TAIL"))
    private void quest_api$rememberResult(CallbackInfo ci) {
        SmithingMenu self = (SmithingMenu) (Object) this;
        quest_api$lastResult = self.getSlot(self.getResultSlot()).getItem().copy();
    }

    @Inject(method = "onTake", at = @At("HEAD"))
    private void quest_api$onSmithingTake(Player player, ItemStack itemStack, CallbackInfo ci) {
        ItemStack taken = itemStack.isEmpty() ? quest_api$lastResult : itemStack;
        if (player instanceof ServerPlayer serverPlayer) {
            QuestEventHandler.onItemSmithed(serverPlayer, taken);
        }
    }
}
