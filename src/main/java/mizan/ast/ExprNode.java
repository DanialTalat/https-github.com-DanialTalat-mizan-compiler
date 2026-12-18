package mizan.ast;

/**
 * Base class for all Mizan expressions.
 */
public abstract class ExprNode extends ASTNode {
    private DataType resolvedType;

    protected ExprNode(int line, int column) {
        super(line, column);
    }

    public DataType getResolvedType() {
        return resolvedType;
    }

    public void setResolvedType(DataType resolvedType) {
        this.resolvedType = resolvedType;
    }

    /** Compact infix/source representation used in Function Table & logs. */
    public abstract String toExprString();
}
