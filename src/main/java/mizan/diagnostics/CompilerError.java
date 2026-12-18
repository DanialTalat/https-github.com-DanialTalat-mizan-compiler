package mizan.diagnostics;

/**
 * Represents a single unified diagnostic entry emitted by any compiler phase.
 */
public class CompilerError {
    private final String phase;
    private final int line;
    private final int column;
    private final String rule;
    private final String message;

    public CompilerError(String phase, int line, int column, String rule, String message) {
        this.phase = phase;
        this.line = line;
        this.column = column;
        this.rule = rule;
        this.message = message;
    }

    public String getPhase() {
        return phase;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }

    public String getRule() {
        return rule;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        String loc = column > 0
                ? String.format("line %d, col %d", line, column)
                : String.format("line %d", line);
        return String.format("[%s] %s (%s): %s", phase, loc, rule, message);
    }
}
