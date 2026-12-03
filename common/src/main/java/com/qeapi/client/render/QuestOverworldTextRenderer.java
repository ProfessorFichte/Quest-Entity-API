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

    // same scale as QuestMarkerRenderer's billboard, so the two line up
    private static final float TEXT_WORLD_SCALE = 0.025f;
    // small gap kept between the text's bottom line and the entity's body
    private static final float ENTITY_CLEARANCE = 0.05f;

    private static final int TEXT_COLOR = 0xE0E0E0; // light grey
    private static final int OUTLINE_COLOR = 0xFF000000; // opaque black
    // outline and main text were coplanar and z-fighting/flickering into each other, same issue as
    // QuestMarkerRenderer's shadow - push the outline back a bit so it consistently loses
    private static final float OUTLINE_DEPTH_BIAS = 2f;

    // how tightly clustered quest givers have to be before they take turns showing text one at a
    // time instead of all at once
    private static final double TEXT_CLUSTER_RADIUS = 6.0;

    public static void render(Entity entity, PoseStack poseStack, MultiBufferSource buffer,
                               float partialTick, int packedLight) {
        prepare(entity).ifPresent(plan -> draw(plan, poseStack, buffer, packedLight));
    }

    // how far QuestMarkerRenderer should lift the marker so the text below it clears the entity
    public static float getMarkerLift(Entity entity) {
        return prepare(entity).map(RenderPlan::markerLift).orElse(0f);
    }

    private record RenderPlan(List<String> visibleLines, float textTop, float markerLift, float alpha,
                               boolean outlineEnabled, float outlineThickness, float outlineOpacity) {}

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
            // don't start a new one while a nearby giver is already mid-message - keeps a tight
            // cluster of quest entities from all talking over each other at once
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

        // bbHeight is the entity's actual body top, independent of the marker's own height offset
        float entityTop = entity.getBbHeight();
        float markerRestBottom = entityTop + config.quest_marker_height_offset - config.quest_marker_scale * 0.5f;

        float textWorldHeight = visibleLines.size() * LINE_HEIGHT_PX * TEXT_WORLD_SCALE;
        float requiredMarkerBottom = entityTop + ENTITY_CLEARANCE + textWorldHeight + config.overworld_text_marker_gap;
        float markerLift = Math.max(0f, requiredMarkerBottom - markerRestBottom);

        float textTop = markerRestBottom + markerLift - config.overworld_text_marker_gap;

        return Optional.of(new RenderPlan(visibleLines, textTop, markerLift, alpha,
                config.overworld_text_outline_enabled, config.overworld_text_outline_thickness,
                config.overworld_text_outline_opacity));
    }

    private static void draw(RenderPlan plan, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;

        poseStack.pushPose();
        poseStack.translate(0, plan.textTop(), 0);
        poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(TEXT_WORLD_SCALE, -TEXT_WORLD_SCALE, TEXT_WORLD_SCALE);

        List<String> lines = plan.visibleLines();
        // outline opacity is a fixed baseline (e.g. 50%), still scaled by the same fade-out alpha as the fill
        int outlineColor = withAlpha(OUTLINE_COLOR, plan.alpha() * plan.outlineOpacity());
        int textColor = withAlpha(TEXT_COLOR, plan.alpha());

        if (plan.outlineEnabled() && plan.outlineThickness() > 0) {
            float offset = plan.outlineThickness();
            // outline first, pushed a bit further from the camera than the main text so they don't fight
            poseStack.pushPose();
            poseStack.translate(0, 0, -OUTLINE_DEPTH_BIAS);
            Matrix4f outlineMatrix = poseStack.last().pose();
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                float x = -font.width(line) / 2f;
                float y = i * LINE_HEIGHT_PX;
                for (float dx = -offset; dx <= offset; dx += offset) {
                    for (float dy = -offset; dy <= offset; dy += offset) {
                        if (dx == 0 && dy == 0) continue;
                        font.drawInBatch(line, x + dx, y + dy, outlineColor, false, outlineMatrix, buffer,
                                Font.DisplayMode.NORMAL, 0, packedLight);
                    }
                }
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

    // "active" includes the fade-out tail, so a nearby waiting giver doesn't jump in mid-fade
    private static boolean isProgressActive(ClientQuestCache.OverworldMessageProgress progress, long now) {
        if (progress == null) return false;
        if (progress.fullyShownAtMs() < 0) return true;
        long fadeMs = Math.max(0, QuestAPIVisualConfig.get().overworld_text_fade_ms);
        return now - progress.fullyShownAtMs() <= VISIBLE_AFTER_REVEAL_MS + fadeMs;
    }

    // 1 while fully visible, ramping down to 0 over overworld_text_fade_ms once the visible window is up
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

    // greedy word wrap that prefers cutting after a finished sentence, then after a comma, and
    // only falls back to a plain mid-sentence word break when neither is available in the line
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
