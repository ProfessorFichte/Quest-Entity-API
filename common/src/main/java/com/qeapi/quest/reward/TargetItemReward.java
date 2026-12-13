package com.qeapi.quest.reward;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

// The chosen slot must be re-validated with isValidTarget server-side, never trust the client.
// Slots are Inventory indices: 0-35 main/hotbar, 36-39 armor (feet to head), 40 offhand.
public interface TargetItemReward {
    boolean isValidTarget(Level level, ItemStack stack);

    void applyToTarget(ServerPlayer player, ItemStack stack);

    // false hides the picker and grants via QuestReward.grant instead
    default boolean usesPicker() {
        return true;
    }

    default boolean allowsSlot(Player player, int slot) {
        return true;
    }

    // true lets the quest be claimed without a pick when no valid target exists; grant(player) runs instead
    default boolean targetOptional() {
        return false;
    }

    static TargetItemReward picker(Object reward) {
        return reward instanceof TargetItemReward targeted && targeted.usesPicker() ? targeted : null;
    }

    static int slotCount(Player player) {
        return player.getInventory().getContainerSize();
    }

    static ItemStack stackAt(Player player, int slot) {
        return slot >= 0 && slot < slotCount(player) ? player.getInventory().getItem(slot) : ItemStack.EMPTY;
    }

    static boolean isCandidate(TargetItemReward targeted, Player player, int slot) {
        ItemStack stack = stackAt(player, slot);
        return !stack.isEmpty() && targeted.allowsSlot(player, slot) && targeted.isValidTarget(player.level(), stack);
    }
}
