package mizan.codegen;

/**
 * Represents a single generated register-based pseudo-assembly instruction.
 */
public class AsmInstruction {
    private final String opcode;
    private final String operands;
    private final boolean label;

    public AsmInstruction(String opcode, String operands, boolean label) {
        this.opcode = opcode;
        this.operands = operands;
        this.label = label;
    }

    public static AsmInstruction op(String opcode, String operands) {
        return new AsmInstruction(opcode, operands, false);
    }

    public static AsmInstruction label(String name) {
        return new AsmInstruction(name + ":", "", true);
    }

    public String getOpcode() {
        return opcode;
    }

    public String getOperands() {
        return operands;
    }

    public boolean isLabel() {
        return label;
    }

    @Override
    public String toString() {
        if (label) {
            return opcode;
        }
        return String.format("%-6s %s", opcode, operands);
    }
}
