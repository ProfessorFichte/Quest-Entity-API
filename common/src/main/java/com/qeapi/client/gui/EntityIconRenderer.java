package com.qeapi.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

final class EntityIconRenderer {

    private static final int SIZE = 14;
    private static final int HALF_WIDTH = 9;

    // The ghast model is far bigger than its 4x4 hitbox, its tentacles hang about 4 blocks below the feet.
    private static final float GHAST_MODEL_HEIGHT = 8.2f;
    private static final float GHAST_MODEL_BELOW_FEET = 4.1f;

    private EntityIconRenderer() {}

    // x is the horizontal center, y the line the entity stands on
    static void render(GuiGraphics graphics, int x, int y, Entity entity) {
        int left = x - HALF_WIDTH;
        int top = y - SIZE - 2;
        int right = x + HALF_WIDTH;
        int bottom = y + 2;
        graphics.fill(left, top, right, bottom, 0xFFC0C0C0);

        boolean ghast = entity.getType() == EntityType.GHAST;
        float scale = SIZE / (ghast ? GHAST_MODEL_HEIGHT : Math.max(entity.getBbWidth(), entity.getBbHeight()));
        float lift = ghast ? GHAST_MODEL_BELOW_FEET * scale : 0f;

        graphics.flush();
        graphics.enableScissor(left, top, right, bottom);

        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();
        poseStack.translate(x, y - lift, 50);
        poseStack.scale(scale, -scale, scale);

        if (entity instanceof LivingEntity living) {
            living.yBodyRot = 0;
            living.yBodyRotO = 0;
            living.yHeadRot = 0;
            living.yHeadRotO = 0;
            living.setYRot(0);
            living.setXRot(0);
        }

        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        try {
            dispatcher.render(entity, 0, 0, 0, 0, 1.0f, poseStack, graphics.bufferSource(), 0xF000F0);
            graphics.flush();
        } finally {
            dispatcher.setRenderShadow(true);
            poseStack.popPose();
            graphics.disableScissor();
        }
    }
}
