package com.qeapi.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.qeapi.client.render.QuestMarkerRenderer;
import com.qeapi.client.render.QuestOverworldTextRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity> extends EntityRenderer<T> {

    protected LivingEntityRendererMixin(EntityRendererProvider.Context context) {
        super(context);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("TAIL"))
    private void quest_api$renderQuestMarker(T entity, float entityYaw, float partialTick,
                                           PoseStack poseStack, MultiBufferSource buffer,
                                           int packedLight, CallbackInfo ci) {
        boolean nameVisible = this.shouldShowName(entity) && this.entityRenderDispatcher.distanceToSqr(entity) <= 4096.0;
        if (QuestMarkerRenderer.shouldRender(entity)) {
            float markerLift = QuestOverworldTextRenderer.getMarkerLift(entity);
            QuestMarkerRenderer.render(entity, poseStack, buffer, partialTick, packedLight, markerLift, nameVisible);
        }
        if (QuestMarkerRenderer.shouldRenderDeliveryItem(entity)) {
            QuestMarkerRenderer.renderDeliveryItem(entity, poseStack, buffer, partialTick, packedLight, nameVisible);
        }
        if (QuestMarkerRenderer.shouldRenderKillTarget(entity)) {
            QuestMarkerRenderer.renderKillTarget(entity, poseStack, buffer, partialTick, packedLight, nameVisible);
        }
        QuestOverworldTextRenderer.render(entity, poseStack, buffer, partialTick, packedLight);
    }
}
