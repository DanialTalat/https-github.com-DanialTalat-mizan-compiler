package mizan.ast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * User function call expression: ID(expr_list)
 */
public class FuncCallNode extends ExprNode {
    private final String functionName;
    private final List<ExprNode> arguments;

    public FuncCallNode(String functionName, List<ExprNode> arguments, int line, int column) {
        super(line, column);
        this.functionName = functionName;
        this.arguments = new ArrayList<>(arguments);
    }

    public String getFunctionName() {
        return functionName;
    }

    public List<ExprNode> getArguments() {
        return Collections.unmodifiableList(arguments);
    }

    @Override
    public String getLabel() {
        String typeSuffix = getResolvedType() != null ? " : " + getResolvedType() : "";
        return "FuncCall (" + functionName + ")" + typeSuffix;
    }

    @Override
    public List<ASTNode> getChildren() {
        return new ArrayList<>(arguments);
    }

    @Override
    public String toExprString() {
        return functionName + "(" + arguments.stream()
                .map(ExprNode::toExprString)
                .collect(Collectors.joining(", ")) + ")";
    }
}
