package mizan;

import java.util.List;
import mizan.codegen.AsmInstruction;
import mizan.codegen.TargetCodeGen;
import mizan.compiler.CompilationResult;
import mizan.compiler.MizanCompiler;
import mizan.compiler.PhaseStatus;
import mizan.tac.TACGenerator;
import mizan.tac.TACInstruction;

/**
 * Automated verification suite covering Figure 1 (Monthly Budget sample)
 * and all test plan items T1-T9 from the CSC441 Mizan project proposal.
 */
public class MizanTestRunner {
    private static int passed = 0;
    private static int failed = 0;
    private static final MizanCompiler compiler = new MizanCompiler();

    public static void main(String[] args) {
        System.out.println("=== Mizan Compiler Test Suite (T1-T9 + Figure 1) ===");
        System.out.println();

        testFigure1Sample();
        testT1CoreAndPrecedence();
        testT2InlineFunctions();
        testT3PercentLiterals();
        testT4ArraysAndTotal();
        testT5LimitsAndWarnings();
        testT6SemanticErrors();
        testT7Optimization();
        testT8TargetCodeGen();
        testT9RecoveryAndLexErrors();
        testBudgetSimulatorAndWebJson();

        System.out.println();
        System.out.printf("Results: %d passed, %d failed (total %d)%n", passed, failed, passed + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void testFigure1Sample() {
        String src = String.join("\n",
                "// Monthly budget written in Mizan",
                "func remainder(inc, exp) = inc - exp;",
                "float income = 80000;",
                "float rent = 25000;",
                "float food = 12000;",
                "float tax = income * 15%;",
                "float groceries[3] = {4000, 4500, 5200};",
                "groceries[0] = 4100;",
                "float groceryTotal = total(groceries);",
                "float expenses = rent + food + groceryTotal;",
                "float savings = remainder(income, expenses);",
                "limit food = 10000;",
                "warn food;"
        );
        CompilationResult r = compiler.compile(src);
        check("Fig1 compiles cleanly through all 6 phases", r.isSuccess());
        check("Fig1 SymbolTable has 8 entries", r.getSymbolTable().size() == 8);
        check("Fig1 FunctionTable has remainder", r.getFunctionTable().contains("remainder"));
        check("Fig1 LimitTable has food", r.getLimitTable().contains("food"));

        String rawTac = TACGenerator.formatList(r.getRawTac());
        String optTac = TACGenerator.formatList(r.getOptimizedTac());
        String asm = TargetCodeGen.formatList(r.getTargetAsm());

        check("Fig1 raw TAC contains tax = t1", rawTac.contains("tax = t1"));
        check("Fig1 raw TAC contains groceries[0] = 4000 & 4100",
                rawTac.contains("groceries[0] = 4000") && rawTac.contains("groceries[0] = 4100"));
        check("Fig1 opt TAC removes redundant store 4000", !optTac.contains("groceries[0] = 4000"));
        check("Fig1 opt TAC folds tax = income * 0.15", optTac.contains("tax = income * 0.15"));
        check("Fig1 opt TAC folds savings = income - expenses", optTac.contains("savings = income - expenses"));
        check("Fig1 opt TAC fewer instructions than raw TAC",
                r.getOptimizedTac().size() < r.getRawTac().size());
        check("Fig1 asm contains ALLOC groceries, 3", asm.contains("ALLOC  groceries, 3"));
        check("Fig1 asm contains CMPGT, JFALSE, CALL_WARN",
                asm.contains("CMPGT") && asm.contains("JFALSE") && asm.contains("CALL_WARN food, 10000"));
    }

    private static void testT1CoreAndPrecedence() {
        String src = String.join("\n",
                "int a = 10;",
                "int b = 20;",
                "int c = a + b * 3;",
                "int d = (a + b) * 3;",
                "float ratio = d / 4.0;"
        );
        CompilationResult r = compiler.compile(src);
        check("T1 compiles cleanly", r.isSuccess());
        String rawTac = TACGenerator.formatList(r.getRawTac());
        // In a + b * 3, b * 3 must be emitted BEFORE a + t1
        int mulPos = rawTac.indexOf("b * 3");
        int addPos = rawTac.indexOf("a + t1");
        check("T1 precedence (* binds tighter than +)", mulPos >= 0 && addPos > mulPos);
        // In (a + b) * 3, a + b must be emitted BEFORE tN * 3
        int parenAdd = rawTac.indexOf("a + b");
        int parenMul = rawTac.indexOf("* 3", parenAdd);
        check("T1 parentheses override precedence", parenAdd >= 0 && parenMul > parenAdd);
    }

    private static void testT2InlineFunctions() {
        String src = String.join("\n",
                "func addTax(x, rate) = x + x * rate;",
                "func net(val, fee, rate) = addTax(val, rate) - fee;",
                "float base = 50000;",
                "float extra = 5000;",
                "float res = net(base + extra, 1200, 10%);"
        );
        CompilationResult r = compiler.compile(src);
        check("T2 nested inline functions compile cleanly", r.isSuccess());
        String rawTac = TACGenerator.formatList(r.getRawTac());
        int argEvalCount = countOccurrences(rawTac, "base + extra");
        check("T2 complex arg (base + extra) evaluated exactly once", argEvalCount == 1);
        check("T2 function defs emit no TAC", !rawTac.contains("func "));
    }

    private static void testT3PercentLiterals() {
        String valid = "float income = 80000;\nfloat tax = income * 15%;";
        CompilationResult rv = compiler.compile(valid);
        check("T3 valid 15% compiles cleanly", rv.isSuccess());
        check("T3 15% converts to 0.15 in TAC",
                TACGenerator.formatList(rv.getOptimizedTac()).contains("0.15"));

        String invalid = "float income = 80000;\nfloat tax = income * 15 %;";
        CompilationResult ri = compiler.compile(invalid);
        check("T3 invalid '15 %' triggers lexical error",
                !ri.isSuccess() && ri.getErrors().hasErrorsInPhase("Lexical"));
        check("T3 downstream TAC skipped on lexical error",
                ri.getPhaseStatus(3) == PhaseStatus.SKIPPED && ri.getPhaseStatus(5) == PhaseStatus.SKIPPED);
    }

    private static void testT4ArraysAndTotal() {
        String valid = String.join("\n",
                "float g[3] = {100, 200, 300};",
                "g[1] = 250;",
                "float s = total(g);"
        );
        CompilationResult rv = compiler.compile(valid);
        check("T4 valid array + update + total() compiles", rv.isSuccess());
        check("T4 total() expands array additions",
                TACGenerator.formatList(rv.getRawTac()).contains("g[0] + g[1]"));

        String oob = "float g[3] = {1, 2, 3};\ng[3] = 4;";
        check("T4 OOB index rejected", !compiler.compile(oob).isSuccess());

        String badInitLen = "float g[3] = {1, 2};";
        check("T4 initializer length mismatch rejected", !compiler.compile(badInitLen).isSuccess());

        String badSize = "int big[1001];";
        check("T4 array size > 1000 rejected", !compiler.compile(badSize).isSuccess());

        String bareArray = "float g[2] = {1, 2};\nfloat x = g + 1;";
        check("T4 bare array name outside total() rejected", !compiler.compile(bareArray).isSuccess());
    }

    private static void testT5LimitsAndWarnings() {
        String valid = String.join("\n",
                "float food = 12000;",
                "limit food = 10000;",
                "warn food;",
                "float arr[2] = {300, 400};",
                "limit arr = 500;",
                "warn arr;"
        );
        CompilationResult rv = compiler.compile(valid);
        check("T5 limit+warn on scalar and array compiles", rv.isSuccess());
        String tac = TACGenerator.formatList(rv.getRawTac());
        check("T5 emits jump-over-warn pattern",
                tac.contains("ifFalse") && tac.contains("warn food, 10000") && tac.contains("warn arr, 500"));

        String warnNoLimit = "float food = 12000;\nwarn food;";
        check("T5 warn without limit rejected", !compiler.compile(warnNoLimit).isSuccess());

        String dupLimit = "float food = 12000;\nlimit food = 10000;\nlimit food = 9000;";
        check("T5 duplicate limit rejected", !compiler.compile(dupLimit).isSuccess());
    }

    private static void testT6SemanticErrors() {
        check("T6 undeclared variable rejected", !compiler.compile("float x = y + 1;").isSuccess());
        check("T6 duplicate declaration rejected", !compiler.compile("int a = 1;\nint a = 2;").isSuccess());
        check("T6 float->int assignment rejected", !compiler.compile("int a = 3.5;").isSuccess());
        check("T6 float percent->int assignment rejected", !compiler.compile("int a = 15%;").isSuccess());
        check("T6 constant division by zero rejected", !compiler.compile("float x = 10 / 0;").isSuccess());
        check("T6 folded division by zero (5-5) rejected", !compiler.compile("float x = 10 / (5 - 5);").isSuccess());
        check("T6 variable/function name clash rejected",
                !compiler.compile("int foo = 1;\nfunc foo(x) = x + 1;").isSuccess());
        check("T6 recursion rejected",
                !compiler.compile("func rec(n) = rec(n - 1);").isSuccess());
        check("T6 global variable inside function rejected",
                !compiler.compile("float g = 10;\nfunc bad(x) = x + g;").isSuccess());
        check("T6 wrong argument count rejected",
                !compiler.compile("func add(a, b) = a + b;\nfloat x = add(5);").isSuccess());
        check("T6 downstream halted on semantic error",
                compiler.compile("int a = 3.5;").getPhaseStatus(3) == PhaseStatus.FAILED
                        || compiler.compile("int a = 3.5;").getPhaseStatus(3) == PhaseStatus.SKIPPED);
    }

    private static void testT7Optimization() {
        String src = String.join("\n",
                "float bonus = 100 * 15%;",
                "float base = 50000;",
                "float tA = base * 1;",
                "float items[2] = {100, 200};",
                "items[0] = 999;",
                "float s = total(items);"
        );
        CompilationResult r = compiler.compile(src);
        check("T7 compiles cleanly", r.isSuccess());
        String opt = TACGenerator.formatList(r.getOptimizedTac());
        check("T7 constant folding 100 * 0.15 -> 15.0", opt.contains("bonus = 15.0"));
        check("T7 algebraic identity base * 1 -> base", opt.contains("tA = base"));
        check("T7 redundant store items[0] = 100 eliminated", !opt.contains("items[0] = 100"));
        check("T7 fewer instructions after optimization",
                r.getOptimizedTac().size() < r.getRawTac().size());
    }

    private static void testT8TargetCodeGen() {
        String src = String.join("\n",
                "float a = 100;",
                "float b = 200;",
                "float c = a + b;",
                "limit c = 250;",
                "warn c;"
        );
        CompilationResult r = compiler.compile(src);
        List<AsmInstruction> asm = r.getTargetAsm();
        String text = TargetCodeGen.formatList(asm);
        check("T8 generates pseudo-assembly instructions", !asm.isEmpty());
        check("T8 emits MOV, LOAD, ADD, STORE, CMPGT, JFALSE, CALL_WARN",
                text.contains("MOV") && text.contains("LOAD") && text.contains("ADD")
                        && text.contains("STORE") && text.contains("CMPGT")
                        && text.contains("JFALSE") && text.contains("CALL_WARN"));
    }

    private static void testT9RecoveryAndLexErrors() {
        String src = String.join("\n",
                "float income = 80000",
                "float bad = @100;",
                "float rent = 25000;",
                "float broken = + + ;",
                "float food = 12000;"
        );
        CompilationResult r = compiler.compile(src);
        check("T9 reports both lexical and syntax errors",
                r.getErrors().hasErrorsInPhase("Lexical") && r.getErrors().hasErrorsInPhase("Syntax"));
        check("T9 parser recovers and reports multiple errors in one run",
                r.getErrors().size() >= 3);
        check("T9 line numbers recorded (> 0)",
                r.getErrors().getAll().stream().allMatch(e -> e.getLine() > 0));
    }

    private static void testBudgetSimulatorAndWebJson() {
        String src = String.join("\n",
                "func remainder(inc, exp) = inc - exp;",
                "float income = 80000;",
                "float rent = 25000;",
                "float food = 12000;",
                "float tax = income * 15%;",
                "float groceries[3] = {4000, 4500, 5200};",
                "groceries[0] = 4100;",
                "float groceryTotal = total(groceries);",
                "float expenses = rent + food + groceryTotal;",
                "float savings = remainder(income, expenses);",
                "limit food = 10000;",
                "warn food;"
        );
        CompilationResult r = compiler.compile(src);
        mizan.web.BudgetSimulator sim = new mizan.web.BudgetSimulator();
        mizan.web.BudgetSimulator.SimulationResult sr =
                sim.simulate(r.getAst(), r.getFunctionTable(), r.getLimitTable());
        check("Sim computes 1 warning on food", sr.warnings.size() == 1);
        check("Sim flags food (12000) exceeding limit (10000)", sr.warnings.get(0).exceeded);
        double taxVal = sr.values.stream().filter(v -> "tax".equals(v.name)).findFirst().get().numericValue;
        double gTot = sr.values.stream().filter(v -> "groceryTotal".equals(v.name)).findFirst().get().numericValue;
        double sav = sr.values.stream().filter(v -> "savings".equals(v.name)).findFirst().get().numericValue;
        check("Sim tax = 12000", Math.abs(taxVal - 12000.0) < 0.001);
        check("Sim groceryTotal = 13800 (4100+4500+5200)", Math.abs(gTot - 13800.0) < 0.001);
        check("Sim savings = 29200 (80000-50800)", Math.abs(sav - 29200.0) < 0.001);

        try {
            mizan.web.MizanWebServer ws = new mizan.web.MizanWebServer();
            String json = ws.serializeResult(r, 1234L);
            check("Web JSON contains phases, tokens, ast, simulation",
                    json.contains("\"phases\":[") && json.contains("\"tokens\":[")
                            && json.contains("\"ast\":{") && json.contains("\"simulation\":{"));
        } catch (Exception ex) {
            check("Web JSON serialization succeeded", false);
        }
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("  [PASS] " + name);
        } else {
            failed++;
            System.out.println("  [FAIL] " + name);
        }
    }

    private static int countOccurrences(String haystack, String needle) {
        int count = 0;
        int idx = 0;
        while ((idx = haystack.indexOf(needle, idx)) != -1) {
            count++;
            idx += needle.length();
        }
        return count;
    }
}
