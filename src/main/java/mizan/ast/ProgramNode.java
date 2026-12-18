package mizan.ast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Root AST node representing a complete Mizan program.
 */
public class ProgramNode extends ASTNode {
    private final List<StmtNode> statements;

    public ProgramNode(List<StmtNode> statements, int line, int column) {
        super(line, column);
        this.statements = new ArrayList<>(statements);
    }

    public List<StmtNode> getStatements() {
        return Collections.unmodifiableList(statements);
    }

    @Override
    public String getLabel() {
        return "Program (" + statements.size() + " statements)";
    }

    @Override
    public List<ASTNode> getChildren() {
        return new ArrayList<>(statements);
    }
}
