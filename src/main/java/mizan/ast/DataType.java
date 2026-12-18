package mizan.ast;

/**
 * Supported Mizan primitive data types.
 */
public enum DataType {
    INT("int"),
    FLOAT("float");

    private final String keyword;

    DataType(String keyword) {
        this.keyword = keyword;
    }

    public String getKeyword() {
        return keyword;
    }

    /**
     * Binary arithmetic promotion rule:
     * int op int -> int; if either operand is float -> float.
     */
    public static DataType promote(DataType left, DataType right) {
        if (left == FLOAT || right == FLOAT) {
            return FLOAT;
        }
        return INT;
    }

    /**
     * Assignment compatibility rule:
     * int -> float widening is allowed; float -> int narrowing is rejected.
     */
    public static boolean isAssignable(DataType target, DataType value) {
        if (target == value) {
            return true;
        }
        return target == FLOAT && value == INT;
    }

    @Override
    public String toString() {
        return keyword;
    }
}
