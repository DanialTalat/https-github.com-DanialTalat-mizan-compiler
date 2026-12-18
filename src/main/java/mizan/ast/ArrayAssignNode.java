package mizan.ast;

import java.util.Collections;
import java.util.List;

/**
 * Array element assignment statement: ID[index] = expr;
 */
public class ArrayAssignNode extends StmtNode {
    private final String arrayName;
    private final NumberLiteralNode indexLiteral;
    private final ExprNode value;

    public ArrayAssignNode(String arrayName, NumberLiteralNode indexLiteral, ExprNode value,
                           int line, int column) {
        super(line, column);
        this.arrayName = arrayName;
        this.indexLiteral = indexLiteral;
        this.value = value;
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

    public ExprNode getValue() {
        return value;
    }

    @Override
    public String getLabel() {
        return "ArrayAssign (" + arrayName + "[" + indexLiteral.getRawLexeme() + "])";
    }

    @Override
    public List<ASTNode> getChildren() {
        return Collections.singletonList(value);
    }
}
