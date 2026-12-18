package mizan.ast;

import java.util.Collections;
import java.util.List;

/**
 * Base class for every node in the Mizan Abstract Syntax Tree (AST).
 */
public abstract class ASTNode {
    private final int line;
    private final int column;

    protected ASTNode(int line, int column) {
        this.line = line;
        this.column = column;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }

    /** Human-readable label shown in the AST TreeView and CLI dump. */
    public abstract String getLabel();

    /** Ordered child nodes for traversal and visualization. */
    public List<ASTNode> getChildren() {
        return Collections.emptyList();
    }

    /** Renders the subtree as an indented text diagram. */
    public String toPrettyString() {
        StringBuilder sb = new StringBuilder();
        buildTree(sb, "", true);
        return sb.toString().trim();
    }

    private void buildTree(StringBuilder sb, String prefix, boolean isLast) {
        sb.append(prefix);
        sb.append(isLast ? "`-- " : "|-- ");
        sb.append(getLabel()).append(System.lineSeparator());
        List<ASTNode> children = getChildren();
        for (int i = 0; i < children.size(); i++) {
            children.get(i).buildTree(sb, prefix + (isLast ? "    " : "|   "), i == children.size() - 1);
        }
    }
}
