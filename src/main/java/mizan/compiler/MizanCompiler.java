package mizan.compiler;

import java.io.StringReader;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import mizan.ast.ProgramNode;
import mizan.codegen.AsmInstruction;
import mizan.codegen.TargetCodeGen;
import mizan.diagnostics.ErrorList;
import mizan.lexer.MizanLexer;
import mizan.lexer.TokenRecord;
import mizan.opt.OptimizationStep;
import mizan.opt.TACOptimizer;
import mizan.parser.MizanParser;
import mizan.semantic.FunctionTable;
import mizan.semantic.LimitTable;
import mizan.semantic.SemanticAnalyzer;
import mizan.semantic.SymbolTable;
import mizan.tac.TACGenerator;
import mizan.tac.TACInstruction;

/**
 * Decoupled 6-phase Mizan compilation pipeline driver.
 * Completely independent of JavaFX so it can be invoked from the UI, CLI, or tests.
 */
public class MizanCompiler {
    public static final String[] PHASE_NAMES = {
        "1. Lexical",
        "2. Syntax",
        "3. Semantic",
        "4. TAC Gen",
        "5. Optimizer",
        "6. Target Asm"
    };

    public CompilationResult compile(String source) {
        PhaseStatus[] status = {
            PhaseStatus.PENDING, PhaseStatus.PENDING, PhaseStatus.PENDING,
            PhaseStatus.PENDING, PhaseStatus.PENDING, PhaseStatus.PENDING
        };
        ErrorList errors = new ErrorList();
        List<TokenRecord> tokens = Collections.emptyList();
        ProgramNode ast = null;
        SymbolTable symbolTable = new SymbolTable();
        FunctionTable functionTable = new FunctionTable();
        LimitTable limitTable = new LimitTable();
        List<TACInstruction> rawTac = Collections.emptyList();
        List<TACInstruction> optTac = Collections.emptyList();
        List<OptimizationStep> optLog = Collections.emptyList();
        List<AsmInstruction> targetAsm = Collections.emptyList();
        Set<String> regsUsed = Collections.emptySet();

        if (source == null || source.trim().isEmpty()) {
            errors.addSyntax(1, 1, "EMPTY_PROGRAM", "Source program is empty");
            status[0] = PhaseStatus.PASSED;
            status[1] = PhaseStatus.FAILED;
            for (int i = 2; i < 6; i++) status[i] = PhaseStatus.SKIPPED;
            return new CompilationResult(status, tokens, null, symbolTable, functionTable,
                    limitTable, rawTac, optTac, optLog, targetAsm, regsUsed, errors);
        }

        // Phase 1: Lexical Analysis (also captures token stream cleanly even if errors occur)
        MizanLexer lexOnly = new MizanLexer(new StringReader(source));
        lexOnly.setErrorList(errors);
        try {
            while (lexOnly.next_token().sym != mizan.parser.sym.EOF) {
                // drain all tokens so every lexical error is collected
            }
            tokens = lexOnly.getTokens();
        } catch (Exception ex) {
            errors.addLexical(1, 1, "LEXER_EXCEPTION", ex.getMessage());
        }
        status[0] = errors.hasErrorsInPhase("Lexical") ? PhaseStatus.FAILED : PhaseStatus.PASSED;

        // Phase 2: Syntax Analysis (CUP LALR(1) parser with ';' error recovery)
        ErrorList parseErrors = new ErrorList();
        MizanLexer parserLexer = new MizanLexer(new StringReader(source));
        parserLexer.setErrorList(parseErrors); // avoid duplicating lexical errors
        MizanParser parser = new MizanParser(parserLexer);
        parser.setErrorList(errors);
        try {
            parser.parse();
            ast = parser.getAstRoot();
        } catch (Exception ex) {
            if (!errors.hasErrorsInPhase("Syntax")) {
                errors.addSyntax(1, 1, "PARSER_EXCEPTION", "Parsing aborted: " + ex.getMessage());
            }
        }
        status[1] = errors.hasErrorsInPhase("Syntax") ? PhaseStatus.FAILED : PhaseStatus.PASSED;

        // Halt downstream phases if lexical or syntax errors occurred
        if (errors.hasErrors()) {
            for (int i = 2; i < 6; i++) {
                status[i] = PhaseStatus.SKIPPED;
            }
            return new CompilationResult(status, tokens, ast, symbolTable, functionTable,
                    limitTable, rawTac, optTac, optLog, targetAsm, regsUsed, errors);
        }

        // Phase 3: Semantic Analysis
        SemanticAnalyzer semantic = new SemanticAnalyzer(errors);
        semantic.analyze(ast);
        symbolTable = semantic.getSymbolTable();
        functionTable = semantic.getFunctionTable();
        limitTable = semantic.getLimitTable();
        status[2] = errors.hasErrorsInPhase("Semantic") ? PhaseStatus.FAILED : PhaseStatus.PASSED;

        if (errors.hasErrors()) {
            for (int i = 3; i < 6; i++) {
                status[i] = PhaseStatus.SKIPPED;
            }
            return new CompilationResult(status, tokens, ast, symbolTable, functionTable,
                    limitTable, rawTac, optTac, optLog, targetAsm, regsUsed, errors);
        }

        // Phase 4: Intermediate Code Generation (TAC)
        TACGenerator tacGen = new TACGenerator(symbolTable, functionTable, limitTable);
        rawTac = tacGen.generate(ast);
        status[3] = PhaseStatus.PASSED;

        // Phase 5: Intermediate Code Optimization
        TACOptimizer optimizer = new TACOptimizer();
        optTac = optimizer.optimize(rawTac);
        optLog = optimizer.getLog();
        status[4] = PhaseStatus.PASSED;

        // Phase 6: Target Code Generation (Pseudo-Assembly)
        TargetCodeGen codeGen = new TargetCodeGen();
        targetAsm = codeGen.generate(optTac);
        regsUsed = codeGen.getRegistersUsed();
        status[5] = PhaseStatus.PASSED;

        return new CompilationResult(status, tokens, ast, symbolTable, functionTable,
                limitTable, rawTac, optTac, optLog, targetAsm, regsUsed, errors);
    }
}
