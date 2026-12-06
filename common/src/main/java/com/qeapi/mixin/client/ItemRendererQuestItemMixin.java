package com.qeapi.mixin.client;

import com.qeapi.client.QuestItemModels;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemRenderer.class)
public abstract class ItemRendererQuestItemMixin {

    @Inject(method = "getModel", at = @At("RETURN"), cancellable = true)
    private void quest_api$questItemModel(ItemStack stack, Level level, LivingEntity entity, int seed,
                                          CallbackInfoReturnable<BakedModel> cir) {
        BakedModel model = QuestItemModels.resolve(stack, cir.getReturnValue());
        if (model != cir.getReturnValue()) cir.setReturnValue(model);
    }
}
