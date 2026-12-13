package com.qeapi.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.qeapi.event.QuestEventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Tracks block breaking for MineBlockTask; destroyBlock is core vanilla logic (not loader-specific)
// so one shared mixin covers both loaders, same as LivingEntityMixin/BrewingStandBlockEntityMixin.
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    @Shadow
    protected ServerPlayer player;

    private BlockState quest_api$minedState;

    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void quest_api$onDestroyBlockStart(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        quest_api$minedState = player.level().getBlockState(pos);
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void quest_api$onDestroyBlockEnd(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(cir.getReturnValue()) && quest_api$minedState != null) {
            QuestEventHandler.onBlockMined(player, quest_api$minedState, pos);
        }
        quest_api$minedState = null;
    }

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult quest_api$onUseOn(ItemStack stack, UseOnContext context, Operation<InteractionResult> original) {
        ItemStack used = stack.copy();
        InteractionResult result = original.call(stack, context);
        // carrots, potatoes and berries can be eaten, but planting them counts too
        if (used.getItem() instanceof BlockItem && result.indicateItemUse() && !player.isUsingItem()) {
            QuestEventHandler.onItemUsed(player, used);
        } else {
            quest_api$countInstantUse(used, result);
        }
        return result;
    }

    @WrapOperation(method = "useItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResultHolder;"))
    private InteractionResultHolder<ItemStack> quest_api$onUse(ItemStack stack, Level level, Player user, InteractionHand hand,
                                                               Operation<InteractionResultHolder<ItemStack>> original) {
        ItemStack used = stack.copy();
        InteractionResultHolder<ItemStack> result = original.call(stack, level, user, hand);
        // casting counts, reeling in does not
        if (!(used.getItem() instanceof FishingRodItem) || player.fishing != null) {
            quest_api$countInstantUse(used, result.getResult());
        }
        return result;
    }

    // items with a use duration are counted in LivingEntityMixin
    @Unique
    private void quest_api$countInstantUse(ItemStack used, InteractionResult result) {
        if (result.indicateItemUse() && used.getUseDuration(player) <= 0) {
            QuestEventHandler.onItemUsed(player, used);
        }
    }
}
