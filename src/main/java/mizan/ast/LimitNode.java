package mizan.ast;

/**
 * Spending limit declaration: limit name = value;
 */
public class LimitNode extends StmtNode {
    private final String targetName;
    private final NumberLiteralNode maxValue;

    public LimitNode(String targetName, NumberLiteralNode maxValue, int line, int column) {
        super(line, column);
        this.targetName = targetName;
        this.maxValue = maxValue;
    }

    public String getTargetName() {
        return targetName;
    }

    public NumberLiteralNode getMaxValue() {
        return maxValue;
    }

    @Override
    public String getLabel() {
        return "Limit (" + targetName + " <= " + maxValue.getRawLexeme() + ")";
    }
}
