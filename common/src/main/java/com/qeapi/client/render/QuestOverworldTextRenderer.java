package com.qeapi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.qeapi.client.ClientQuestCache;
import com.qeapi.config.QuestAPIVisualConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class QuestOverworldTextRenderer {

    private static final int MAX_WIDTH_PX = 220;
    private static final int LINE_HEIGHT_PX = 10;
    private static final long VISIBLE_AFTER_REVEAL_MS = 15_000L;

    private static final float TEXT_WORLD_SCALE = 0.025f;
    private static final float ENTITY_CLEARANCE = 0.05f;

    private static final int TEXT_COLOR = 0xE0E0E0;
    private static final int SHADOW_COLOR = 0xFF000000;
    private static final float SHADOW_DEPTH_BIAS = 2f;

    private static final double TEXT_CLUSTER_RADIUS = 6.0;

    public static void render(Entity entity, PoseStack poseStack, MultiBufferSource buffer,
                               float partialTick, int packedLight) {
        prepare(entity).ifPresent(plan -> draw(plan, poseStack, buffer, packedLight));
    }

    public static float getMarkerLift(Entity entity) {
        return prepare(entity).map(RenderPlan::markerLift).orElse(0f);
    }

    private record RenderPlan(List<String> visibleLines, float textTop, float markerLift, float alpha,
                               boolean shadowEnabled, float shadowOffset, float shadowOpacity) {}

    private static Optional<RenderPlan> prepare(Entity entity) {
        if (!QuestAPIVisualConfig.get().overworld_text_enabled) return Optional.empty();

        QuestMarkerRenderer.MarkerState state = QuestMarkerRenderer.getMarkerState(entity);
        boolean finished = state == QuestMarkerRenderer.MarkerState.READY;
        if (!finished && state != QuestMarkerRenderer.MarkerState.AVAILABLE) return Optional.empty();

        UUID entityUuid = entity.getUUID();
        Component fullText = finished ? ClientQuestCache.getOverworldFinishedText(entityUuid)
                : ClientQuestCache.getOverworldAvailableText(entityUuid);
        if (fullText == null) return Optional.empty();

        QuestAPIVisualConfig config = QuestAPIVisualConfig.get();
        Font font = Minecraft.getInstance().font;

        List<String> lines = wrapText(font, fullText.getString(), MAX_WIDTH_PX);
        int totalChars = lines.stream().mapToInt(String::length).sum() + Math.max(0, lines.size() - 1);

        long now = System.currentTimeMillis();
        ClientQuestCache.OverworldMessageProgress progress = finished
                ? ClientQuestCache.getOverworldFinishedProgress(entityUuid)
                : ClientQuestCache.getOverworldAvailableProgress(entityUuid);
        if (progress == null) {
            if (isNearbyGiverAlreadyShowingText(entity, now)) {
                return Optional.empty();
            }
            progress = new ClientQuestCache.OverworldMessageProgress(now, -1);
            storeProgress(entityUuid, finished, progress);
        }

        int speedMs = Math.max(1, config.text_typewriter_speed_ms);
        int charsToShow = config.text_typewriter_enabled
                ? (int) ((now - progress.startMs()) / speedMs)
                : totalChars;
        boolean fullyRevealed = charsToShow >= totalChars;

        if (fullyRevealed && progress.fullyShownAtMs() < 0) {
            progress = new ClientQuestCache.OverworldMessageProgress(progress.startMs(), now);
            storeProgress(entityUuid, finished, progress);
        }

        if (!isProgressActive(progress, now)) {
            return Optional.empty();
        }
        float alpha = fadeAlpha(progress, now);

        List<String> visibleLines = fullyRevealed ? lines : revealLines(lines, charsToShow);
        if (visibleLines.isEmpty()) return Optional.empty();

        float entityTop = entity.getBbHeight();
        float markerRestBottom = entityTop + config.quest_marker_height_offset - config.quest_marker_scale * 0.5f;

        float textWorldHeight = visibleLines.size() * LINE_HEIGHT_PX * TEXT_WORLD_SCALE;
        float requiredMarkerBottom = entityTop + ENTITY_CLEARANCE + textWorldHeight + config.overworld_text_marker_gap;
        float markerLift = Math.max(0f, requiredMarkerBottom - markerRestBottom);

        float textTop = markerRestBottom + markerLift - config.overworld_text_marker_gap;

        return Optional.of(new RenderPlan(visibleLines, textTop, markerLift, alpha,
                config.overworld_text_shadow_enabled, config.overworld_text_shadow_offset,
                config.overworld_text_shadow_opacity));
    }

    private static void draw(RenderPlan plan, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;

        poseStack.pushPose();
        poseStack.translate(0, plan.textTop(), 0);
        poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(TEXT_WORLD_SCALE, -TEXT_WORLD_SCALE, TEXT_WORLD_SCALE);

        List<String> lines = plan.visibleLines();
        int shadowColor = withAlpha(SHADOW_COLOR, plan.alpha() * plan.shadowOpacity());
        int textColor = withAlpha(TEXT_COLOR, plan.alpha());

        if (plan.shadowEnabled() && plan.shadowOffset() > 0) {
            float offset = plan.shadowOffset();
            poseStack.pushPose();
            poseStack.translate(0, 0, -SHADOW_DEPTH_BIAS);
            Matrix4f shadowMatrix = poseStack.last().pose();
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                float x = -font.width(line) / 2f;
                float y = i * LINE_HEIGHT_PX;
                font.drawInBatch(line, x + offset, y + offset, shadowColor, false, shadowMatrix, buffer,
                        Font.DisplayMode.NORMAL, 0, packedLight);
            }
            poseStack.popPose();
        }

        Matrix4f matrix = poseStack.last().pose();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            float x = -font.width(line) / 2f;
            float y = i * LINE_HEIGHT_PX;
            font.drawInBatch(line, x, y, textColor, false, matrix, buffer,
                    Font.DisplayMode.NORMAL, 0, packedLight);
        }

        poseStack.popPose();
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Math.round(255 * Math.max(0f, Math.min(1f, alpha)));
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static boolean isNearbyGiverAlreadyShowingText(Entity self, long now) {
        AABB area = self.getBoundingBox().inflate(TEXT_CLUSTER_RADIUS);
        for (Entity other : self.level().getEntities(self, area)) {
            UUID otherUuid = other.getUUID();
            if (isProgressActive(ClientQuestCache.getOverworldAvailableProgress(otherUuid), now)) return true;
            if (isProgressActive(ClientQuestCache.getOverworldFinishedProgress(otherUuid), now)) return true;
        }
        return false;
    }

    private static boolean isProgressActive(ClientQuestCache.OverworldMessageProgress progress, long now) {
        if (progress == null) return false;
        if (progress.fullyShownAtMs() < 0) return true;
        long fadeMs = Math.max(0, QuestAPIVisualConfig.get().overworld_text_fade_ms);
        return now - progress.fullyShownAtMs() <= VISIBLE_AFTER_REVEAL_MS + fadeMs;
    }

    private static float fadeAlpha(ClientQuestCache.OverworldMessageProgress progress, long now) {
        if (progress.fullyShownAtMs() < 0) return 1f;
        long fadeMs = Math.max(0, QuestAPIVisualConfig.get().overworld_text_fade_ms);
        long sinceFullyShown = now - progress.fullyShownAtMs();
        if (fadeMs <= 0 || sinceFullyShown <= VISIBLE_AFTER_REVEAL_MS) return 1f;
        long fadeElapsed = sinceFullyShown - VISIBLE_AFTER_REVEAL_MS;
        return 1f - Math.min(1f, fadeElapsed / (float) fadeMs);
    }

    private static void storeProgress(UUID entityUuid, boolean finished, ClientQuestCache.OverworldMessageProgress progress) {
        if (finished) {
            ClientQuestCache.setOverworldFinishedProgress(entityUuid, progress);
        } else {
            ClientQuestCache.setOverworldAvailableProgress(entityUuid, progress);
        }
    }

    private static List<String> wrapText(Font font, String text, int maxWidth) {
        String trimmed = text.trim();
        if (trimmed.isEmpty() || font.width(trimmed) <= maxWidth) {
            return List.of(trimmed);
        }

        String[] words = trimmed.split("\\s+");
        List<String> lines = new ArrayList<>();
        List<String> current = new ArrayList<>();

        for (String word : words) {
            current.add(word);
            if (current.size() > 1 && font.width(String.join(" ", current)) > maxWidth) {
                int breakAt = findBreakIndex(current);
                lines.add(String.join(" ", current.subList(0, breakAt + 1)));
                current = new ArrayList<>(current.subList(breakAt + 1, current.size()));
            }
        }
        if (!current.isEmpty()) {
            lines.add(String.join(" ", current));
        }
        return lines;
    }

    private static int findBreakIndex(List<String> words) {
        int lastStrong = -1;
        int lastMedium = -1;
        for (int i = 0; i < words.size() - 1; i++) {
            char last = words.get(i).charAt(words.get(i).length() - 1);
            if (last == '.' || last == '!' || last == '?') {
                lastStrong = i;
            } else if (last == ',') {
                lastMedium = i;
            }
        }
        if (lastStrong >= 0) return lastStrong;
        if (lastMedium >= 0) return lastMedium;
        return words.size() - 2;
    }

    private static List<String> revealLines(List<String> lines, int charsToShow) {
        List<String> visible = new ArrayList<>();
        int remaining = charsToShow;
        for (String line : lines) {
            if (remaining <= 0) break;
            if (remaining >= line.length()) {
                visible.add(line);
                remaining -= line.length() + 1;
            } else {
                visible.add(line.substring(0, remaining));
                remaining = 0;
            }
        }
        return visible;
    }
}
