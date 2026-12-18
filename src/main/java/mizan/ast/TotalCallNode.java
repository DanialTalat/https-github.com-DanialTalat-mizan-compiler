package mizan.ast;

/**
 * Built-in array summation call: total(arrayName)
 */
public class TotalCallNode extends ExprNode {
    private final String arrayName;

    public TotalCallNode(String arrayName, int line, int column) {
        super(line, column);
        this.arrayName = arrayName;
    }

    public String getArrayName() {
        return arrayName;
    }

    @Override
    public String getLabel() {
        String typeSuffix = getResolvedType() != null ? " : " + getResolvedType() : "";
        return "Total (" + arrayName + ")" + typeSuffix;
    }

    @Override
    public String toExprString() {
        return "total(" + arrayName + ")";
    }
}
