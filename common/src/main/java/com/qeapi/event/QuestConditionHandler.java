package com.qeapi.event;

import com.mrpg_lib.api.hud.HudPresets;
import com.mrpg_lib.api.hud.HudText;
import com.mrpg_lib.api.hud.RpgHudServer;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.QuestManager;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.condition.ConditionContext;
import com.qeapi.quest.condition.ConditionEvent;
import com.qeapi.quest.condition.ConditionSettings;
import com.qeapi.quest.condition.NoMovementCondition;
import com.qeapi.quest.condition.QuestCondition;
import com.qeapi.quest.condition.SoloCondition;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.stream.IntStream;

public final class QuestConditionHandler {

    private static final int COUNTDOWN_SECONDS = 10;
    private static final int FAILED_PRIORITY = 10;
    private static final int COUNTDOWN_PRIORITY = 20;

    private static final Map<LivingEntity, Set<UUID>> ATTACKERS = new WeakHashMap<>();

    private static boolean naturalRegeneration;

    private record Failure(Quest quest, QuestCondition condition) {}

    private QuestConditionHandler() {}

    public static void tickSecond(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player);
        }
    }

    private static void tickPlayer(ServerPlayer player) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        boolean changed = false;
        for (QuestProgress progress : playerData.getAllProgress().values()) {
            Quest quest = QuestManager.getQuest(progress.getQuestId()).orElse(null);
            if (quest == null || quest.conditions().isEmpty()) continue;
            List<Integer> active = activeConditions(quest, progress);
            progress.setPaused(active.stream().anyMatch(index -> quest.conditions().get(index).pausesProgress(player)));
            if (active.isEmpty()) continue;
            progress.addElapsedSecond();
            changed = true;
        }
        if (!changed) return;
        QuestEntityAccess.setPlayerData(player, playerData);
        post(player, new ConditionEvent.Second());
        checkTimers(player);
    }

    private static void checkTimers(ServerPlayer player) {
        Map<UUID, Failure> failures = new LinkedHashMap<>();
        int shortest = Integer.MAX_VALUE;
        for (Map.Entry<UUID, QuestProgress> entry : QuestEntityAccess.getPlayerData(player).getAllProgress().entrySet()) {
            QuestProgress progress = entry.getValue();
            Quest quest = QuestManager.getQuest(progress.getQuestId()).orElse(null);
            if (quest == null) continue;
            for (int index : activeConditions(quest, progress)) {
                QuestCondition condition = quest.conditions().get(index);
                int left = condition.remainingSeconds(progress.getElapsedSeconds(condition), progress.getConditionTotal(index))
                        .orElse(Integer.MAX_VALUE);
                if (left <= 0) failures.putIfAbsent(entry.getKey(), new Failure(quest, condition));
                else shortest = Math.min(shortest, left);
            }
        }
        if (shortest <= COUNTDOWN_SECONDS) sendCountdown(player, shortest);
        failures.forEach((giverUuid, failure) -> fail(player, giverUuid, failure));
    }

    /** Reports an event to all active conditions of the player and fails the quests that don't allow it. */
    public static void post(ServerPlayer player, ConditionEvent event) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        Map<UUID, Failure> failures = new LinkedHashMap<>();
        Map<UUID, QuestProgress> changed = new LinkedHashMap<>();

        for (Map.Entry<UUID, QuestProgress> entry : playerData.getAllProgress().entrySet()) {
            QuestProgress progress = entry.getValue();
            Quest quest = QuestManager.getQuest(progress.getQuestId()).orElse(null);
            if (quest == null) continue;

            for (int index : activeConditions(quest, progress)) {
                QuestCondition condition = quest.conditions().get(index);
                float before = progress.getConditionTotal(index);
                float total = condition.update(new ConditionContext(player, entry.getKey(), progress.getElapsedSeconds(condition)), event, before);
                if (total == before) continue;
                progress.setConditionTotal(index, total);
                changed.put(entry.getKey(), progress);
                if (total > condition.limit(player)) failures.putIfAbsent(entry.getKey(), new Failure(quest, condition));
            }
        }

        if (changed.isEmpty()) return;
        QuestEntityAccess.setPlayerData(player, playerData);
        changed.forEach((giverUuid, progress) -> {
            if (failures.containsKey(giverUuid)) return;
            QuestEventHandler.updateEntityComponent(player, giverUuid, progress);
            QuestEventHandler.syncProgressToClient(player, giverUuid, progress);
        });
        failures.forEach((giverUuid, failure) -> fail(player, giverUuid, failure));
    }

    public static void onEntityDied(LivingEntity entity) {
        if (entity instanceof Player || entity.getServer() == null) return;
        for (ServerPlayer player : entity.getServer().getPlayerList().getPlayers()) {
            post(player, new ConditionEvent.EntityDied(entity));
        }
    }

    public static void checkMovement(ServerPlayer player) {
        if (player.isSprinting()) post(player, new ConditionEvent.Moved(NoMovementCondition.Movement.SPRINT));
        if (player.isInWater() && !player.onGround() && !player.isPassenger()) {
            post(player, new ConditionEvent.Moved(NoMovementCondition.Movement.SWIM));
        }
        if (player.isFallFlying()) post(player, new ConditionEvent.Moved(NoMovementCondition.Movement.GLIDE));
        if (player.isPassenger()) post(player, new ConditionEvent.Moved(NoMovementCondition.Movement.RIDE));
    }

    public static void recordAttacker(LivingEntity target, ServerPlayer attacker) {
        ATTACKERS.computeIfAbsent(target, key -> new HashSet<>()).add(attacker.getUUID());
    }

    /** Runs the kill for all quests of the player, but leaves out solo quests if somebody else had a part in it. */
    public static void countKill(ServerPlayer player, LivingEntity killed, boolean ownKill, Runnable kill) {
        boolean alone = ownKill && ATTACKERS.getOrDefault(killed, Set.of()).stream().allMatch(player.getUUID()::equals);
        List<QuestProgress> leftOut = alone ? List.of() : QuestEntityAccess.getPlayerData(player).getAllProgress().values().stream()
                .filter(progress -> !progress.isPaused() && isSolo(progress)).toList();
        leftOut.forEach(progress -> progress.setPaused(true));
        try {
            kill.run();
        } finally {
            leftOut.forEach(progress -> progress.setPaused(false));
        }
    }

    private static boolean isSolo(QuestProgress progress) {
        return QuestManager.getQuest(progress.getQuestId()).filter(quest -> activeConditions(quest, progress).stream()
                .anyMatch(index -> quest.conditions().get(index) instanceof SoloCondition)).isPresent();
    }

    private static List<Integer> activeConditions(Quest quest, QuestProgress progress) {
        if (quest.conditions().isEmpty()) return List.of();
        boolean tasksDone = quest.isComplete(progress);
        return IntStream.range(0, quest.conditions().size()).filter(index -> {
            ConditionSettings settings = quest.conditions().get(index).settings();
            return (settings.startOnAccept() || progress.hasStarted()) && (!tasksDone || !settings.stopWhenTasksDone());
        }).boxed().toList();
    }

    public static void runNaturalRegeneration(Player player, Runnable heal) {
        // The client regenerates too, on another thread that shares the flag in singleplayer.
        if (!(player instanceof ServerPlayer)) {
            heal.run();
            return;
        }
        naturalRegeneration = true;
        try {
            heal.run();
        } finally {
            naturalRegeneration = false;
        }
    }

    public static void onHealed(ServerPlayer player, float amount) {
        post(player, new ConditionEvent.Healed(amount, naturalRegeneration));
    }

    public static void onPlayerDamaged(ServerPlayer player, DamageSource source, float lost) {
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != player) {
            post(attacker, new ConditionEvent.DamageDealt(player, lost));
        }
        post(player, new ConditionEvent.DamageTaken(source, lost));
    }

    // Each second outranks the one before, so the HUD replaces the number instead of queueing it.
    private static void sendCountdown(ServerPlayer player, int seconds) {
        int green = 0xFF * (seconds - 1) / (COUNTDOWN_SECONDS - 1);
        RpgHudServer.sendText(player, HudText.builder(QuestEventHandler.HUD_SOURCE, Component.literal(String.valueOf(seconds)))
                .animation(HudPresets.FADE, HudPresets.FADE_OUT)
                .timing(2, 16, 4)
                .scale(3f)
                .color(0xFF0000 | green << 8)
                .priority(COUNTDOWN_PRIORITY + COUNTDOWN_SECONDS - seconds)
                .build());
    }

    private static void fail(ServerPlayer player, UUID giverUuid, Failure failure) {
        Optional<PlayerQuestData.QuestGiverLocation> location = QuestEntityAccess.getPlayerData(player).getEntityLocation(giverUuid);
        if (!QuestEventHandler.abandonQuest(player, giverUuid)) return;
        boolean retry = failure.quest().retryAfterFail();
        if (!retry) {
            PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
            playerData.recordFailedQuest(failure.quest().id(), giverUuid,
                    location.orElseGet(() -> PlayerQuestData.QuestGiverLocation.of(player)), failure.quest().tier(), System.currentTimeMillis());
            QuestEntityAccess.setPlayerData(player, playerData);
        }
        QuestMenuTracker.closeFor(player, giverUuid);
        Component message = Component.translatable("message.quest_api.quest_failed",
                failure.quest().getDisplayName(), failure.condition().getFailureMessage());
        player.sendSystemMessage(message.copy().withStyle(ChatFormatting.RED));
        if (!retry) {
            player.sendSystemMessage(Component.translatable("message.quest_api.already_failed").withStyle(ChatFormatting.RED));
        }
        QuestEventHandler.sendHudMessage(player, message, 0xFF5555, FAILED_PRIORITY);
    }
}
