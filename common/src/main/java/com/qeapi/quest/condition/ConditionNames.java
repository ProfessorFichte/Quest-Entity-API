package com.qeapi.quest.condition;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

final class ConditionNames {

    private static final int MAX_NAMES = 4;

    private ConditionNames() {}

    static Component join(List<Component> names) {
        MutableComponent result = Component.empty();
        for (int i = 0; i < Math.min(names.size(), MAX_NAMES); i++) {
            if (i > 0) result.append(", ");
            result.append(names.get(i));
        }
        return names.size() <= MAX_NAMES ? result
                : Component.translatable("condition.quest_api.and_more", result, names.size() - MAX_NAMES);
    }

    static Component tag(String kind, TagKey<?> tag) {
        return translated("tag." + kind, tag.location());
    }

    static Component translated(String prefix, ResourceLocation id) {
        return Component.translatableWithFallback(prefix + "." + id.getNamespace() + "." + id.getPath().replace('/', '.'), readable(id));
    }

    static Component spell(ResourceLocation id) {
        return Component.translatableWithFallback("spell." + id.getNamespace() + "." + id.getPath() + ".name", readable(id));
    }

    static Component spellSchool(ResourceLocation id) {
        return Component.translatable("condition.quest_api.spell_kind", readable(id));
    }

    static String readable(ResourceLocation id) {
        String name = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
        return Arrays.stream(name.split("_")).filter(word -> !word.isEmpty())
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" "));
    }

    static String number(float value) {
        return value == Math.rint(value) ? String.valueOf((int) value) : String.valueOf(value);
    }
}
