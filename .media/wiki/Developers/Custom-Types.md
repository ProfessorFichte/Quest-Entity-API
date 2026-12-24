# Custom Tasks, Rewards and Requirements

Other mods can add their own task, reward and requirement types. Your types then work in quest JSON like the built-in ones, for example `{"task": "mymod:feed_villager", "amount": 3}`.

The `QuestTask`, `QuestReward` and `QuestRequirement` interfaces are no longer sealed. The type registries behind them are thread-safe now.

## Registering a type

Register your types with `QuestTypes` in your common init. Quests are synced to the client with these codecs, so the client needs the same types as the server.

```java
QuestTypes.registerTask(ResourceLocation id, MapCodec<T> codec);
QuestTypes.registerReward(ResourceLocation id, MapCodec<T> codec);
QuestTypes.registerRequirement(ResourceLocation id, MapCodec<T> codec);
QuestTypes.registerCondition(ResourceLocation id, MapCodec<T> codec);
```

If an ID is registered twice, Quest API logs a warning and the later registration wins.

## Shared task fields

`TaskBase` holds the fields every task has: `task_order`, `choice_group` and `texture_override_id`. Add its codec to your own task with `TaskBase.MAP_CODEC.forGetter(...)` and return the stored fields from `taskOrder()`, `choiceGroup()` and `textureOverrideId()`. See [Tasks](Tasks) for what they do.

## Language keys

Quest API looks up the display text with these keys:

- `task.<namespace>.<id>`
- `reward.<namespace>.<id>`
- `requirement.<namespace>.<id>`
- `requirement.<namespace>.<id>.failure` for the message shown when a requirement is not met

## Custom conditions

Implement `QuestCondition` for a rule that fails the quest when it is broken, see [Conditions](Conditions).

- `settings()` holds the shared fields (`start_on_accept`, `stop_when_tasks_done`, `texture_override_id`). Add `ConditionSettings.MAP_CODEC` to your codec and return the value here, `withSettings(...)` returns a copy with other settings.
- `measure(player, event)` returns how much a `ConditionEvent` counts, for example the damage taken, or 1 for something forbidden. The totals are saved with the quest progress.
- `limit(player)` is the total that is still allowed, 0 by default. The quest fails when the total goes above it.
- `update(context, event, total)` returns the new total. Override it instead of `measure` if the total can also go down.
- For rules without an event react to `ConditionEvent.Second`, it is posted once per second.
- `pausesProgress(player)` stops all task progress while it returns `true`, instead of failing the quest.
- `remainingSeconds(elapsedSeconds, total)` is only needed for conditions with a timer. The quest fails at 0, the GUI and the tracker show the time left.
- `getDisplayText()` is the line in the quest window. The reason in the "Quest failed" message comes from the language key `condition.<namespace>.<id>.failure`.
- The icon is `textures/gui/icons/conditions/<id>.png` in your namespace, 16x16. Override `getDisplayTexture()` for another path.
- `getPreview()` returns the entities, items, effects or spells shown as icons in the tooltip, see `ConditionPreview`. Without any there is no tooltip.

The built-in events are the records in `ConditionEvent`. For your own event implement the interface and call `QuestConditionHandler.post(player, event)` on the server.

## Icons for rewards and requirements

Rewards and requirements usually show an item icon. If a reward or requirement has no item, override `getDisplayTexture()` to return a sprite instead. Tasks have the same method.

## Counting progress

`QuestTaskProgress` moves progress from your own events, one player at a time.

- `add(player, TaskClass, filter, amount)` adds to every matching task.
- `set(player, TaskClass, valueFunction)` sets progress for "reach X" style tasks. It only moves progress up, never down.

Both only count unlocked tasks of the player's active quests, never go past the task's target, sync the change to the client and check for quest completion. Both return how many tasks changed.

## Running code on accept

`QuestTask.onAccepted(player, progress, taskIndex)` runs right after the player accepts the quest. Use it to count a goal the player already reached. The default does nothing.

## Full example

This is a task that counts villagers the player feeds. It is one class plus the registration and the event hook.

```java
package com.mymod.quest;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import com.qeapi.api.QuestTaskProgress;
import com.qeapi.api.QuestTypes;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.task.QuestTask;
import com.qeapi.quest.task.TaskBase;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public record FeedVillagerTask(int amount, TaskBase base) implements QuestTask {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("mymod", "feed_villager");
    public static final MapCodec<FeedVillagerTask> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("amount", 1).forGetter(FeedVillagerTask::amount),
            TaskBase.MAP_CODEC.forGetter(FeedVillagerTask::base)
    ).apply(i, FeedVillagerTask::new));

    public static void register() {
        QuestTypes.registerTask(ID, CODEC);
    }

    public static void onVillagerFed(ServerPlayer player) {
        QuestTaskProgress.add(player, FeedVillagerTask.class, task -> true, 1);
    }

    @Override
    public ResourceLocation getTypeId() {
        return ID;
    }

    @Override
    public Component getDisplayText(QuestProgress progress, int taskIndex) {
        int current = Math.min(progress.getTaskProgress(taskIndex), amount);
        return Component.translatable(getDefaultTranslationKey(), current, amount);
    }

    @Override
    public String getDefaultTranslationKey() {
        return "task.mymod.feed_villager";
    }

    @Override
    public int getTargetAmount() {
        return amount;
    }

    @Override
    public Optional<ResourceLocation> textureOverrideId() {
        return base.textureOverrideId();
    }

    @Override
    public Optional<Integer> taskOrder() {
        return base.taskOrder();
    }

    @Override
    public Optional<String> choiceGroup() {
        return base.choiceGroup();
    }
}
```

Call `FeedVillagerTask.register()` from your common init, and call `FeedVillagerTask.onVillagerFed(player)` from wherever you handle the feeding. The language file needs a matching entry, for example `"task.mymod.feed_villager": "Feed villagers: %1$s/%2$s"`.

## Optional integration

If your mod should work with Quest API but not need it, add Quest API as an optional dependency. Register your types only when it is loaded.

```java
if (FabricLoader.getInstance().isModLoaded("quest_api")) { // NeoForge: ModList.get().isLoaded("quest_api")
    FeedVillagerTask.register();
}
```

Use `compileOnly` against Quest API in your build, so it is not bundled. In `neoforge.mods.toml`, declare it as an optional dependency with `versionRange = "[1.0.0,)"`. Keep the registration code in its own class, so it is only loaded when Quest API is present. The Lore API and Reputation API do this for their quest types, see their `compat/quest` packages.

See [Compatibility Notes](Compatibility-Notes) for how missing optional mods are handled.

## Namespace = mod id

Register your types under your mod id as namespace. Quest API uses the namespace to leave a single task, reward or requirement out of a quest when your mod is not installed, instead of dropping the whole quest. See [Optional elements](../Datapacks/Quests#optional-elements).
