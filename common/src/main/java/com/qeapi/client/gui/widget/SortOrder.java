package com.qeapi.client.gui.widget;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

public enum SortOrder {
    DEFAULT, ASCENDING, DESCENDING;

    public <T> List<T> sort(List<T> items, Function<T, String> name) {
        if (this == DEFAULT) return items;
        Comparator<T> byName = Comparator.comparing(name, String.CASE_INSENSITIVE_ORDER);
        List<T> sorted = new ArrayList<>(items);
        sorted.sort(this == ASCENDING ? byName : byName.reversed());
        return sorted;
    }
}
