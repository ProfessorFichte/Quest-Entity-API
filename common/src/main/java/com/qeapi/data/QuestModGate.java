package com.qeapi.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.qeapi.QuestAPI;
import com.qeapi.compat.ModCompatUtil;
import com.qeapi.quest.task.SkippedTask;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

// Drops single quest elements that need a mod which isn't loaded, before the quest JSON is parsed.
// An element needs a mod when it says so ("required_mod") or when its type's namespace is a mod id
// that isn't loaded (all compat types are namespaced by their mod, e.g. dungeon_difficulty:...).
// Runs on the server only: clients get the already gated quest through the sync packets, so
// task and reward indices always match between both sides.
//  - tasks become a quest_api:skipped placeholder, keeping progress indices, task_order and {amount_i} stable
//  - rewards, requirements, enhance operations and choice-pool options are removed
public final class QuestModGate {

    private QuestModGate() {}

    // true when at least one real task is left
    public static boolean apply(ResourceLocation questId, JsonObject quest) {
        boolean anyTaskLeft = false;
        if (quest.get("tasks") instanceof JsonArray tasks) {
            for (int i = 0; i < tasks.size(); i++) {
                if (!(tasks.get(i) instanceof JsonObject task)) continue;
                Optional<String> missing = missingMod(task, "task");
                if (missing.isPresent()) {
                    JsonObject skipped = new JsonObject();
                    skipped.addProperty("task", SkippedTask.TYPE_ID.toString());
                    skipped.addProperty("original_type", typeOf(task, "task"));
                    skipped.addProperty("required_mod", missing.get());
                    tasks.set(i, skipped);
                    QuestAPI.LOGGER.debug("Quest {}: task {} skipped, mod '{}' is not loaded", questId, i, missing.get());
                } else {
                    anyTaskLeft = true;
                }
            }
        }

        if (quest.get("requirements") instanceof JsonArray requirements) {
            removeMissing(questId, requirements, "requirement");
        }

        if (quest.get("rewards") instanceof JsonArray rewards) {
            for (int i = rewards.size() - 1; i >= 0; i--) {
                if (!(rewards.get(i) instanceof JsonObject entry)) continue;
                if (entry.get("options") instanceof JsonArray options) {
                    gateChoicePool(questId, entry, options);
                    if (options.isEmpty()) rewards.remove(i);
                } else if (!keepReward(questId, entry)) {
                    rewards.remove(i);
                }
            }
        }
        return anyTaskLeft;
    }

    private static void gateChoicePool(ResourceLocation questId, JsonObject pool, JsonArray options) {
        for (int i = options.size() - 1; i >= 0; i--) {
            if (!(options.get(i) instanceof JsonObject option)) continue;
            if (!(option.get("reward") instanceof JsonObject reward) || !keepReward(questId, reward)) {
                options.remove(i);
            }
        }
        if (pool.has("pick") && pool.get("pick").isJsonPrimitive()) {
            int pick = pool.get("pick").getAsInt();
            if (pick > options.size() && !options.isEmpty()) pool.addProperty("pick", options.size());
        }
    }

    // also filters the operations of enhance_item / enhance_equipment; such a reward goes when none is left
    private static boolean keepReward(ResourceLocation questId, JsonObject reward) {
        Optional<String> missing = missingMod(reward, "reward");
        if (missing.isPresent()) {
            QuestAPI.LOGGER.debug("Quest {}: reward {} left out, mod '{}' is not loaded", questId, typeOf(reward, "reward"), missing.get());
            return false;
        }
        if (reward.get("operations") instanceof JsonArray operations) {
            removeMissing(questId, operations, "type");
            return !operations.isEmpty();
        }
        return true;
    }

    private static void removeMissing(ResourceLocation questId, JsonArray array, String typeKey) {
        for (int i = array.size() - 1; i >= 0; i--) {
            if (!(array.get(i) instanceof JsonObject element)) continue;
            Optional<String> missing = missingMod(element, typeKey);
            if (missing.isPresent()) {
                QuestAPI.LOGGER.debug("Quest {}: {} {} left out, mod '{}' is not loaded",
                        questId, typeKey, typeOf(element, typeKey), missing.get());
                array.remove(i);
            }
        }
    }

    private static Optional<String> missingMod(JsonObject element, String typeKey) {
        JsonElement required = element.get("required_mod");
        if (required != null && required.isJsonPrimitive()) {
            String mod = required.getAsString();
            if (!ModCompatUtil.isModLoaded(mod)) return Optional.of(mod);
        }
        String type = typeOf(element, typeKey);
        ResourceLocation typeId = ResourceLocation.tryParse(type);
        if (typeId == null) return Optional.empty();
        String namespace = typeId.getNamespace();
        if (namespace.equals("minecraft") || namespace.equals(QuestAPI.MOD_ID)) return Optional.empty();
        return ModCompatUtil.isModLoaded(namespace) ? Optional.empty() : Optional.of(namespace);
    }

    private static String typeOf(JsonObject element, String typeKey) {
        JsonElement type = element.get(typeKey);
        return type != null && type.isJsonPrimitive() ? type.getAsString() : "";
    }
}
