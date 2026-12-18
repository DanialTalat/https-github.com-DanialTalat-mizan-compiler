package mizan.opt;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mizan.tac.TACInstruction;

/**
 * Phase 5: Multi-pass Intermediate Code Optimizer.
 * Performs:
 *   1. Constant Folding
 *   2. Algebraic Simplification (x+0, x-0, x*1, x/1, x*0)
 *   3. Redundant Store Elimination
 *   4. Copy Propagation / Temporary Folding
 *   5. Dead Temporary Removal
 */
public class TACOptimizer {
    private final List<OptimizationStep> log = new ArrayList<>();

    public List<OptimizationStep> getLog() {
        return Collections.unmodifiableList(log);
    }

    public List<TACInstruction> optimize(List<TACInstruction> rawInstructions) {
        log.clear();
        if (rawInstructions == null || rawInstructions.isEmpty()) {
            return Collections.emptyList();
        }

        List<TACInstruction> current = new ArrayList<>(rawInstructions);

        for (int iter = 0; iter < 10; iter++) {
            boolean changed = false;

            PassResult cf = constantFolding(current);
            current = cf.instructions;
            changed |= cf.changed;

            PassResult alg = algebraicSimplification(current);
            current = alg.instructions;
            changed |= alg.changed;

            PassResult rse = redundantStoreElimination(current);
            current = rse.instructions;
            changed |= rse.changed;

            PassResult cp = copyAndTempFolding(current);
            current = cp.instructions;
            changed |= cp.changed;

            PassResult dce = deadTempRemoval(current);
            current = dce.instructions;
            changed |= dce.changed;

            if (!changed) {
                break;
            }
        }
        return Collections.unmodifiableList(current);
    }

    private static class PassResult {
        final List<TACInstruction> instructions;
        final boolean changed;

        PassResult(List<TACInstruction> instructions, boolean changed) {
            this.instructions = instructions;
            this.changed = changed;
        }
    }

    /* Pass 1: Constant Folding */
    private PassResult constantFolding(List<TACInstruction> input) {
        List<TACInstruction> out = new ArrayList<>(input.size());
        boolean changed = false;
        for (TACInstruction ins : input) {
            if (ins.getKind() == TACInstruction.Kind.BINOP
                    && TACInstruction.isNumericLiteral(ins.getArg1())
                    && TACInstruction.isNumericLiteral(ins.getArg2())) {
                String folded = foldBinary(ins.getArg1(), ins.getOp(), ins.getArg2());
                if (folded != null) {
                    TACInstruction next = new TACInstruction(
                            TACInstruction.Kind.ASSIGN_CONST, ins.getResult(), folded, null, null);
                    log.add(new OptimizationStep("Constant Folding", ins.toCodeString(),
                            next.toCodeString(), "evaluated constant expression at compile time"));
                    out.add(next);
                    changed = true;
                    continue;
                }
            }
            out.add(ins);
        }
        return new PassResult(out, changed);
    }

    /* Pass 2: Algebraic Simplification */
    private PassResult algebraicSimplification(List<TACInstruction> input) {
        List<TACInstruction> out = new ArrayList<>(input.size());
        boolean changed = false;
        for (TACInstruction ins : input) {
            if (ins.getKind() == TACInstruction.Kind.BINOP) {
                String a = ins.getArg1();
                String b = ins.getArg2();
                String op = ins.getOp();
                TACInstruction simplified = null;
                String reason = null;

                if ("+".equals(op) && isZero(b)) {
                    simplified = makeAssign(ins.getResult(), a);
                    reason = "x + 0 = x";
                } else if ("+".equals(op) && isZero(a)) {
                    simplified = makeAssign(ins.getResult(), b);
                    reason = "0 + x = x";
                } else if ("-".equals(op) && isZero(b)) {
                    simplified = makeAssign(ins.getResult(), a);
                    reason = "x - 0 = x";
                } else if ("*".equals(op) && isOne(b)) {
                    simplified = makeAssign(ins.getResult(), a);
                    reason = "x * 1 = x";
                } else if ("*".equals(op) && isOne(a)) {
                    simplified = makeAssign(ins.getResult(), b);
                    reason = "1 * x = x";
                } else if ("/".equals(op) && isOne(b)) {
                    simplified = makeAssign(ins.getResult(), a);
                    reason = "x / 1 = x";
                } else if ("*".equals(op) && (isZero(a) || isZero(b))) {
                    String zero = (a.contains(".") || b.contains(".")) ? "0.0" : "0";
                    simplified = new TACInstruction(TACInstruction.Kind.ASSIGN_CONST, ins.getResult(), zero, null, null);
                    reason = "x * 0 = 0";
                } else if ("/".equals(op) && isZero(a) && TACInstruction.isNumericLiteral(b) && !isZero(b)) {
                    String zero = (a.contains(".") || b.contains(".")) ? "0.0" : "0";
                    simplified = new TACInstruction(TACInstruction.Kind.ASSIGN_CONST, ins.getResult(), zero, null, null);
                    reason = "0 / c = 0";
                }

                if (simplified != null) {
                    log.add(new OptimizationStep("Algebraic Simplification",
                            ins.toCodeString(), simplified.toCodeString(), reason));
                    out.add(simplified);
                    changed = true;
                    continue;
                }
            }
            out.add(ins);
        }
        return new PassResult(out, changed);
    }

    /* Pass 3: Redundant Store Elimination */
    private PassResult redundantStoreElimination(List<TACInstruction> input) {
        boolean[] removed = new boolean[input.size()];
        boolean changed = false;

        for (int i = 0; i < input.size(); i++) {
            TACInstruction ins = input.get(i);
            if (!isStore(ins) || ins.isTempTarget()) {
                continue;
            }
            String target = ins.getResult();
            // Look ahead for an overwrite of target before any read or control-flow boundary
            for (int j = i + 1; j < input.size(); j++) {
                TACInstruction later = input.get(j);
                if (isControlFlow(later)) {
                    break;
                }
                if (readsOperand(later, target)) {
                    break;
                }
                if (isStore(later) && target.equals(later.getResult())) {
                    if (!readsOperand(later, target)) {
                        removed[i] = true;
                        changed = true;
                        log.add(new OptimizationStep("Redundant Store Elim",
                                ins.toCodeString(), "(removed)",
                                "overwritten by '" + later.toCodeString() + "' before any read"));
                    }
                    break;
                }
            }
        }

        if (!changed) {
            return new PassResult(input, false);
        }

        List<TACInstruction> out = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            if (!removed[i]) {
                out.add(input.get(i));
            }
        }
        return new PassResult(out, true);
    }

    /* Pass 4: Copy Propagation & Temporary Folding */
    private PassResult copyAndTempFolding(List<TACInstruction> input) {
        List<TACInstruction> out = new ArrayList<>(input);
        boolean changed = false;

        // 4a. Fold tN = a op b; x = tN  -->  x = a op b  (when tN has only 1 use and operands unmodified)
        for (int i = 0; i < out.size() - 1; i++) {
            TACInstruction def = out.get(i);
            if (def.getKind() != TACInstruction.Kind.BINOP || !def.isTempTarget()) {
                continue;
            }
            String temp = def.getResult();
            if (countReads(out, temp) != 1) {
                continue;
            }
            TACInstruction next = out.get(i + 1);
            if (next.getKind() == TACInstruction.Kind.ASSIGN_COPY && temp.equals(next.getArg1())) {
                TACInstruction folded = new TACInstruction(
                        TACInstruction.Kind.BINOP, next.getResult(), def.getArg1(), def.getOp(), def.getArg2());
                log.add(new OptimizationStep("Temp Folding",
                        def.toCodeString() + "; " + next.toCodeString(),
                        folded.toCodeString(),
                        "eliminated single-use temporary " + temp));
                out.set(i, folded);
                out.remove(i + 1);
                changed = true;
                i--; // re-inspect
            }
        }

        // 4b. Propagate simple copies assigned to temporaries (tN = x or tN = const)
        Map<String, String> copies = new HashMap<>();
        for (int i = 0; i < out.size(); i++) {
            TACInstruction ins = out.get(i);
            if (isControlFlow(ins)) {
                copies.clear();
                continue;
            }

            String newArg1 = ins.getArg1();
            String newArg2 = ins.getArg2();
            boolean instrChanged = false;

            if (newArg1 != null && copies.containsKey(newArg1)) {
                newArg1 = copies.get(newArg1);
                instrChanged = true;
            }
            if (newArg2 != null && copies.containsKey(newArg2)) {
                newArg2 = copies.get(newArg2);
                instrChanged = true;
            }

            if (instrChanged) {
                TACInstruction.Kind newKind = ins.getKind();
                if (newKind == TACInstruction.Kind.ASSIGN_COPY && TACInstruction.isNumericLiteral(newArg1)) {
                    newKind = TACInstruction.Kind.ASSIGN_CONST;
                }
                TACInstruction updated = new TACInstruction(
                        newKind, ins.getResult(), newArg1, ins.getOp(), newArg2);
                log.add(new OptimizationStep("Copy Propagation",
                        ins.toCodeString(), updated.toCodeString(),
                        "propagated copy into instruction"));
                out.set(i, updated);
                ins = updated;
                changed = true;
            }

            // Invalidate any copy whose source or target gets redefined
            if (ins.getResult() != null && ins.getKind() != TACInstruction.Kind.LABEL
                    && ins.getKind() != TACInstruction.Kind.IF_FALSE_GOTO
                    && ins.getKind() != TACInstruction.Kind.WARN) {
                String defName = ins.getResult();
                copies.remove(defName);
                copies.entrySet().removeIf(e -> e.getValue().equals(defName));
            }

            if ((ins.getKind() == TACInstruction.Kind.ASSIGN_CONST
                    || ins.getKind() == TACInstruction.Kind.ASSIGN_COPY)
                    && ins.isTempTarget()) {
                copies.put(ins.getResult(), ins.getArg1());
            }
        }

        return new PassResult(out, changed);
    }

    /* Pass 5: Dead Temporary Removal */
    private PassResult deadTempRemoval(List<TACInstruction> input) {
        Set<String> used = new HashSet<>();
        for (TACInstruction ins : input) {
            if (ins.getKind() == TACInstruction.Kind.BINOP || ins.getKind() == TACInstruction.Kind.CMP_GT) {
                if (ins.getArg1() != null) used.add(ins.getArg1());
                if (ins.getArg2() != null) used.add(ins.getArg2());
            } else if (ins.getKind() == TACInstruction.Kind.ASSIGN_COPY
                    || ins.getKind() == TACInstruction.Kind.ARRAY_STORE
                    || ins.getKind() == TACInstruction.Kind.IF_FALSE_GOTO) {
                if (ins.getArg1() != null) used.add(ins.getArg1());
            }
        }

        List<TACInstruction> out = new ArrayList<>();
        boolean changed = false;
        for (TACInstruction ins : input) {
            if (ins.isTempTarget()
                    && (ins.getKind() == TACInstruction.Kind.ASSIGN_CONST
                        || ins.getKind() == TACInstruction.Kind.ASSIGN_COPY
                        || ins.getKind() == TACInstruction.Kind.BINOP
                        || ins.getKind() == TACInstruction.Kind.CMP_GT)
                    && !used.contains(ins.getResult())) {
                log.add(new OptimizationStep("Dead Code Removal",
                        ins.toCodeString(), "(removed)",
                        "unused temporary " + ins.getResult()));
                changed = true;
                continue;
            }
            out.add(ins);
        }
        return new PassResult(out, changed);
    }

    private boolean isStore(TACInstruction ins) {
        return ins.getKind() == TACInstruction.Kind.ASSIGN_CONST
                || ins.getKind() == TACInstruction.Kind.ASSIGN_COPY
                || ins.getKind() == TACInstruction.Kind.ARRAY_STORE
                || ins.getKind() == TACInstruction.Kind.BINOP;
    }

    private boolean isControlFlow(TACInstruction ins) {
        return ins.getKind() == TACInstruction.Kind.IF_FALSE_GOTO
                || ins.getKind() == TACInstruction.Kind.LABEL
                || ins.getKind() == TACInstruction.Kind.WARN;
    }

    private boolean readsOperand(TACInstruction ins, String name) {
        if (ins.getKind() == TACInstruction.Kind.BINOP || ins.getKind() == TACInstruction.Kind.CMP_GT) {
            return name.equals(ins.getArg1()) || name.equals(ins.getArg2());
        }
        if (ins.getKind() == TACInstruction.Kind.ASSIGN_COPY
                || ins.getKind() == TACInstruction.Kind.ARRAY_STORE
                || ins.getKind() == TACInstruction.Kind.IF_FALSE_GOTO) {
            return name.equals(ins.getArg1());
        }
        if (ins.getKind() == TACInstruction.Kind.WARN) {
            return name.equals(ins.getResult());
        }
        return false;
    }

    private int countReads(List<TACInstruction> list, String name) {
        int count = 0;
        for (TACInstruction ins : list) {
            if (ins.getKind() == TACInstruction.Kind.BINOP || ins.getKind() == TACInstruction.Kind.CMP_GT) {
                if (name.equals(ins.getArg1())) count++;
                if (name.equals(ins.getArg2())) count++;
            } else if (ins.getKind() == TACInstruction.Kind.ASSIGN_COPY
                    || ins.getKind() == TACInstruction.Kind.ARRAY_STORE
                    || ins.getKind() == TACInstruction.Kind.IF_FALSE_GOTO) {
                if (name.equals(ins.getArg1())) count++;
            }
        }
        return count;
    }

    private TACInstruction makeAssign(String result, String val) {
        TACInstruction.Kind kind = TACInstruction.isNumericLiteral(val)
                ? TACInstruction.Kind.ASSIGN_CONST
                : TACInstruction.Kind.ASSIGN_COPY;
        return new TACInstruction(kind, result, val, null, null);
    }

    private boolean isZero(String s) {
        if (!TACInstruction.isNumericLiteral(s)) return false;
        return new BigDecimal(s).compareTo(BigDecimal.ZERO) == 0;
    }

    private boolean isOne(String s) {
        if (!TACInstruction.isNumericLiteral(s)) return false;
        return new BigDecimal(s).compareTo(BigDecimal.ONE) == 0;
    }

    private String foldBinary(String a, String op, String b) {
        try {
            boolean eitherFloat = a.contains(".") || b.contains(".");
            double x = Double.parseDouble(a);
            double y = Double.parseDouble(b);
            double res;
            switch (op) {
                case "+": res = x + y; break;
                case "-": res = x - y; break;
                case "*": res = x * y; break;
                case "/":
                    if (Math.abs(y) == 0.0) return null;
                    res = x / y;
                    if (!eitherFloat && res == Math.rint(res)) {
                        return String.valueOf((long) res);
                    }
                    eitherFloat = true;
                    break;
                default: return null;
            }
            if (!eitherFloat) {
                return String.valueOf((long) Math.rint(res));
            }
            BigDecimal bd = BigDecimal.valueOf(res).stripTrailingZeros();
            String plain = bd.toPlainString();
            return plain.contains(".") ? plain : plain + ".0";
        } catch (Exception ex) {
            return null;
        }
    }
}
