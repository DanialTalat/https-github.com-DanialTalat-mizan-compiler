package mizan.semantic;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import mizan.ast.DataType;

/**
 * Phase 3 Symbol Table backed by a HashMap (LinkedHashMap for deterministic display order).
 * Maps identifier name -> (type, scalar/array kind, array size, declaration line).
 */
public class SymbolTable {
    public enum Kind {
        SCALAR,
        ARRAY
    }

    public static class Entry {
        private final String name;
        private final DataType type;
        private final Kind kind;
        private final int size; // 0 for scalar, 1..1000 for array
        private final int declLine;

        public Entry(String name, DataType type, Kind kind, int size, int declLine) {
            this.name = name;
            this.type = type;
            this.kind = kind;
            this.size = size;
            this.declLine = declLine;
        }

        public String getName() {
            return name;
        }

        public DataType getType() {
            return type;
        }

        public Kind getKind() {
            return kind;
        }

        public boolean isArray() {
            return kind == Kind.ARRAY;
        }

        public int getSize() {
            return size;
        }

        public int getDeclLine() {
            return declLine;
        }

        public String getKindDisplay() {
            return isArray() ? "array(" + size + ")" : "scalar";
        }

        @Override
        public String toString() {
            return String.format("%-18s -> %-6s, %s (line %d)",
                    name, type, getKindDisplay(), declLine);
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public void putScalar(String name, DataType type, int line) {
        entries.put(name, new Entry(name, type, Kind.SCALAR, 0, line));
    }

    public void putArray(String name, DataType type, int size, int line) {
        entries.put(name, new Entry(name, type, Kind.ARRAY, size, line));
    }

    public boolean contains(String name) {
        return entries.containsKey(name);
    }

    public Entry get(String name) {
        return entries.get(name);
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
        sb.append(String.format("%-18s %-8s %-14s %-6s%n", "Name", "Type", "Kind", "Line"));
        sb.append("------------------------------------------------\n");
        for (Entry e : entries.values()) {
            sb.append(String.format("%-18s %-8s %-14s %-6d%n",
                    e.getName(), e.getType(), e.getKindDisplay(), e.getDeclLine()));
        }
        return sb.toString().trim();
    }
}
