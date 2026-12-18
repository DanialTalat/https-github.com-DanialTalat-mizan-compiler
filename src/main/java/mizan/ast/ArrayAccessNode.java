package mizan.ast;

/**
 * Array element read expression: ID[constant_index]
 */
public class ArrayAccessNode extends ExprNode {
    private final String arrayName;
    private final NumberLiteralNode indexLiteral;

    public ArrayAccessNode(String arrayName, NumberLiteralNode indexLiteral, int line, int column) {
        super(line, column);
        this.arrayName = arrayName;
        this.indexLiteral = indexLiteral;
    }

    public String getArrayName() {
        return arrayName;
    }

    public NumberLiteralNode getIndexLiteral() {
        return indexLiteral;
    }

    public boolean isIntegerIndex() {
        return !indexLiteral.isFloat();
    }

    public int getIndexAsInt() {
        return (int) Math.round(indexLiteral.getValue());
    }

    @Override
    public String getLabel() {
        String typeSuffix = getResolvedType() != null ? " : " + getResolvedType() : "";
        return "ArrayAccess (" + arrayName + "[" + indexLiteral.getRawLexeme() + "])" + typeSuffix;
    }

    @Override
    public String toExprString() {
        return arrayName + "[" + indexLiteral.getRawLexeme() + "]";
    }
}
