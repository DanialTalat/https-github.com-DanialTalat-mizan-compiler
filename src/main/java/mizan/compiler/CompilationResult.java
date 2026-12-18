package mizan.compiler;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import mizan.ast.ProgramNode;
import mizan.codegen.AsmInstruction;
import mizan.diagnostics.ErrorList;
import mizan.lexer.TokenRecord;
import mizan.opt.OptimizationStep;
import mizan.semantic.FunctionTable;
import mizan.semantic.LimitTable;
import mizan.semantic.SymbolTable;
import mizan.tac.TACInstruction;

/**
 * Immutable snapshot returned by {@link MizanCompiler#compile(String)} containing
 * every phase's status, output artifact, and unified diagnostic errors.
 */
public class CompilationResult {
    private final PhaseStatus[] phaseStatuses;
    private final List<TokenRecord> tokens;
    private final ProgramNode ast;
    private final SymbolTable symbolTable;
    private final FunctionTable functionTable;
    private final LimitTable limitTable;
    private final List<TACInstruction> rawTac;
    private final List<TACInstruction> optimizedTac;
    private final List<OptimizationStep> optimizationLog;
    private final List<AsmInstruction> targetAsm;
    private final Set<String> registersUsed;
    private final ErrorList errors;

    public CompilationResult(PhaseStatus[] phaseStatuses,
                             List<TokenRecord> tokens,
                             ProgramNode ast,
                             SymbolTable symbolTable,
                             FunctionTable functionTable,
                             LimitTable limitTable,
                             List<TACInstruction> rawTac,
                             List<TACInstruction> optimizedTac,
                             List<OptimizationStep> optimizationLog,
                             List<AsmInstruction> targetAsm,
                             Set<String> registersUsed,
                             ErrorList errors) {
        this.phaseStatuses = phaseStatuses.clone();
        this.tokens = tokens == null ? Collections.emptyList() : tokens;
        this.ast = ast;
        this.symbolTable = symbolTable;
        this.functionTable = functionTable;
        this.limitTable = limitTable;
        this.rawTac = rawTac == null ? Collections.emptyList() : rawTac;
        this.optimizedTac = optimizedTac == null ? Collections.emptyList() : optimizedTac;
        this.optimizationLog = optimizationLog == null ? Collections.emptyList() : optimizationLog;
        this.targetAsm = targetAsm == null ? Collections.emptyList() : targetAsm;
        this.registersUsed = registersUsed == null ? Collections.emptySet() : registersUsed;
        this.errors = errors;
    }

    public PhaseStatus getPhaseStatus(int zeroBasedIndex) {
        return phaseStatuses[zeroBasedIndex];
    }

    public PhaseStatus[] getPhaseStatuses() {
        return phaseStatuses.clone();
    }

    public boolean isSuccess() {
        return !errors.hasErrors();
    }

    public List<TokenRecord> getTokens() {
        return tokens;
    }

    public ProgramNode getAst() {
        return ast;
    }

    public SymbolTable getSymbolTable() {
        return symbolTable;
    }

    public FunctionTable getFunctionTable() {
        return functionTable;
    }

    public LimitTable getLimitTable() {
        return limitTable;
    }

    public List<TACInstruction> getRawTac() {
        return rawTac;
    }

    public List<TACInstruction> getOptimizedTac() {
        return optimizedTac;
    }

    public List<OptimizationStep> getOptimizationLog() {
        return optimizationLog;
    }

    public List<AsmInstruction> getTargetAsm() {
        return targetAsm;
    }

    public Set<String> getRegistersUsed() {
        return registersUsed;
    }

    public ErrorList getErrors() {
        return errors;
    }
}
