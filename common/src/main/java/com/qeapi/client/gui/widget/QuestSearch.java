package com.qeapi.client.gui.widget;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

public final class QuestSearch {

    private QuestSearch() {}

    // Keys the value function answers with null are ignored.
    public static <T> List<T> filter(List<T> items, String query, Function<T, String> name,
                                     BiFunction<T, String, String> value) {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) return items;

        if (!trimmed.contains(":")) {
            String needle = trimmed.toLowerCase(Locale.ROOT);
            return items.stream()
                    .filter(item -> name.apply(item).toLowerCase(Locale.ROOT).contains(needle))
                    .toList();
        }

        Map<String, List<String>> filters = parseFilterSyntax(trimmed);
        return items.stream().filter(item -> matchesFilters(item, filters, value)).toList();
    }

    public static Map<String, List<String>> parseFilterSyntax(String query) {
        Map<String, List<String>> result = new HashMap<>();
        for (String segment : query.split(";")) {
            String trimmedSegment = segment.trim();
            int colon = trimmedSegment.indexOf(':');
            if (colon < 0) continue;

            String key = trimmedSegment.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String valuesPart = trimmedSegment.substring(colon + 1).trim();
            if (valuesPart.startsWith("[") && valuesPart.endsWith("]")) {
                valuesPart = valuesPart.substring(1, valuesPart.length() - 1);
            }

            List<String> values = new ArrayList<>();
            for (String v : valuesPart.split(",")) {
                String trimmedValue = v.trim().toLowerCase(Locale.ROOT);
                if (!trimmedValue.isEmpty()) values.add(trimmedValue);
            }
            if (!values.isEmpty()) {
                result.put(key, values);
            }
        }
        return result;
    }

    private static <T> boolean matchesFilters(T item, Map<String, List<String>> filters,
                                              BiFunction<T, String, String> value) {
        for (Map.Entry<String, List<String>> filter : filters.entrySet()) {
            String actual = value.apply(item, filter.getKey());
            if (actual != null && !filter.getValue().contains(actual.toLowerCase(Locale.ROOT))) return false;
        }
        return true;
    }
}
