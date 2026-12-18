package mizan.ast;

import java.util.Collections;
import java.util.List;

/**
 * Scalar variable declaration statement: vtype ID = expr;
 */
public class VarDeclNode extends StmtNode {
    private final DataType type;
    private final String name;
    private final ExprNode initializer;

    public VarDeclNode(DataType type, String name, ExprNode initializer, int line, int column) {
        super(line, column);
        this.type = type;
        this.name = name;
        this.initializer = initializer;
    }

    public DataType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public ExprNode getInitializer() {
        return initializer;
    }

    @Override
    public String getLabel() {
        return "VarDecl (" + type + " " + name + ")";
    }

    @Override
    public List<ASTNode> getChildren() {
        return Collections.singletonList(initializer);
    }
}
