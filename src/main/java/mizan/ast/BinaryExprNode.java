package mizan.ast;

import java.util.Arrays;
import java.util.List;

/**
 * Binary arithmetic expression node (+, -, *, /).
 */
public class BinaryExprNode extends ExprNode {
    private final String operator;
    private final ExprNode left;
    private final ExprNode right;

    public BinaryExprNode(String operator, ExprNode left, ExprNode right, int line, int column) {
        super(line, column);
        this.operator = operator;
        this.left = left;
        this.right = right;
    }

    public String getOperator() {
        return operator;
    }

    public ExprNode getLeft() {
        return left;
    }

    public ExprNode getRight() {
        return right;
    }

    @Override
    public String getLabel() {
        String typeSuffix = getResolvedType() != null ? " : " + getResolvedType() : "";
        return "BinaryOp (" + operator + ")" + typeSuffix;
    }

    @Override
    public List<ASTNode> getChildren() {
        return Arrays.asList(left, right);
    }

    @Override
    public String toExprString() {
        return "(" + left.toExprString() + " " + operator + " " + right.toExprString() + ")";
    }
}
