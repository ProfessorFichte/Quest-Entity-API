package com.qeapi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntity;
import com.qeapi.client.ClientQuestCache;
import com.qeapi.config.QuestAPIVisualConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.Optional;
import java.util.UUID;

public class QuestMarkerRenderer {

    public static final ResourceLocation MARKER_RED = QuestAPI.id("textures/gui/marker/quest_red.png");
    public static final ResourceLocation MARKER_GREY = QuestAPI.id("textures/gui/marker/quest_grey.png");
    public static final ResourceLocation MARKER_GREEN = QuestAPI.id("textures/gui/marker/quest_green.png");
    public static final ResourceLocation MARKER_DONE_CHECKMARK = QuestAPI.id("textures/gui/marker/green_checkmark.png");
    public static final ResourceLocation MARKER_ENRAGED = QuestAPI.id("textures/gui/marker/quest_entity_enraged.png");

    private static final float BOB_AMPLITUDE = 0.1f;
    private static final float BOB_SPEED = 0.12f;
    private static final float DELIVERY_ITEM_SPIN_SPEED = 1.5f; // degrees per tick

    // shadow and marker quad sit at the same depth, which was z-fighting (the flicker) - this just
    // pushes the shadow back a bit so it always loses
    private static final float SHADOW_DEPTH_BIAS = 0.02f;

    public static void render(Entity entity, PoseStack poseStack, MultiBufferSource buffer,
                               float partialTick, int packedLight) {
        render(entity, poseStack, buffer, partialTick, packedLight, 0f, false);
    }

    // extraHeightLift lets QuestOverworldTextRenderer push the marker up when the text below it needs more room
    public static void render(Entity entity, PoseStack poseStack, MultiBufferSource buffer,
                               float partialTick, int packedLight, float extraHeightLift, boolean nameVisible) {
        MarkerState state = getMarkerState(entity);
        if (state == MarkerState.NONE) return;

        float height = entity.getBbHeight() + QuestAPIVisualConfig.get().quest_marker_height_offset;
        if (nameVisible) {
            height = Math.max(height, aboveNameTag(entity, partialTick));
        }
        height += extraHeightLift;
        Optional<ResourceLocation> textureOverride = ClientQuestCache.getMarkerTextureOverride(entity.getUUID());
        renderAtHeight(state, height, entity.level().getGameTime(), poseStack, buffer, partialTick, packedLight, textureOverride);
    }

    // Block-position equivalent of render(Entity, ...) - a QuestBlockEntityRenderer computes its own
    // state/height (blocks have no bob-tied-to-ticking entity and no ClientQuestCache UUID baked in
    // the same way) and hands them in directly, sharing everything below with the entity path.
    public static void renderAtHeight(MarkerState state, float height, long gameTime, PoseStack poseStack,
                                       MultiBufferSource buffer, float partialTick, int packedLight,
                                       Optional<ResourceLocation> textureOverride) {
        if (state == MarkerState.NONE) return;

        QuestAPIVisualConfig config = QuestAPIVisualConfig.get();
        Minecraft mc = Minecraft.getInstance();

        poseStack.pushPose();

        poseStack.translate(0, height, 0);

        if (state == MarkerState.AVAILABLE || state == MarkerState.READY) {
            float time = (gameTime + partialTick) * BOB_SPEED;
            float bob = Mth.sin(time) * BOB_AMPLITUDE;
            poseStack.translate(0, bob, 0);
        }

        // No extra 180-degree flip here: the quad renders with RenderType.entityCutoutNoCull
        // (backface culling off), so that rotation never served a visibility purpose - it only
        // mirrored the texture horizontally.
        poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());

        poseStack.scale(config.quest_marker_scale, config.quest_marker_scale, config.quest_marker_scale);

        ResourceLocation texture = textureOverride.orElseGet(() -> switch (state) {
            case AVAILABLE -> MARKER_RED;
            case ACTIVE -> MARKER_GREY;
            case READY -> MARKER_GREEN;
            case DONE -> MARKER_DONE_CHECKMARK;
            case ENRAGED -> MARKER_ENRAGED;
            default -> MARKER_RED;
        });

        if (config.quest_marker_shadow_enabled) {
            poseStack.pushPose();
            poseStack.translate(config.quest_marker_shadow_offset, -config.quest_marker_shadow_offset, -SHADOW_DEPTH_BIAS);
            renderMarkerQuad(poseStack, buffer, texture, packedLight,
                    0f, 0f, 0f, config.quest_marker_shadow_opacity, true);
            poseStack.popPose();
        }

        renderMarkerQuad(poseStack, buffer, texture, packedLight, 1f, 1f, 1f, 1f, false);

        poseStack.popPose();
    }

    // entityCutoutNoCull is alpha-tested, not blended, so a reduced alpha there still draws fully
    // opaque - the shadow pass needs entityTranslucent instead to actually show through.
    private static void renderMarkerQuad(PoseStack poseStack, MultiBufferSource buffer,
                                          ResourceLocation texture, int packedLight,
                                          float red, float green, float blue, float alpha,
                                          boolean translucent) {
        RenderType renderType = translucent ? RenderType.entityTranslucent(texture) : RenderType.entityCutoutNoCull(texture);
        VertexConsumer vertexConsumer = buffer.getBuffer(renderType);
        Matrix4f matrix = poseStack.last().pose();

        float halfSize = 0.5f;

        vertexConsumer.addVertex(matrix, -halfSize, -halfSize, 0)
                .setColor(red, green, blue, alpha)
                .setUv(0, 1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 0, 1);

        vertexConsumer.addVertex(matrix, halfSize, -halfSize, 0)
                .setColor(red, green, blue, alpha)
                .setUv(1, 1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 0, 1);

        vertexConsumer.addVertex(matrix, halfSize, halfSize, 0)
                .setColor(red, green, blue, alpha)
                .setUv(1, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 0, 1);

        vertexConsumer.addVertex(matrix, -halfSize, halfSize, 0)
                .setColor(red, green, blue, alpha)
                .setUv(0, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 0, 1);
    }

    public static MarkerState getMarkerState(Entity entity) {
        // shouldShowQuestMarker is evaluated on the server and arrives with the sync packet
        if (entity instanceof QuestEntity && ClientQuestCache.isMarkerHidden(entity.getUUID())) {
            return MarkerState.NONE;
        }

        return getMarkerState(entity.getUUID());
    }

    // Shared by the entity path above and QuestBlockEntityRenderer - ClientQuestCache is keyed by
    // giver UUID regardless of whether the giver is a real entity or a QuestBlockEntity's
    // deterministic UUID (see QuestBlockEntity.getGiverUuid), so this half needs no block-specific version.
    public static MarkerState getMarkerState(UUID giverUuid) {
        if (ClientQuestCache.isEnraged(giverUuid)) {
            return MarkerState.ENRAGED;
        }

        if (ClientQuestCache.hasQuests(giverUuid)) {
            if (ClientQuestCache.hasActiveQuest(giverUuid)) {
                if (ClientQuestCache.isQuestReadyToClaim(giverUuid)) {
                    return MarkerState.READY; // Green - ready to claim
                }
                return MarkerState.ACTIVE; // Grey - quest in progress
            }
            if (ClientQuestCache.allQuestsCompleted(giverUuid)) {
                return MarkerState.DONE; // Green checkmark, static - nothing left to accept
            }
            return MarkerState.AVAILABLE; // Red - quests available
        }

        return MarkerState.NONE;
    }

    public static boolean shouldRender(Entity entity) {
        return getMarkerState(entity) != MarkerState.NONE;
    }

    // Entirely independent of the exclamation-mark state above - the item this entity wants, not
    // "does it have quests".
    public static boolean shouldRenderDeliveryItem(Entity entity) {
        ItemStack item = ClientQuestCache.getDeliveryTargetItem(entity.getUUID());
        return item != null && !item.isEmpty();
    }

    // Same bob-animation math as render() above, plus a slow spin so the icon reads from every
    // angle as the camera orbits. The enchantment-glint override forces the shimmering foil
    // overlay regardless of whether the item is actually enchanted - cheapest reliable "glowing"
    // look available through the normal item render path, applied only to this display copy.
    public static void renderDeliveryItem(Entity entity, PoseStack poseStack, MultiBufferSource buffer,
                                           float partialTick, int packedLight, boolean nameVisible) {
        ItemStack item = ClientQuestCache.getDeliveryTargetItem(entity.getUUID());
        if (item == null || item.isEmpty()) return;

        ItemStack displayStack = item.copy();
        displayStack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);

        QuestAPIVisualConfig config = QuestAPIVisualConfig.get();
        Minecraft mc = Minecraft.getInstance();

        poseStack.pushPose();

        float height = entity.getBbHeight() + config.delivery_item_height_offset;
        if (nameVisible) {
            height = Math.max(height, aboveNameTag(entity, partialTick));
        }
        poseStack.translate(0, height, 0);

        float time = (entity.level().getGameTime() + partialTick) * BOB_SPEED;
        float bob = Mth.sin(time) * BOB_AMPLITUDE;
        poseStack.translate(0, bob, 0);

        poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());

        float spin = (entity.level().getGameTime() + partialTick) * DELIVERY_ITEM_SPIN_SPEED;
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));

        poseStack.scale(config.delivery_item_scale, config.delivery_item_scale, config.delivery_item_scale);

        mc.getItemRenderer().renderStatic(displayStack, ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY,
                poseStack, buffer, entity.level(), 0);

        poseStack.popPose();
    }

    // lowest height that keeps a floating icon clear of the vanilla name tag
    private static float aboveNameTag(Entity entity, float partialTick) {
        Vec3 tag = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getViewYRot(partialTick));
        if (tag == null) return 0f;
        return (float) tag.y + 0.5f + QuestAPIVisualConfig.get().name_tag_icon_gap;
    }

    public enum MarkerState {
        NONE,       // No marker
        AVAILABLE,  // Red animated marker - quests available, none active
        ACTIVE,     // Grey static marker - quest in progress
        READY,      // Green animated marker - quest complete, ready to claim
        DONE,       // Green checkmark, static marker - every quest already completed
        ENRAGED     // Static marker - entity refuses to interact (hit cooldown)
    }
}
