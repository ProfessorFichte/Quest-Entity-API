package com.qeapi.mixin;

import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.Container;
import net.minecraft.world.phys.BlockHitResult;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.qeapi.event.QuestConditionHandler;
import com.qeapi.event.QuestEventHandler;
import com.qeapi.quest.condition.ConditionEvent;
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
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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
            QuestConditionHandler.post(player, new ConditionEvent.BlockBroken(quest_api$minedState, pos.immutable()));
            QuestEventHandler.onBlockMined(player, quest_api$minedState, pos);
        }
        quest_api$minedState = null;
    }

    @WrapMethod(method = "useItemOn")
    private InteractionResult quest_api$onOpenBlock(ServerPlayer user, Level level, ItemStack stack, InteractionHand hand,
                                                    BlockHitResult hit, Operation<InteractionResult> original) {
        AbstractContainerMenu menuBefore = user.containerMenu;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        BlockEntity blockEntity = level.getBlockEntity(pos);
        InteractionResult result = original.call(user, level, stack, hand, hit);
        if (user.containerMenu != menuBefore && user.containerMenu != user.inventoryMenu) {
            boolean storage = blockEntity instanceof Container || blockEntity instanceof EnderChestBlockEntity;
            QuestConditionHandler.post(user, new ConditionEvent.BlockOpened(state, pos, storage));
        }
        return result;
    }

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult quest_api$onUseOn(ItemStack stack, UseOnContext context, Operation<InteractionResult> original) {
        ItemStack used = stack.copy();
        BlockPos placePos = used.getItem() instanceof BlockItem ? new BlockPlaceContext(context).getClickedPos() : null;
        InteractionResult result = original.call(stack, context);
        if (used.getItem() instanceof BlockItem blockItem && result.indicateItemUse() && !player.isUsingItem()) {
            BlockState placed = player.level().getBlockState(placePos);
            boolean wasPlaced = placed.is(blockItem.getBlock());
            if (wasPlaced) QuestConditionHandler.post(player, new ConditionEvent.BlockPlaced(placed, placePos));
            QuestEventHandler.onItemUsed(player, used);
            if (wasPlaced) QuestEventHandler.onBlockPlaced(player, placed, placePos);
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
        if (!(used.getItem() instanceof FishingRodItem) || player.fishing != null) {
            quest_api$countInstantUse(used, result.getResult());
        }
        return result;
    }

    @Unique
    private void quest_api$countInstantUse(ItemStack used, InteractionResult result) {
        if (result.indicateItemUse() && used.getUseDuration(player) <= 0) {
            QuestConditionHandler.post(player, new ConditionEvent.ItemUsed(used));
            QuestEventHandler.onItemUsed(player, used);
        }
    }
}
