package mizan.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mizan.ast.*;
import mizan.semantic.FunctionTable;
import mizan.semantic.LimitTable;

/**
 * Optional read-only budget preview evaluator executed AFTER all 6 compiler
 * phases succeed. Computes final scalar/array values and evaluates limit/warn
 * checks purely for interactive demo visualization in the web workspace.
 */
public class BudgetSimulator {
    public static class VarValue {
        public final String name;
        public final String kind;
        public final String valueDisplay;
        public final double numericValue;

        public VarValue(String name, String kind, String valueDisplay, double numericValue) {
            this.name = name;
            this.kind = kind;
            this.valueDisplay = valueDisplay;
            this.numericValue = numericValue;
        }
    }

    public static class WarningResult {
        public final String target;
        public final String actualDisplay;
        public final String limitDisplay;
        public final boolean exceeded;
        public final String message;

        public WarningResult(String target, String actualDisplay, String limitDisplay, boolean exceeded, String message) {
            this.target = target;
            this.actualDisplay = actualDisplay;
            this.limitDisplay = limitDisplay;
            this.exceeded = exceeded;
            this.message = message;
        }
    }

    public static class SimulationResult {
        public final List<VarValue> values;
        public final List<WarningResult> warnings;

        public SimulationResult(List<VarValue> values, List<WarningResult> warnings) {
            this.values = Collections.unmodifiableList(values);
            this.warnings = Collections.unmodifiableList(warnings);
        }
    }

    public SimulationResult simulate(ProgramNode program, FunctionTable functionTable, LimitTable limitTable) {
        Map<String, Double> scalars = new LinkedHashMap<>();
        Map<String, double[]> arrays = new LinkedHashMap<>();
        List<VarValue> displayValues = new ArrayList<>();
        List<WarningResult> warningResults = new ArrayList<>();

        if (program == null) {
            return new SimulationResult(displayValues, warningResults);
        }

        for (StmtNode stmt : program.getStatements()) {
            if (stmt instanceof VarDeclNode) {
                VarDeclNode d = (VarDeclNode) stmt;
                double val = eval(d.getInitializer(), Collections.emptyMap(), scalars, arrays, functionTable);
                scalars.put(d.getName(), val);
            } else if (stmt instanceof ArrayNode) {
                ArrayNode a = (ArrayNode) stmt;
                double[] data = new double[a.getSizeAsInt()];
                List<ExprNode> inits = a.getInitializers();
                for (int i = 0; i < inits.size(); i++) {
                    data[i] = eval(inits.get(i), Collections.emptyMap(), scalars, arrays, functionTable);
                }
                arrays.put(a.getName(), data);
            } else if (stmt instanceof ArrayAssignNode) {
                ArrayAssignNode assign = (ArrayAssignNode) stmt;
                double[] data = arrays.get(assign.getArrayName());
                if (data != null) {
                    int idx = assign.getIndexAsInt();
                    if (idx >= 0 && idx < data.length) {
                        data[idx] = eval(assign.getValue(), Collections.emptyMap(), scalars, arrays, functionTable);
                    }
                }
            } else if (stmt instanceof WarnNode) {
                WarnNode w = (WarnNode) stmt;
                LimitTable.Entry limit = limitTable.get(w.getTargetName());
                if (limit != null) {
                    double actual;
                    if (limit.isArray()) {
                        double[] arr = arrays.get(w.getTargetName());
                        actual = sumArray(arr);
                    } else {
                        actual = scalars.getOrDefault(w.getTargetName(), 0.0);
                    }
                    boolean exceeded = actual > limit.getMaxValue();
                    String actText = formatVal(actual);
                    String limText = limit.getRawLexeme();
                    String msg = exceeded
                            ? w.getTargetName() + " (" + actText + ") EXCEEDS limit (" + limText + ") by " + formatVal(actual - limit.getMaxValue())
                            : w.getTargetName() + " (" + actText + ") is within limit (" + limText + ")";
                    warningResults.add(new WarningResult(w.getTargetName(), actText, limText, exceeded, msg));
                }
            }
        }

        // Preserve readable declaration order across scalars and arrays
        for (StmtNode stmt : program.getStatements()) {
            if (stmt instanceof VarDeclNode) {
                String name = ((VarDeclNode) stmt).getName();
                double v = scalars.getOrDefault(name, 0.0);
                displayValues.add(new VarValue(name, "scalar (" + ((VarDeclNode) stmt).getType() + ")", formatVal(v), v));
            } else if (stmt instanceof ArrayNode) {
                ArrayNode a = (ArrayNode) stmt;
                double[] data = arrays.get(a.getName());
                StringBuilder sb = new StringBuilder("[");
                if (data != null) {
                    for (int i = 0; i < data.length; i++) {
                        if (i > 0) sb.append(", ");
                        sb.append(formatVal(data[i]));
                    }
                }
                double sum = sumArray(data);
                sb.append("]  (sum = ").append(formatVal(sum)).append(")");
                displayValues.add(new VarValue(a.getName(), "array[" + a.getSizeAsInt() + "]", sb.toString(), sum));
            }
        }

        return new SimulationResult(displayValues, warningResults);
    }

    private double eval(ExprNode expr, Map<String, Double> params, Map<String, Double> scalars,
                        Map<String, double[]> arrays, FunctionTable fnTable) {
        if (expr instanceof NumberLiteralNode) {
            return ((NumberLiteralNode) expr).getValue();
        }
        if (expr instanceof PercentLiteralNode) {
            return ((PercentLiteralNode) expr).getDecimalValue();
        }
        if (expr instanceof VarRefNode) {
            String name = ((VarRefNode) expr).getName();
            if (params.containsKey(name)) {
                return params.get(name);
            }
            return scalars.getOrDefault(name, 0.0);
        }
        if (expr instanceof ArrayAccessNode) {
            ArrayAccessNode acc = (ArrayAccessNode) expr;
            double[] arr = arrays.get(acc.getArrayName());
            int idx = acc.getIndexAsInt();
            if (arr != null && idx >= 0 && idx < arr.length) {
                return arr[idx];
            }
            return 0.0;
        }
        if (expr instanceof TotalCallNode) {
            return sumArray(arrays.get(((TotalCallNode) expr).getArrayName()));
        }
        if (expr instanceof BinaryExprNode) {
            BinaryExprNode bin = (BinaryExprNode) expr;
            double l = eval(bin.getLeft(), params, scalars, arrays, fnTable);
            double r = eval(bin.getRight(), params, scalars, arrays, fnTable);
            switch (bin.getOperator()) {
                case "+": return l + r;
                case "-": return l - r;
                case "*": return l * r;
                case "/": return r == 0.0 ? 0.0 : l / r;
                default: return 0.0;
            }
        }
        if (expr instanceof FuncCallNode) {
            FuncCallNode call = (FuncCallNode) expr;
            FunctionTable.Entry fn = fnTable.get(call.getFunctionName());
            if (fn == null) return 0.0;
            Map<String, Double> inner = new HashMap<>();
            List<String> fnParams = fn.getParameters();
            List<ExprNode> args = call.getArguments();
            for (int i = 0; i < fnParams.size(); i++) {
                inner.put(fnParams.get(i), eval(args.get(i), params, scalars, arrays, fnTable));
            }
            return eval(fn.getBody(), inner, scalars, arrays, fnTable);
        }
        return 0.0;
    }

    private double sumArray(double[] arr) {
        if (arr == null) return 0.0;
        double sum = 0.0;
        for (double v : arr) sum += v;
        return sum;
    }

    public static String formatVal(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "0";
        BigDecimal bd = BigDecimal.valueOf(v).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros();
        return bd.toPlainString();
    }
}
