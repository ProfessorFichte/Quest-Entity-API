package com.qeapi.util;

import com.qeapi.mixin.MobPersistenceAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

// Delivery targets must not despawn while a quest waits on them.
// The tag remembers that the quest made them persistent, so only those are released again.
public final class QuestPersistence {

    public static final String TAG = "quest_api_persisted";

    private QuestPersistence() {}

    public static void hold(Entity entity) {
        if (!(entity instanceof Mob mob) || mob.isPersistenceRequired()) return;
        mob.setPersistenceRequired();
        mob.addTag(TAG);
    }

    public static void release(Entity entity) {
        if (!(entity instanceof Mob mob) || !mob.getTags().contains(TAG)) return;
        mob.removeTag(TAG);
        ((MobPersistenceAccessor) mob).quest_api$setPersistenceRequired(false);
    }
}
