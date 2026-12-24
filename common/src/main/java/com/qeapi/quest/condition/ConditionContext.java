package com.qeapi.quest.condition;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** The player and quest a condition is checked for. The seconds count from when the condition became active. */
public record ConditionContext(ServerPlayer player, UUID giverUuid, int elapsedSeconds) {}
