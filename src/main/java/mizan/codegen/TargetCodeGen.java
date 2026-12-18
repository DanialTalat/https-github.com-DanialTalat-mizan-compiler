package mizan.codegen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mizan.tac.TACInstruction;

/**
 * Phase 6: Target Code Generator (Register-based Pseudo-Assembly).
 * Translates optimized TAC into clean pseudo-assembly using virtual registers
 * (R1, R2, R3, ...) with MOV, LOAD, STORE, ALLOC, ADD, SUB, MUL, DIV,
 * CMPGT, JFALSE, and CALL_WARN instructions.
 */
public class TargetCodeGen {
    private final Set<String> registersUsed = new HashSet<>();
    private final Map<String, String> liveTempRegs = new HashMap<>();

    public Set<String> getRegistersUsed() {
        return Collections.unmodifiableSet(registersUsed);
    }

    public List<AsmInstruction> generate(List<TACInstruction> tac) {
        registersUsed.clear();
        liveTempRegs.clear();

        if (tac == null || tac.isEmpty()) {
            return Collections.emptyList();
        }

        List<AsmInstruction> asm = new ArrayList<>();
        Map<String, Integer> readCounts = computeReadCounts(tac);

        for (int i = 0; i < tac.size(); i++) {
            TACInstruction ins = tac.get(i);
            switch (ins.getKind()) {
                case LABEL:
                    liveTempRegs.clear();
                    asm.add(AsmInstruction.label(ins.getResult()));
                    break;

                case ARRAY_DECL:
                    asm.add(AsmInstruction.op("ALLOC", ins.getResult() + ", " + ins.getArg1()));
                    break;

                case ASSIGN_CONST:
                case ARRAY_STORE: {
                    String val = ins.getArg1();
                    String reg = "R1";
                    if (TACInstruction.isNumericLiteral(val)) {
                        useReg(reg);
                        asm.add(AsmInstruction.op("MOV", reg + ", " + val));
                    } else if (liveTempRegs.containsKey(val)) {
                        reg = liveTempRegs.remove(val);
                    } else {
                        useReg(reg);
                        asm.add(AsmInstruction.op("LOAD", reg + ", " + val));
                    }
                    if (ins.isTempTarget() && readCounts.getOrDefault(ins.getResult(), 0) > 0) {
                        liveTempRegs.put(ins.getResult(), reg);
                    } else {
                        asm.add(AsmInstruction.op("STORE", ins.getResult() + ", " + reg));
                    }
                    break;
                }

                case ASSIGN_COPY: {
                    String val = ins.getArg1();
                    String reg;
                    if (liveTempRegs.containsKey(val)) {
                        reg = liveTempRegs.remove(val);
                    } else {
                        reg = "R1";
                        useReg(reg);
                        asm.add(AsmInstruction.op("LOAD", reg + ", " + val));
                    }
                    if (ins.isTempTarget() && readCounts.getOrDefault(ins.getResult(), 0) > 0) {
                        liveTempRegs.put(ins.getResult(), reg);
                    } else {
                        asm.add(AsmInstruction.op("STORE", ins.getResult() + ", " + reg));
                    }
                    break;
                }

                case BINOP: {
                    String a = ins.getArg1();
                    String b = ins.getArg2();
                    String opcode = mapOp(ins.getOp());

                    String r1 = loadFirstOperand(asm, a);
                    String rhsOperand;
                    if (TACInstruction.isNumericLiteral(b)) {
                        rhsOperand = b;
                    } else if (liveTempRegs.containsKey(b)) {
                        rhsOperand = liveTempRegs.remove(b);
                    } else {
                        String r2 = pickOtherReg(r1);
                        useReg(r2);
                        asm.add(AsmInstruction.op("LOAD", r2 + ", " + b));
                        rhsOperand = r2;
                    }
                    asm.add(AsmInstruction.op(opcode, r1 + ", " + r1 + ", " + rhsOperand));

                    if (ins.isTempTarget() && isOnlyUsedNext(tac, i, ins.getResult(), readCounts)) {
                        liveTempRegs.put(ins.getResult(), r1);
                    } else {
                        asm.add(AsmInstruction.op("STORE", ins.getResult() + ", " + r1));
                    }
                    break;
                }

                case CMP_GT: {
                    String a = ins.getArg1();
                    String b = ins.getArg2();
                    String r1 = loadFirstOperand(asm, a);
                    String rhsOperand;
                    if (TACInstruction.isNumericLiteral(b)) {
                        rhsOperand = b;
                    } else if (liveTempRegs.containsKey(b)) {
                        rhsOperand = liveTempRegs.remove(b);
                    } else {
                        String r2 = pickOtherReg(r1);
                        useReg(r2);
                        asm.add(AsmInstruction.op("LOAD", r2 + ", " + b));
                        rhsOperand = r2;
                    }
                    asm.add(AsmInstruction.op("CMPGT", r1 + ", " + r1 + ", " + rhsOperand));
                    if (ins.isTempTarget() && isOnlyUsedNext(tac, i, ins.getResult(), readCounts)) {
                        liveTempRegs.put(ins.getResult(), r1);
                    } else {
                        asm.add(AsmInstruction.op("STORE", ins.getResult() + ", " + r1));
                    }
                    break;
                }

                case IF_FALSE_GOTO: {
                    String cond = ins.getArg1();
                    String reg;
                    if (liveTempRegs.containsKey(cond)) {
                        reg = liveTempRegs.remove(cond);
                    } else {
                        reg = "R1";
                        useReg(reg);
                        asm.add(AsmInstruction.op("LOAD", reg + ", " + cond));
                    }
                    asm.add(AsmInstruction.op("JFALSE", reg + ", " + ins.getResult()));
                    break;
                }

                case WARN:
                    asm.add(AsmInstruction.op("CALL_WARN", ins.getResult() + ", " + ins.getArg1()));
                    break;
            }
        }

        return Collections.unmodifiableList(asm);
    }

    private String loadFirstOperand(List<AsmInstruction> asm, String operand) {
        if (liveTempRegs.containsKey(operand)) {
            return liveTempRegs.remove(operand);
        }
        String reg = "R1";
        useReg(reg);
        if (TACInstruction.isNumericLiteral(operand)) {
            asm.add(AsmInstruction.op("MOV", reg + ", " + operand));
        } else {
            asm.add(AsmInstruction.op("LOAD", reg + ", " + operand));
        }
        return reg;
    }

    private String pickOtherReg(String current) {
        if ("R1".equals(current)) return "R2";
        if ("R2".equals(current)) return "R3";
        return "R1";
    }

    private void useReg(String reg) {
        registersUsed.add(reg);
    }

    private String mapOp(String op) {
        switch (op) {
            case "+": return "ADD";
            case "-": return "SUB";
            case "*": return "MUL";
            case "/": return "DIV";
            default:  return "OP";
        }
    }

    private Map<String, Integer> computeReadCounts(List<TACInstruction> tac) {
        Map<String, Integer> counts = new HashMap<>();
        for (TACInstruction ins : tac) {
            if (ins.getKind() == TACInstruction.Kind.BINOP || ins.getKind() == TACInstruction.Kind.CMP_GT) {
                counts.merge(ins.getArg1(), 1, Integer::sum);
                counts.merge(ins.getArg2(), 1, Integer::sum);
            } else if (ins.getKind() == TACInstruction.Kind.ASSIGN_COPY
                    || ins.getKind() == TACInstruction.Kind.ARRAY_STORE
                    || ins.getKind() == TACInstruction.Kind.IF_FALSE_GOTO) {
                counts.merge(ins.getArg1(), 1, Integer::sum);
            }
        }
        return counts;
    }

    private boolean isOnlyUsedNext(List<TACInstruction> tac, int index, String temp, Map<String, Integer> readCounts) {
        if (readCounts.getOrDefault(temp, 0) != 1 || index + 1 >= tac.size()) {
            return false;
        }
        TACInstruction next = tac.get(index + 1);
        return temp.equals(next.getArg1()) || temp.equals(next.getArg2());
    }

    public static String formatList(List<AsmInstruction> list) {
        if (list == null || list.isEmpty()) {
            return "(no pseudo-assembly generated)";
        }
        StringBuilder sb = new StringBuilder();
        for (AsmInstruction ins : list) {
            sb.append(ins.toString()).append(System.lineSeparator());
        }
        return sb.toString().trim();
    }
}
