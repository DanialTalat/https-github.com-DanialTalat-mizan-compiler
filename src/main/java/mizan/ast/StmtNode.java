package mizan.ast;

/**
 * Base class for all Mizan statements (top-level items).
 */
public abstract class StmtNode extends ASTNode {
    protected StmtNode(int line, int column) {
        super(line, column);
    }
}
