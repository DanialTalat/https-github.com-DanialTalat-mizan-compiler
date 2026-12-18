package mizan.ast;

import java.math.BigDecimal;

/**
 * Percent literal (e.g., 15% converts to float 0.15). Always typed as float.
 */
public class PercentLiteralNode extends ExprNode {
    private final String rawLexeme;
    private final double decimalValue;
    private final String decimalText;

    public PercentLiteralNode(String rawLexeme, double decimalValue, int line, int column) {
        super(line, column);
        this.rawLexeme = rawLexeme;
        this.decimalValue = decimalValue;
        this.decimalText = formatDecimal(rawLexeme);
        setResolvedType(DataType.FLOAT);
    }

    private static String formatDecimal(String raw) {
        try {
            String stripped = raw.endsWith("%") ? raw.substring(0, raw.length() - 1) : raw;
            BigDecimal bd = new BigDecimal(stripped).divide(BigDecimal.valueOf(100)).stripTrailingZeros();
            String plain = bd.toPlainString();
            return plain.contains(".") ? plain : plain + ".0";
        } catch (Exception ex) {
            return String.valueOf(Double.parseDouble(raw.replace("%", "")) / 100.0);
        }
    }

    public String getRawLexeme() {
        return rawLexeme;
    }

    public double getDecimalValue() {
        return decimalValue;
    }

    public String getDecimalText() {
        return decimalText;
    }

    @Override
    public String getLabel() {
        return "Percent (" + rawLexeme + " -> " + decimalText + " : float)";
    }

    @Override
    public String toExprString() {
        return decimalText;
    }
}
