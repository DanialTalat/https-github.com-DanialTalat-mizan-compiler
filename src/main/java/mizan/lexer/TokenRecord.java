package mizan.lexer;

/**
 * Immutable record representing a single token emitted by the JFlex lexer.
 */
public class TokenRecord {
    private final int index;
    private final String lexeme;
    private final String type;
    private final int line;
    private final int column;
    private final String valueDisplay;

    public TokenRecord(int index, String lexeme, String type, int line, int column, String valueDisplay) {
        this.index = index;
        this.lexeme = lexeme;
        this.type = type;
        this.line = line;
        this.column = column;
        this.valueDisplay = valueDisplay;
    }

    public int getIndex() {
        return index;
    }

    public String getLexeme() {
        return lexeme;
    }

    public String getType() {
        return type;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }

    public String getValueDisplay() {
        return valueDisplay;
    }

    @Override
    public String toString() {
        return String.format("%-4d %-16s %-14s %-6d %-6d %s",
                index, lexeme, type, line, column, valueDisplay);
    }
}
