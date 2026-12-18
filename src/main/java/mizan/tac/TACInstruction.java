package mizan.tac;

/**
 * Structured representation of a single Three-Address Code (TAC) instruction.
 */
public class TACInstruction {
    public enum Kind {
        ASSIGN_CONST,   // result = arg1 (numeric constant)
        ASSIGN_COPY,    // result = arg1 (var/temp/array elem)
        BINOP,          // result = arg1 op arg2
        ARRAY_DECL,     // array result[arg1]
        ARRAY_STORE,    // result = arg1 (where result is arr[idx])
        CMP_GT,         // result = arg1 > arg2
        IF_FALSE_GOTO,  // ifFalse arg1 goto result
        WARN,           // warn result, arg1
        LABEL           // result:
    }

    private final Kind kind;
    private final String result;
    private final String arg1;
    private final String op;
    private final String arg2;
    private final String comment;

    public TACInstruction(Kind kind, String result, String arg1, String op, String arg2) {
        this(kind, result, arg1, op, arg2, null);
    }

    public TACInstruction(Kind kind, String result, String arg1, String op, String arg2, String comment) {
        this.kind = kind;
        this.result = result;
        this.arg1 = arg1;
        this.op = op;
        this.arg2 = arg2;
        this.comment = comment;
    }

    public Kind getKind() {
        return kind;
    }

    public String getResult() {
        return result;
    }

    public String getArg1() {
        return arg1;
    }

    public String getOp() {
        return op;
    }

    public String getArg2() {
        return arg2;
    }

    public String getComment() {
        return comment;
    }

    public TACInstruction withComment(String newComment) {
        return new TACInstruction(kind, result, arg1, op, arg2, newComment);
    }

    public boolean isTempTarget() {
        return result != null && isTempName(result);
    }

    public static boolean isTempName(String s) {
        return s != null && s.matches("t[0-9]+");
    }

    public static boolean isNumericLiteral(String s) {
        return s != null && s.matches("[0-9]+(\\.[0-9]+)?");
    }

    public static boolean isArrayElement(String s) {
        return s != null && s.matches("[A-Za-z_][A-Za-z0-9_]*\\[[0-9]+\\]");
    }

    public String toCodeString() {
        switch (kind) {
            case ASSIGN_CONST:
            case ASSIGN_COPY:
            case ARRAY_STORE:
                return result + " = " + arg1;
            case BINOP:
                return result + " = " + arg1 + " " + op + " " + arg2;
            case ARRAY_DECL:
                return "array " + result + "[" + arg1 + "]";
            case CMP_GT:
                return result + " = " + arg1 + " > " + arg2;
            case IF_FALSE_GOTO:
                return "ifFalse " + arg1 + " goto " + result;
            case WARN:
                return "warn " + result + ", " + arg1;
            case LABEL:
                return result + ":";
            default:
                return "";
        }
    }

    @Override
    public String toString() {
        String code = toCodeString();
        if (comment != null && !comment.isEmpty()) {
            return String.format("%-32s // %s", code, comment);
        }
        return code;
    }
}
