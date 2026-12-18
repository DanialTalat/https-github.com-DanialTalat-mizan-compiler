package mizan.diagnostics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Unified error collector shared across Lexical, Syntax, and Semantic phases.
 * Whenever any error is recorded, downstream compilation phases are halted.
 */
public class ErrorList {
    private final List<CompilerError> errors = new ArrayList<>();

    public void add(String phase, int line, int column, String rule, String message) {
        errors.add(new CompilerError(phase, line, column, rule, message));
    }

    public void addLexical(int line, int column, String rule, String message) {
        add("Lexical", line, column, rule, message);
    }

    public void addSyntax(int line, int column, String rule, String message) {
        add("Syntax", line, column, rule, message);
    }

    public void addSemantic(int line, int column, String rule, String message) {
        add("Semantic", line, column, rule, message);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public boolean hasErrorsInPhase(String phase) {
        for (CompilerError e : errors) {
            if (e.getPhase().equalsIgnoreCase(phase)) {
                return true;
            }
        }
        return false;
    }

    public List<CompilerError> getErrorsByPhase(String phase) {
        return errors.stream()
                .filter(e -> e.getPhase().equalsIgnoreCase(phase))
                .collect(Collectors.toList());
    }

    public List<CompilerError> getAll() {
        return Collections.unmodifiableList(errors);
    }

    public int size() {
        return errors.size();
    }

    public void clear() {
        errors.clear();
    }

    public String formatAll() {
        if (errors.isEmpty()) {
            return "No errors.";
        }
        StringBuilder sb = new StringBuilder();
        for (CompilerError e : errors) {
            sb.append(e.toString()).append(System.lineSeparator());
        }
        return sb.toString().trim();
    }
}
