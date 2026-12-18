package mizan.semantic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mizan.ast.ExprNode;

/**
 * Phase 3 Function Table backed by a HashMap (LinkedHashMap for deterministic order).
 * Maps function name -> (parameter list, body AST, declaration line).
 */
public class FunctionTable {
    public static class Entry {
        private final String name;
        private final List<String> parameters;
        private final ExprNode body;
        private final int declLine;

        public Entry(String name, List<String> parameters, ExprNode body, int declLine) {
            this.name = name;
            this.parameters = new ArrayList<>(parameters);
            this.body = body;
            this.declLine = declLine;
        }

        public String getName() {
            return name;
        }

        public List<String> getParameters() {
            return Collections.unmodifiableList(parameters);
        }

        public ExprNode getBody() {
            return body;
        }

        public int getDeclLine() {
            return declLine;
        }

        public String getSignature() {
            return "(" + String.join(", ", parameters) + ")";
        }

        public String getBodySummary() {
            return body.toExprString();
        }

        @Override
        public String toString() {
            return String.format("%-16s -> %-18s, %s (line %d)",
                    name, getSignature(), getBodySummary(), declLine);
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public void put(String name, List<String> parameters, ExprNode body, int line) {
        entries.put(name, new Entry(name, parameters, body, line));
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
        sb.append(String.format("%-16s %-18s %-26s %-6s%n", "Function", "Parameters", "Body", "Line"));
        sb.append("--------------------------------------------------------------------\n");
        for (Entry e : entries.values()) {
            sb.append(String.format("%-16s %-18s %-26s %-6d%n",
                    e.getName(), e.getSignature(), e.getBodySummary(), e.getDeclLine()));
        }
        return sb.toString().trim();
    }
}
