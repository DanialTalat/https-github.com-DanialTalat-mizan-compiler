package mizan.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.Desktop;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import mizan.ast.ASTNode;
import mizan.codegen.AsmInstruction;
import mizan.compiler.CompilationResult;
import mizan.compiler.MizanCompiler;
import mizan.compiler.PhaseStatus;
import mizan.diagnostics.CompilerError;
import mizan.lexer.TokenRecord;
import mizan.opt.OptimizationStep;
import mizan.semantic.FunctionTable;
import mizan.semantic.LimitTable;
import mizan.semantic.SymbolTable;
import mizan.tac.TACInstruction;
import mizan.ui.SamplePrograms;

/**
 * Lightweight, zero-dependency HTTP server that powers the interactive
 * Mizan Web Workspace using the real 6-phase Java compiler backend.
 *
 * Usage:
 *   java mizan.web.MizanWebServer [port] [--no-open]
 */
public class MizanWebServer {
    private static final int DEFAULT_PORT = 8080;
    private final MizanCompiler compiler = new MizanCompiler();
    private final BudgetSimulator simulator = new BudgetSimulator();
    private final byte[] indexHtmlBytes;

    public MizanWebServer() throws IOException {
        try (InputStream in = MizanWebServer.class.getResourceAsStream("index.html")) {
            if (in == null) {
                throw new IOException("Missing web resource: mizan/web/index.html");
            }
            this.indexHtmlBytes = in.readAllBytes();
        }
    }

    public HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", this::handleIndex);
        server.createContext("/api/samples", this::handleSamples);
        server.createContext("/api/compile", this::handleCompile);
        server.createContext("/api/health", ex -> sendJson(ex, 200, "{\"status\":\"ok\",\"compiler\":\"Mizan 6-Phase\"}"));
        server.setExecutor(null);
        server.start();
        return server;
    }

    private void handleIndex(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        String path = ex.getRequestURI().getPath();
        if (!"/".equals(path) && !"/index.html".equals(path)) {
            sendJson(ex, 404, "{\"error\":\"Not found\"}");
            return;
        }
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(200, indexHtmlBytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(indexHtmlBytes);
        }
    }

    private void handleSamples(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> samples = SamplePrograms.getSamples();
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Map.Entry<String, String> e : samples.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"name\":").append(JsonUtil.quote(e.getKey()))
              .append(",\"code\":").append(JsonUtil.quote(e.getValue()))
              .append('}');
        }
        sb.append(']');
        sendJson(ex, 200, sb.toString());
    }

    private void handleCompile(HttpExchange ex) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            ex.getResponseHeaders().set("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
            ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
            ex.sendResponseHeaders(204, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Use POST with source code\"}");
            return;
        }
        String source = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

        long startNs = System.nanoTime();
        CompilationResult res = compiler.compile(source);
        long elapsedMicros = (System.nanoTime() - startNs) / 1000L;

        String json = serializeResult(res, elapsedMicros);
        sendJson(ex, 200, json);
    }

    public String serializeResult(CompilationResult res, long elapsedMicros) {
        StringBuilder sb = new StringBuilder(4096);
        sb.append('{');
        sb.append("\"success\":").append(res.isSuccess()).append(',');
        sb.append("\"elapsedMs\":").append(String.format(java.util.Locale.US, "%.2f", elapsedMicros / 1000.0)).append(',');

        // Pipeline phases
        sb.append("\"phases\":[");
        for (int i = 0; i < MizanCompiler.PHASE_NAMES.length; i++) {
            if (i > 0) sb.append(',');
            PhaseStatus ps = res.getPhaseStatus(i);
            sb.append("{\"index\":").append(i)
              .append(",\"name\":").append(JsonUtil.quote(MizanCompiler.PHASE_NAMES[i]))
              .append(",\"status\":").append(JsonUtil.quote(ps.getLabel()))
              .append('}');
        }
        sb.append("],");

        // Tokens & token type counts
        Map<String, Integer> tokenCounts = new LinkedHashMap<>();
        sb.append("\"tokens\":[");
        List<TokenRecord> tokens = res.getTokens();
        for (int i = 0; i < tokens.size(); i++) {
            TokenRecord t = tokens.get(i);
            tokenCounts.merge(t.getType(), 1, Integer::sum);
            if (i > 0) sb.append(',');
            sb.append("{\"index\":").append(t.getIndex())
              .append(",\"lexeme\":").append(JsonUtil.quote(t.getLexeme()))
              .append(",\"type\":").append(JsonUtil.quote(t.getType()))
              .append(",\"line\":").append(t.getLine())
              .append(",\"column\":").append(t.getColumn())
              .append(",\"value\":").append(JsonUtil.quote(t.getValueDisplay()))
              .append('}');
        }
        sb.append("],");

        sb.append("\"tokenCounts\":{");
        boolean firstTc = true;
        for (Map.Entry<String, Integer> e : tokenCounts.entrySet()) {
            if (!firstTc) sb.append(',');
            firstTc = false;
            sb.append(JsonUtil.quote(e.getKey())).append(':').append(e.getValue());
        }
        sb.append("},");

        // AST (structured tree + pretty text)
        sb.append("\"ast\":");
        if (res.getAst() != null) {
            appendAstNode(sb, res.getAst());
        } else {
            sb.append("null");
        }
        sb.append(',');
        sb.append("\"astText\":").append(JsonUtil.quote(res.getAst() != null ? res.getAst().toPrettyString() : ""));
        sb.append(',');

        // Symbol Table
        sb.append("\"symbolTable\":[");
        boolean first = true;
        for (SymbolTable.Entry e : res.getSymbolTable().getAll()) {
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"name\":").append(JsonUtil.quote(e.getName()))
              .append(",\"type\":").append(JsonUtil.quote(e.getType().toString()))
              .append(",\"kind\":").append(JsonUtil.quote(e.getKindDisplay()))
              .append(",\"size\":").append(e.getSize())
              .append(",\"line\":").append(e.getDeclLine())
              .append('}');
        }
        sb.append("],");

        // Function Table
        sb.append("\"functionTable\":[");
        first = true;
        for (FunctionTable.Entry e : res.getFunctionTable().getAll()) {
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"name\":").append(JsonUtil.quote(e.getName()))
              .append(",\"params\":").append(JsonUtil.quote(e.getSignature()))
              .append(",\"body\":").append(JsonUtil.quote(e.getBodySummary()))
              .append(",\"line\":").append(e.getDeclLine())
              .append('}');
        }
        sb.append("],");

        // Limit Table
        sb.append("\"limitTable\":[");
        first = true;
        for (LimitTable.Entry e : res.getLimitTable().getAll()) {
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"target\":").append(JsonUtil.quote(e.getTargetName()))
              .append(",\"maxValue\":").append(JsonUtil.quote(e.getRawLexeme()))
              .append(",\"kind\":").append(JsonUtil.quote(e.isArray() ? "array" : "scalar"))
              .append(",\"line\":").append(e.getDeclLine())
              .append('}');
        }
        sb.append("],");

        // Raw TAC
        sb.append("\"rawTac\":[");
        for (int i = 0; i < res.getRawTac().size(); i++) {
            TACInstruction ins = res.getRawTac().get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"line\":").append(i + 1)
              .append(",\"kind\":").append(JsonUtil.quote(ins.getKind().name()))
              .append(",\"code\":").append(JsonUtil.quote(ins.toCodeString()))
              .append('}');
        }
        sb.append("],");

        // Optimized TAC
        sb.append("\"optimizedTac\":[");
        for (int i = 0; i < res.getOptimizedTac().size(); i++) {
            TACInstruction ins = res.getOptimizedTac().get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"line\":").append(i + 1)
              .append(",\"kind\":").append(JsonUtil.quote(ins.getKind().name()))
              .append(",\"code\":").append(JsonUtil.quote(ins.toCodeString()))
              .append('}');
        }
        sb.append("],");

        // Optimization Log
        sb.append("\"optimizationLog\":[");
        for (int i = 0; i < res.getOptimizationLog().size(); i++) {
            OptimizationStep step = res.getOptimizationLog().get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"pass\":").append(JsonUtil.quote(step.getPassName()))
              .append(",\"before\":").append(JsonUtil.quote(step.getBefore()))
              .append(",\"after\":").append(JsonUtil.quote(step.getAfter()))
              .append(",\"reason\":").append(JsonUtil.quote(step.getDescription()))
              .append('}');
        }
        sb.append("],");

        // Target Pseudo-Assembly + opcode frequency
        Map<String, Integer> opcodeCounts = new TreeMap<>();
        sb.append("\"targetAsm\":[");
        for (int i = 0; i < res.getTargetAsm().size(); i++) {
            AsmInstruction ins = res.getTargetAsm().get(i);
            if (!ins.isLabel()) {
                opcodeCounts.merge(ins.getOpcode(), 1, Integer::sum);
            }
            if (i > 0) sb.append(',');
            sb.append("{\"line\":").append(i + 1)
              .append(",\"opcode\":").append(JsonUtil.quote(ins.getOpcode()))
              .append(",\"operands\":").append(JsonUtil.quote(ins.getOperands()))
              .append(",\"isLabel\":").append(ins.isLabel())
              .append(",\"text\":").append(JsonUtil.quote(ins.toString()))
              .append('}');
        }
        sb.append("],");

        sb.append("\"opcodeCounts\":{");
        boolean firstOp = true;
        for (Map.Entry<String, Integer> e : opcodeCounts.entrySet()) {
            if (!firstOp) sb.append(',');
            firstOp = false;
            sb.append(JsonUtil.quote(e.getKey())).append(':').append(e.getValue());
        }
        sb.append("},");

        sb.append("\"registersUsed\":").append(JsonUtil.stringArray(res.getRegistersUsed())).append(',');

        // Unified Errors
        sb.append("\"errors\":[");
        List<CompilerError> errs = res.getErrors().getAll();
        for (int i = 0; i < errs.size(); i++) {
            CompilerError e = errs.get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"phase\":").append(JsonUtil.quote(e.getPhase()))
              .append(",\"line\":").append(e.getLine())
              .append(",\"column\":").append(e.getColumn())
              .append(",\"rule\":").append(JsonUtil.quote(e.getRule()))
              .append(",\"message\":").append(JsonUtil.quote(e.getMessage()))
              .append('}');
        }
        sb.append("],");

        // Budget Preview (runs only when all 6 compiler phases succeed)
        sb.append("\"simulation\":");
        if (res.isSuccess() && res.getAst() != null) {
            BudgetSimulator.SimulationResult sim = simulator.simulate(
                    res.getAst(), res.getFunctionTable(), res.getLimitTable());
            sb.append("{\"values\":[");
            for (int i = 0; i < sim.values.size(); i++) {
                BudgetSimulator.VarValue v = sim.values.get(i);
                if (i > 0) sb.append(',');
                sb.append("{\"name\":").append(JsonUtil.quote(v.name))
                  .append(",\"kind\":").append(JsonUtil.quote(v.kind))
                  .append(",\"value\":").append(JsonUtil.quote(v.valueDisplay))
                  .append(",\"numeric\":").append(JsonUtil.formatNumber(v.numericValue))
                  .append('}');
            }
            sb.append("],\"warnings\":[");
            for (int i = 0; i < sim.warnings.size(); i++) {
                BudgetSimulator.WarningResult w = sim.warnings.get(i);
                if (i > 0) sb.append(',');
                sb.append("{\"target\":").append(JsonUtil.quote(w.target))
                  .append(",\"actual\":").append(JsonUtil.quote(w.actualDisplay))
                  .append(",\"limit\":").append(JsonUtil.quote(w.limitDisplay))
                  .append(",\"exceeded\":").append(w.exceeded)
                  .append(",\"message\":").append(JsonUtil.quote(w.message))
                  .append('}');
            }
            sb.append("]}");
        } else {
            sb.append("null");
        }

        sb.append('}');
        return sb.toString();
    }

    private void appendAstNode(StringBuilder sb, ASTNode node) {
        sb.append("{\"label\":").append(JsonUtil.quote(node.getLabel()))
          .append(",\"line\":").append(node.getLine())
          .append(",\"children\":[");
        List<ASTNode> children = node.getChildren();
        for (int i = 0; i < children.size(); i++) {
            if (i > 0) sb.append(',');
            appendAstNode(sb, children.get(i));
        }
        sb.append("]}");
    }

    private void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    public static void main(String[] args) throws Exception {
        int port = DEFAULT_PORT;
        boolean autoOpen = true;
        for (String arg : args) {
            if ("--no-open".equalsIgnoreCase(arg)) {
                autoOpen = false;
            } else {
                try {
                    port = Integer.parseInt(arg);
                } catch (NumberFormatException ignored) {
                    System.err.println("Ignoring unrecognized argument: " + arg);
                }
            }
        }

        MizanWebServer app = new MizanWebServer();
        HttpServer server = app.start(port);
        String url = "http://localhost:" + port;

        System.out.println("============================================================");
        System.out.println("  Mizan Interactive 6-Phase Compiler — Web Workspace");
        System.out.println("  CSC441 | COMSATS University Islamabad, Abbottabad Campus");
        System.out.println("  Running at: " + url);
        System.out.println("  Press Ctrl+C to stop the server.");
        System.out.println("============================================================");

        if (autoOpen && Desktop.isDesktopSupported()) {
            try {
                Desktop.getDesktop().browse(new URI(url));
            } catch (Exception ignored) {
                // Headless or browser launch unavailable; user can open URL manually.
            }
        }

        // Keep JVM alive cleanly until Ctrl+C
        Thread.currentThread().join();
        server.stop(0);
    }
}
