package mizan.cli;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;
import mizan.codegen.TargetCodeGen;
import mizan.compiler.CompilationResult;
import mizan.compiler.MizanCompiler;
import mizan.lexer.TokenRecord;
import mizan.opt.OptimizationStep;
import mizan.tac.TACGenerator;

/**
 * Headless CLI runner for Mizan compiler testing and automated grading.
 *
 * Usage:
 *   java mizan.cli.MizanCLI <file.mizan> [--tokens] [--ast] [--tables] [--tac] [--opt] [--asm] [--all]
 */
public class MizanCLI {
    public static void main(String[] args) {
        if (args.length == 0 || "--help".equals(args[0]) || "-h".equals(args[0])) {
            printUsage();
            System.exit(args.length == 0 ? 1 : 0);
        }

        String filePath = null;
        Set<String> flags = new HashSet<>();
        for (String arg : args) {
            if (arg.startsWith("--")) {
                flags.add(arg.toLowerCase());
            } else if (filePath == null) {
                filePath = arg;
            } else {
                System.err.println("Unexpected argument: " + arg);
                printUsage();
                System.exit(1);
            }
        }

        if (filePath == null) {
            System.err.println("Error: missing input .mizan file path.");
            printUsage();
            System.exit(1);
        }

        Path path = Paths.get(filePath);
        if (!Files.exists(path)) {
            System.err.println("Error: file not found -> " + path.toAbsolutePath());
            System.exit(1);
        }

        String source;
        try {
            source = Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            System.err.println("Error reading file: " + ex.getMessage());
            System.exit(1);
            return;
        }

        MizanCompiler compiler = new MizanCompiler();
        CompilationResult res = compiler.compile(source);

        boolean showAll = flags.isEmpty() || flags.contains("--all");
        boolean showTokens = showAll || flags.contains("--tokens");
        boolean showAst = showAll || flags.contains("--ast");
        boolean showTables = showAll || flags.contains("--tables");
        boolean showTac = showAll || flags.contains("--tac");
        boolean showOpt = showAll || flags.contains("--opt");
        boolean showAsm = showAll || flags.contains("--asm");

        System.out.println("=== Mizan Compiler CLI: " + path.getFileName() + " ===");
        StringBuilder pipeline = new StringBuilder("Pipeline: ");
        for (int i = 0; i < MizanCompiler.PHASE_NAMES.length; i++) {
            if (i > 0) pipeline.append(" | ");
            pipeline.append(MizanCompiler.PHASE_NAMES[i])
                    .append("=")
                    .append(res.getPhaseStatus(i).getLabel().toUpperCase());
        }
        System.out.println(pipeline);
        System.out.println();

        if (showTokens) {
            System.out.println("--- Phase 1: Token Stream (" + res.getTokens().size() + " tokens) ---");
            System.out.printf("%-4s %-16s %-14s %-6s %-6s %s%n", "#", "Lexeme", "Type", "Line", "Col", "Value/Note");
            System.out.println("------------------------------------------------------------------");
            for (TokenRecord t : res.getTokens()) {
                System.out.println(t);
            }
            System.out.println();
        }

        if (showAst && res.getAst() != null) {
            System.out.println("--- Phase 2: Abstract Syntax Tree ---");
            System.out.println(res.getAst().toPrettyString());
            System.out.println();
        }

        if (showTables) {
            System.out.println("--- Phase 3: Symbol Table ---");
            System.out.println(res.getSymbolTable().formatTable());
            System.out.println();
            System.out.println("--- Phase 3: Function Table ---");
            System.out.println(res.getFunctionTable().formatTable());
            System.out.println();
            System.out.println("--- Phase 3: Limit Table ---");
            System.out.println(res.getLimitTable().formatTable());
            System.out.println();
        }

        if (res.getErrors().hasErrors()) {
            System.out.println("--- Diagnostics (" + res.getErrors().size() + " error(s)) ---");
            System.out.println(res.getErrors().formatAll());
            System.exit(2);
        }

        if (showTac) {
            System.out.println("--- Phase 4: Unoptimized TAC (" + res.getRawTac().size() + " instructions) ---");
            System.out.println(TACGenerator.formatList(res.getRawTac()));
            System.out.println();
        }

        if (showOpt) {
            System.out.println("--- Phase 5: Optimized TAC (" + res.getOptimizedTac().size()
                    + " instructions, reduced from " + res.getRawTac().size() + ") ---");
            System.out.println(TACGenerator.formatList(res.getOptimizedTac()));
            if (!res.getOptimizationLog().isEmpty()) {
                System.out.println();
                System.out.println("Applied Optimizations (" + res.getOptimizationLog().size() + "):");
                for (OptimizationStep step : res.getOptimizationLog()) {
                    System.out.println("  * " + step);
                }
            }
            System.out.println();
        }

        if (showAsm) {
            System.out.println("--- Phase 6: Target Pseudo-Assembly (" + res.getTargetAsm().size()
                    + " instructions, registers: " + res.getRegistersUsed() + ") ---");
            System.out.println(TargetCodeGen.formatList(res.getTargetAsm()));
            System.out.println();
        }

        System.out.println("Compilation succeeded.");
    }

    private static void printUsage() {
        System.out.println("Mizan Compiler CLI (CSC441 - COMSATS University Islamabad, Abbottabad Campus)");
        System.out.println("Usage:");
        System.out.println("  java mizan.cli.MizanCLI <file.mizan> [flags]");
        System.out.println();
        System.out.println("Flags:");
        System.out.println("  --tokens   Show Phase 1 JFlex token stream");
        System.out.println("  --ast      Show Phase 2 Abstract Syntax Tree");
        System.out.println("  --tables   Show Phase 3 Symbol, Function, and Limit tables");
        System.out.println("  --tac      Show Phase 4 unoptimized Three-Address Code");
        System.out.println("  --opt      Show Phase 5 optimized TAC and transformation log");
        System.out.println("  --asm      Show Phase 6 register-based pseudo-assembly");
        System.out.println("  --all      Show all compiler phases (default when no flags given)");
    }
}
