package com.qeapi.mixin;

import com.qeapi.event.QuestEventHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Input slot is still the pre-operation stack at HEAD, AnvilTask compares it to the result to detect a real repair.
// Read via getSlot() instead of @Shadow, Mixin can't reliably refmap an inherited field.
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {

    // Shift-click calls onTake after moving the result out, so the last computed result is kept as the taken item.
    @Unique
    private ItemStack quest_api$lastResult = ItemStack.EMPTY;

    @Inject(method = "createResult", at = @At("TAIL"))
    private void quest_api$rememberResult(CallbackInfo ci) {
        AnvilMenu self = (AnvilMenu) (Object) this;
        quest_api$lastResult = self.getSlot(self.getResultSlot()).getItem().copy();
    }

    // Another mod can replace createResult and skip the hook above, so the result is also read before a take.
    @Inject(method = "mayPickup", at = @At("HEAD"))
    private void quest_api$rememberResultOnPickup(Player player, boolean hasStack, CallbackInfoReturnable<Boolean> cir) {
        AnvilMenu self = (AnvilMenu) (Object) this;
        ItemStack result = self.getSlot(self.getResultSlot()).getItem();
        if (!result.isEmpty()) {
            quest_api$lastResult = result.copy();
        }
    }

    @Inject(method = "onTake", at = @At("HEAD"))
    private void quest_api$onAnvilTake(Player player, ItemStack itemStack, CallbackInfo ci) {
        ItemStack taken = itemStack.isEmpty() ? quest_api$lastResult : itemStack;
        if (!(player instanceof ServerPlayer serverPlayer)) return;

        AnvilMenu self = (AnvilMenu) (Object) this;
        ItemStack before = self.getSlot(AnvilMenu.INPUT_SLOT).getItem().copy();
        QuestEventHandler.onAnvilUsed(serverPlayer, before, taken);
    }
}
