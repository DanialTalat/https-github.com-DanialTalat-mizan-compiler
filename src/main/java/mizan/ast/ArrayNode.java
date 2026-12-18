package mizan.ast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Fixed-size 1D array declaration statement:
 *   vtype ID[size];
 *   vtype ID[size] = { expr1, expr2, ... };
 */
public class ArrayNode extends StmtNode {
    private final DataType elementType;
    private final String name;
    private final NumberLiteralNode sizeLiteral;
    private final List<ExprNode> initializers;

    public ArrayNode(DataType elementType, String name, NumberLiteralNode sizeLiteral,
                     List<ExprNode> initializers, int line, int column) {
        super(line, column);
        this.elementType = elementType;
        this.name = name;
        this.sizeLiteral = sizeLiteral;
        this.initializers = initializers == null
                ? Collections.emptyList()
                : new ArrayList<>(initializers);
    }

    public DataType getElementType() {
        return elementType;
    }

    public String getName() {
        return name;
    }

    public NumberLiteralNode getSizeLiteral() {
        return sizeLiteral;
    }

    public boolean isIntegerSize() {
        return !sizeLiteral.isFloat();
    }

    public int getSizeAsInt() {
        return (int) Math.round(sizeLiteral.getValue());
    }

    public List<ExprNode> getInitializers() {
        return Collections.unmodifiableList(initializers);
    }

    public boolean hasInitializer() {
        return !initializers.isEmpty();
    }

    @Override
    public String getLabel() {
        return "ArrayDecl (" + elementType + " " + name + "[" + sizeLiteral.getRawLexeme() + "])";
    }

    @Override
    public List<ASTNode> getChildren() {
        return new ArrayList<>(initializers);
    }
}
