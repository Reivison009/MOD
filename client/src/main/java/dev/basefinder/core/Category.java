package dev.basefinder.core;

import java.util.ArrayList;
import java.util.List;

/** Module categories with fixed display order. */
public enum Category {
    COMBAT("Combat"),
    VISUALS("Visuals"),
    MISC("Misc"),
    BLATANT("Blatant"),
    DONUT("Donut");

    private static final List<Category> ORDER = new ArrayList<>();
    public static List<Category> ordered() { return ORDER; }

    private final String label;

    Category(String label) { this.label = label; }

    public String label() { return label; }

    public static void init() {
        ORDER.clear();
        ORDER.add(COMBAT);
        ORDER.add(VISUALS);
        ORDER.add(MISC);
        ORDER.add(BLATANT);
        ORDER.add(DONUT);
    }
}
