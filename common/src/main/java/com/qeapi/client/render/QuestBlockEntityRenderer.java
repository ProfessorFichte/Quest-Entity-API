package com.qeapi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.qeapi.block.QuestBlock;
import com.qeapi.block.QuestBlockEntity;
import com.qeapi.client.ClientQuestCache;
import com.qeapi.config.QuestAPIVisualConfig;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

// Block-position counterpart to QuestMarkerRenderer's entity path - reuses the same quad-drawing
// internals (see QuestMarkerRenderer.renderAtHeight), just driven by a QuestBlockEntity's own state
// instead of an Entity's bounding box/ticking.
public class QuestBlockEntityRenderer implements BlockEntityRenderer<QuestBlockEntity> {

    public QuestBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(QuestBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                        MultiBufferSource buffer, int packedLight, int packedOverlay) {
        var level = blockEntity.getLevel();
        if (level == null) {
            return;
        }

        if (blockEntity.getBlockState().getBlock() instanceof QuestBlock questBlock
                && !questBlock.shouldShowQuestMarker(blockEntity.getBlockState(), level, blockEntity.getBlockPos())) {
            return;
        }

        QuestMarkerRenderer.MarkerState state = QuestMarkerRenderer.getMarkerState(blockEntity.getGiverUuid());
        if (state == QuestMarkerRenderer.MarkerState.NONE) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);

        float height = 1.0f + QuestAPIVisualConfig.get().quest_marker_height_offset;
        var textureOverride = ClientQuestCache.getMarkerTextureOverride(blockEntity.getGiverUuid());
        QuestMarkerRenderer.renderAtHeight(state, height, level.getGameTime(), poseStack, buffer, partialTick, packedLight, textureOverride);

        poseStack.popPose();
    }
}
