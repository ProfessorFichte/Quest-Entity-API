package com.qeapi.datagen;

import java.util.LinkedHashMap;
import java.util.Map;

final class LangEntries {

    private static final Map<String, String> ENTRIES = new LinkedHashMap<>();

    private LangEntries() {}

    static void add(String key, String value) {
        ENTRIES.put(key, value);
    }

    static Map<String, String> getAll() {
        return ENTRIES;
    }

    static void clear() {
        ENTRIES.clear();
    }
}
