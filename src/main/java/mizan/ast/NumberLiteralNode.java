package mizan.ast;

/**
 * Numeric literal (integer or floating-point decimal).
 */
public class NumberLiteralNode extends ExprNode {
    private final String rawLexeme;
    private final double value;
    private final boolean isFloat;

    public NumberLiteralNode(String rawLexeme, double value, boolean isFloat, int line, int column) {
        super(line, column);
        this.rawLexeme = rawLexeme;
        this.value = value;
        this.isFloat = isFloat;
        setResolvedType(isFloat ? DataType.FLOAT : DataType.INT);
    }

    public String getRawLexeme() {
        return rawLexeme;
    }

    public double getValue() {
        return value;
    }

    public boolean isFloat() {
        return isFloat;
    }

    @Override
    public String getLabel() {
        return "Number (" + rawLexeme + " : " + (isFloat ? "float" : "int") + ")";
    }

    @Override
    public String toExprString() {
        return rawLexeme;
    }
}
