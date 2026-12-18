package mizan.semantic;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Phase 3 Limit Table backed by a HashMap (LinkedHashMap for deterministic order).
 * Maps variable/array name -> maximum numeric constant.
 */
public class LimitTable {
    public static class Entry {
        private final String targetName;
        private final double maxValue;
        private final String rawLexeme;
        private final boolean isArray;
        private final int declLine;

        public Entry(String targetName, double maxValue, String rawLexeme, boolean isArray, int declLine) {
            this.targetName = targetName;
            this.maxValue = maxValue;
            this.rawLexeme = rawLexeme;
            this.isArray = isArray;
            this.declLine = declLine;
        }

        public String getTargetName() {
            return targetName;
        }

        public double getMaxValue() {
            return maxValue;
        }

        public String getRawLexeme() {
            return rawLexeme;
        }

        public boolean isArray() {
            return isArray;
        }

        public int getDeclLine() {
            return declLine;
        }

        @Override
        public String toString() {
            return String.format("%-18s -> %s (line %d)", targetName, rawLexeme, declLine);
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public void put(String targetName, double maxValue, String rawLexeme, boolean isArray, int line) {
        entries.put(targetName, new Entry(targetName, maxValue, rawLexeme, isArray, line));
    }

    public boolean contains(String targetName) {
        return entries.containsKey(targetName);
    }

    public Entry get(String targetName) {
        return entries.get(targetName);
    }

    public Collection<Entry> getAll() {
        return Collections.unmodifiableCollection(entries.values());
    }

    public int size() {
        return entries.size();
    }

    public String formatTable() {
        if (entries.isEmpty()) {
            return "(empty)";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-18s %-14s %-10s %-6s%n", "Target", "Max Limit", "Kind", "Line"));
        sb.append("--------------------------------------------------\n");
        for (Entry e : entries.values()) {
            sb.append(String.format("%-18s %-14s %-10s %-6d%n",
                    e.getTargetName(), e.getRawLexeme(), e.isArray() ? "array" : "scalar", e.getDeclLine()));
        }
        return sb.toString().trim();
    }
}
