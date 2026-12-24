package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Totals that count the seconds a rule is broken in a row. The limit of such a condition is its grace_seconds. */
final class GracePeriod {

    private static final float KEPT = -1;

    private GracePeriod() {}

    static MapCodec<Integer> field(int defaultSeconds) {
        return Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("grace_seconds", defaultSeconds);
    }

    static float next(ServerPlayer player, QuestCondition condition, float total, boolean broken, int graceSeconds) {
        if (!broken) return 0;
        float next = Math.max(total, 0) + 1;
        if (next <= graceSeconds) {
            player.displayClientMessage(Component.translatable("message.quest_api.condition_warning",
                    condition.getDisplayText(), (int) (graceSeconds + 1 - next)).withStyle(ChatFormatting.RED), true);
        }
        return next;
    }

    /** The rule only starts to count once the player has met it, for example after entering the area. */
    static float nextOnceKept(ServerPlayer player, QuestCondition condition, float total, boolean kept, int graceSeconds) {
        if (kept) return KEPT;
        return total == 0 ? 0 : next(player, condition, total, true, graceSeconds);
    }
}
