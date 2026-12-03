package com.qeapi.util;

import com.qeapi.component.EntityQuestComponent;
import com.qeapi.config.QuestAPIVisualConfig;
import com.qeapi.quest.Quest;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// Resolves the rendered overworld speech text.
// Priority (highest to lowest):
// rendered_text.quest_api.* default lang key -> the entity assignment's overworld_message override -> the quest's own override
public final class OverworldMessageResolver {

    private OverworldMessageResolver() {}

    public static boolean shouldRender(EntityQuestComponent component) {
        return component.overworldMessageRenderOverride().orElseGet(() -> QuestAPIVisualConfig.get().overworld_text_enabled);
    }

    public static Optional<Component> resolveAvailableText(Quest quest, EntityQuestComponent component,
                                                             Entity givingEntity, String playerName) {
        if (!shouldRender(component)) {
            return Optional.empty();
        }
        Component resolved = quest.overworldAvailableTextOverride()
                .or(component::overworldAvailableTextOverride)
                .orElseGet(() -> Component.translatable("rendered_text.quest_api.quest_available_default_message"));
        return Optional.of(mutate(resolved, givingEntity, playerName));
    }

    public static Optional<Component> resolveFinishedText(Quest quest, EntityQuestComponent component,
                                                            Entity givingEntity, String playerName) {
        if (!shouldRender(component)) {
            return Optional.empty();
        }
        Component resolved = quest.overworldFinishedTextOverride()
                .or(component::overworldFinishedTextOverride)
                .orElseGet(() -> Component.translatable("rendered_text.quest_api.quest_finished_default_message"));
        return Optional.of(mutate(resolved, givingEntity, playerName));
    }

    private static Component mutate(Component text, Entity givingEntity, String playerName) {
        Map<String, String> replacements = new HashMap<>();
        replacements.put("entity_name", EntityNameResolver.resolve(givingEntity));
        replacements.put("player_name", playerName);
        return TextMutator.mutate(text, replacements);
    }
}
