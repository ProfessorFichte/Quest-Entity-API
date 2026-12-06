package com.qeapi.event;

import com.qeapi.QuestAPI;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

// Keeps a mob quest giver standing still and facing the player while that player has its quest
// window open, so it can't walk out of interaction range mid-read. The freeze is a transient
// (never saved) movement-speed modifier, released on window close, disconnect, distance, danger
// or after a safety timeout in case the close packet never arrives.
public final class QuestGiverFocus {

    private static final ResourceLocation MODIFIER_ID = QuestAPI.id("quest_menu_focus");
    private static final long TIMEOUT_TICKS = 20L * 60 * 5;

    private record Focus(Mob mob, UUID playerUuid, long startTick) {}

    private static final Map<UUID, Focus> BY_GIVER = new HashMap<>();

    private QuestGiverFocus() {}

    public static void start(ServerPlayer player, Entity giver) {
        if (!(giver instanceof Mob mob) || giver.level().isClientSide()) return;
        BY_GIVER.put(mob.getUUID(), new Focus(mob, player.getUUID(), player.server.getTickCount()));
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(MODIFIER_ID)) {
            speed.addTransientModifier(new AttributeModifier(MODIFIER_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        mob.getNavigation().stop();
    }

    // the player closed the quest window of this giver (entity id as the client knows it)
    public static void onMenuClosed(ServerPlayer player, int entityId) {
        Entity entity = player.level().getEntity(entityId);
        if (entity == null) return;
        Focus focus = BY_GIVER.get(entity.getUUID());
        if (focus != null && focus.playerUuid().equals(player.getUUID())) {
            release(entity.getUUID());
        }
    }

    public static void releasePlayer(UUID playerUuid) {
        BY_GIVER.entrySet().removeIf(e -> {
            if (!e.getValue().playerUuid().equals(playerUuid)) return false;
            unfreeze(e.getValue().mob());
            return true;
        });
    }

    public static void release(UUID giverUuid) {
        Focus focus = BY_GIVER.remove(giverUuid);
        if (focus != null) unfreeze(focus.mob());
    }

    public static void tick(MinecraftServer server) {
        if (BY_GIVER.isEmpty()) return;
        double maxDist = com.qeapi.config.QuestAPIFunctionalConfig.get().interaction_range * 2;
        Iterator<Focus> it = BY_GIVER.values().iterator();
        while (it.hasNext()) {
            Focus focus = it.next();
            Mob mob = focus.mob();
            ServerPlayer player = server.getPlayerList().getPlayer(focus.playerUuid());
            if (player == null || !mob.isAlive() || mob.isRemoved() || player.level() != mob.level()
                    || player.distanceToSqr(mob) > maxDist * maxDist
                    || server.getTickCount() - focus.startTick() > TIMEOUT_TICKS
                    || mob.hurtTime > 0 || mob.isSleeping() || mob.isPassenger()
                    || (mob instanceof Villager v && v.getBrain().hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE))) {
                unfreeze(mob);
                it.remove();
                continue;
            }
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(player, 30.0F, 30.0F);
            if (mob instanceof Villager villager) {
                villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                villager.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(player, true));
            }
        }
    }

    public static void clear() {
        for (Focus focus : BY_GIVER.values()) unfreeze(focus.mob());
        BY_GIVER.clear();
    }

    private static void unfreeze(Mob mob) {
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(MODIFIER_ID);
    }
}
