package mizan.ast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Single-expression, non-recursive user function definition:
 *   func name(p1, p2, ...) = expr;
 */
public class FuncDefNode extends StmtNode {
    private final String name;
    private final List<String> parameters;
    private final ExprNode body;

    public FuncDefNode(String name, List<String> parameters, ExprNode body, int line, int column) {
        super(line, column);
        this.name = name;
        this.parameters = new ArrayList<>(parameters);
        this.body = body;
    }

    public String getName() {
        return name;
    }

    public List<String> getParameters() {
        return Collections.unmodifiableList(parameters);
    }

    public ExprNode getBody() {
        return body;
    }

    @Override
    public String getLabel() {
        return "FuncDef (" + name + "(" + String.join(", ", parameters) + "))";
    }

    @Override
    public List<ASTNode> getChildren() {
        return Collections.singletonList(body);
    }
}
