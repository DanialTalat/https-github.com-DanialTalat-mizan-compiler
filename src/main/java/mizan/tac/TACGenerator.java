package mizan.tac;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mizan.ast.*;
import mizan.semantic.FunctionTable;
import mizan.semantic.LimitTable;
import mizan.semantic.SymbolTable;

/**
 * Phase 4: Intermediate Code Generator (Three-Address Code).
 * Emits sequential temporaries (t1, t2, ...) and labels (L1, L2, ...).
 * Function definitions emit no TAC; calls evaluate arguments once left-to-right
 * into temporaries before inline expansion.
 */
public class TACGenerator {
    private final SymbolTable symbolTable;
    private final FunctionTable functionTable;
    private final LimitTable limitTable;

    private final List<TACInstruction> instructions = new ArrayList<>();
    private int tempCounter = 1;
    private int labelCounter = 1;

    public TACGenerator(SymbolTable symbolTable, FunctionTable functionTable, LimitTable limitTable) {
        this.symbolTable = symbolTable;
        this.functionTable = functionTable;
        this.limitTable = limitTable;
    }

    public List<TACInstruction> generate(ProgramNode program) {
        instructions.clear();
        tempCounter = 1;
        labelCounter = 1;

        if (program == null) {
            return Collections.emptyList();
        }

        for (StmtNode stmt : program.getStatements()) {
            if (stmt instanceof VarDeclNode) {
                VarDeclNode decl = (VarDeclNode) stmt;
                String val = emitExpr(decl.getInitializer(), Collections.emptyMap());
                TACInstruction.Kind kind = TACInstruction.isNumericLiteral(val)
                        ? TACInstruction.Kind.ASSIGN_CONST
                        : TACInstruction.Kind.ASSIGN_COPY;
                instructions.add(new TACInstruction(kind, decl.getName(), val, null, null));
            } else if (stmt instanceof ArrayNode) {
                ArrayNode arr = (ArrayNode) stmt;
                instructions.add(new TACInstruction(
                        TACInstruction.Kind.ARRAY_DECL,
                        arr.getName(),
                        arr.getSizeLiteral().getRawLexeme(),
                        null, null));
                List<ExprNode> inits = arr.getInitializers();
                for (int i = 0; i < inits.size(); i++) {
                    String val = emitExpr(inits.get(i), Collections.emptyMap());
                    instructions.add(new TACInstruction(
                            TACInstruction.Kind.ARRAY_STORE,
                            arr.getName() + "[" + i + "]",
                            val, null, null));
                }
            } else if (stmt instanceof ArrayAssignNode) {
                ArrayAssignNode assign = (ArrayAssignNode) stmt;
                String val = emitExpr(assign.getValue(), Collections.emptyMap());
                instructions.add(new TACInstruction(
                        TACInstruction.Kind.ARRAY_STORE,
                        assign.getArrayName() + "[" + assign.getIndexAsInt() + "]",
                        val, null, null));
            } else if (stmt instanceof FuncDefNode) {
                // Function definitions emit no TAC; calls are expanded inline.
            } else if (stmt instanceof LimitNode) {
                // Limit declarations populate LimitTable and emit no TAC directly.
            } else if (stmt instanceof WarnNode) {
                emitWarn((WarnNode) stmt);
            }
        }
        return Collections.unmodifiableList(instructions);
    }

    private void emitWarn(WarnNode warn) {
        String name = warn.getTargetName();
        LimitTable.Entry limitEntry = limitTable.get(name);
        if (limitEntry == null) {
            return;
        }
        String limitText = limitEntry.getRawLexeme();
        String subject = limitEntry.isArray() ? emitTotal(name) : name;

        String condTemp = newTemp();
        String endLabel = newLabel();

        instructions.add(new TACInstruction(TACInstruction.Kind.CMP_GT, condTemp, subject, ">", limitText));
        instructions.add(new TACInstruction(TACInstruction.Kind.IF_FALSE_GOTO, endLabel, condTemp, null, null));
        instructions.add(new TACInstruction(TACInstruction.Kind.WARN, name, limitText, null, null));
        instructions.add(new TACInstruction(TACInstruction.Kind.LABEL, endLabel, null, null, null));
    }

    private String emitExpr(ExprNode expr, Map<String, String> env) {
        if (expr instanceof NumberLiteralNode) {
            return ((NumberLiteralNode) expr).getRawLexeme();
        }
        if (expr instanceof PercentLiteralNode) {
            return ((PercentLiteralNode) expr).getDecimalText();
        }
        if (expr instanceof VarRefNode) {
            String name = ((VarRefNode) expr).getName();
            return env.getOrDefault(name, name);
        }
        if (expr instanceof ArrayAccessNode) {
            ArrayAccessNode acc = (ArrayAccessNode) expr;
            return acc.getArrayName() + "[" + acc.getIndexAsInt() + "]";
        }
        if (expr instanceof TotalCallNode) {
            return emitTotal(((TotalCallNode) expr).getArrayName());
        }
        if (expr instanceof BinaryExprNode) {
            BinaryExprNode bin = (BinaryExprNode) expr;
            String left = emitExpr(bin.getLeft(), env);
            String right = emitExpr(bin.getRight(), env);
            String temp = newTemp();
            instructions.add(new TACInstruction(TACInstruction.Kind.BINOP, temp, left, bin.getOperator(), right));
            return temp;
        }
        if (expr instanceof FuncCallNode) {
            FuncCallNode call = (FuncCallNode) expr;
            FunctionTable.Entry fn = functionTable.get(call.getFunctionName());
            // Evaluate each argument once left-to-right before inline expansion
            Map<String, String> callEnv = new HashMap<>();
            List<String> params = fn.getParameters();
            List<ExprNode> args = call.getArguments();
            for (int i = 0; i < params.size(); i++) {
                String evaluated = emitExpr(args.get(i), env);
                callEnv.put(params.get(i), evaluated);
            }
            return emitExpr(fn.getBody(), callEnv);
        }
        return "0";
    }

    private String emitTotal(String arrayName) {
        SymbolTable.Entry entry = symbolTable.get(arrayName);
        if (entry == null || !entry.isArray() || entry.getSize() <= 0) {
            return "0";
        }
        int size = entry.getSize();
        if (size == 1) {
            return arrayName + "[0]";
        }
        String acc = arrayName + "[0]";
        for (int i = 1; i < size; i++) {
            String temp = newTemp();
            instructions.add(new TACInstruction(
                    TACInstruction.Kind.BINOP, temp, acc, "+", arrayName + "[" + i + "]"));
            acc = temp;
        }
        return acc;
    }

    private String newTemp() {
        return "t" + (tempCounter++);
    }

    private String newLabel() {
        return "L" + (labelCounter++);
    }

    public static String formatList(List<TACInstruction> list) {
        if (list == null || list.isEmpty()) {
            return "(no TAC generated)";
        }
        StringBuilder sb = new StringBuilder();
        for (TACInstruction ins : list) {
            sb.append(ins.toString()).append(System.lineSeparator());
        }
        return sb.toString().trim();
    }
}
