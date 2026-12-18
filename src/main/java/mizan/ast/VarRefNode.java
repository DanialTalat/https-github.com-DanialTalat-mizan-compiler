package mizan.ast;

/**
 * Variable or function parameter reference: ID
 */
public class VarRefNode extends ExprNode {
    private final String name;

    public VarRefNode(String name, int line, int column) {
        super(line, column);
        this.name = name;
    }

    public String getName() {
        return name;
    }

    @Override
    public String getLabel() {
        String typeSuffix = getResolvedType() != null ? " : " + getResolvedType() : "";
        return "Var (" + name + ")" + typeSuffix;
    }

    @Override
    public String toExprString() {
        return name;
    }
}
