package mizan.ui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.application.Application;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import mizan.ast.ASTNode;
import mizan.codegen.TargetCodeGen;
import mizan.compiler.CompilationResult;
import mizan.compiler.MizanCompiler;
import mizan.compiler.PhaseStatus;
import mizan.diagnostics.CompilerError;
import mizan.lexer.TokenRecord;
import mizan.opt.OptimizationStep;
import mizan.semantic.FunctionTable;
import mizan.semantic.LimitTable;
import mizan.semantic.SymbolTable;
import mizan.tac.TACGenerator;

/**
 * Interactive JavaFX visual workspace for the 6-phase Mizan compiler.
 * Implements all 8 workspace components specified in the CSC441 proposal:
 *   1. Source Code Editor (line numbers, syntax highlight preview, samples, Compile)
 *   2. 6-Phase Pipeline Bar (live Pending/Passed/Failed/Skipped indicators)
 *   3. Token Table
 *   4. Expandable AST Viewer
 *   5. Semantic Panel (Symbol, Function, Limit tables & errors)
 *   6. TAC & Optimization Side-by-Side Comparison View
 *   7. Target Pseudo-Assembly Panel with instruction count
 *   8. Next / Previous Phase Stepping Controls
 */
public class MizanApp extends Application {
    private static final Set<String> KEYWORDS = new HashSet<>(Arrays.asList(
            "int", "float", "func", "limit", "warn", "total"));
    private static final Pattern HIGHLIGHT_PATTERN = Pattern.compile(
            "(?<COMMENT>//[^\\n]*)"
            + "|(?<PERCENT>[0-9]+(?:\\.[0-9]+)?%)"
            + "|(?<BADPERCENT>[0-9]+(?:\\.[0-9]+)?[ \\t]+%)"
            + "|(?<NUMBER>[0-9]+(?:\\.[0-9]+)?)"
            + "|(?<WORD>[A-Za-z_][A-Za-z0-9_]*)"
            + "|(?<OP>[+\\-*/=])"
            + "|(?<DELIM>[;,()\\[\\]{}])"
    );

    private final MizanCompiler compiler = new MizanCompiler();
    private CompilationResult lastResult;
    private int activePhaseIndex = 0;
    private File currentFile;

    // UI Controls
    private Stage primaryStage;
    private TextArea editorArea;
    private TextArea gutterArea;
    private TextFlow highlightFlow;
    private ScrollPane highlightScroll;
    private CheckBox previewToggle;
    private StackPane editorStack;

    private final Label[] phasePills = new Label[6];
    private Button prevPhaseBtn;
    private Button nextPhaseBtn;
    private TabPane outputTabs;
    private TabPane semanticTabs;

    private TableView<TokenRecord> tokenTable;
    private Label tokenCountBadge;
    private TreeView<String> astTreeView;
    private TableView<SymbolTable.Entry> symbolTableView;
    private TableView<FunctionTable.Entry> functionTableView;
    private TableView<LimitTable.Entry> limitTableView;
    private TableView<CompilerError> semanticErrorTable;
    private TextArea rawTacArea;
    private TextArea optTacArea;
    private Label tacStatsBadge;
    private TableView<OptimizationStep> optLogTable;
    private TextArea asmArea;
    private Label asmStatsBadge;
    private TableView<CompilerError> diagnosticTable;
    private Tab diagTab;
    private Label statusLabel;
    private Label cursorLabel;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        BorderPane root = new BorderPane();

        VBox topArea = new VBox(buildHeaderBar(), buildPipelineBar());
        root.setTop(topArea);

        SplitPane mainSplit = new SplitPane(buildEditorPane(), buildOutputTabs());
        mainSplit.setDividerPositions(0.39);
        root.setCenter(mainSplit);

        root.setBottom(buildStatusBar());

        Scene scene = new Scene(root, 1320, 820);
        String css = MizanApp.class.getResource("mizan.css") != null
                ? MizanApp.class.getResource("mizan.css").toExternalForm()
                : null;
        if (css != null) {
            scene.getStylesheets().add(css);
        }

        // Keyboard shortcuts: F5 or Ctrl+Enter to compile
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F5), this::runCompile);
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.ENTER, KeyCombination.CONTROL_DOWN), this::runCompile);

        stage.setTitle("Mizan — Interactive 6-Phase Compiler Workspace (CSC441)");
        stage.setScene(scene);
        stage.show();

        // Load sample program and compile on startup
        editorArea.setText(SamplePrograms.MONTHLY_BUDGET);
        updateLineNumbers();
        updateHighlightPreview();
        runCompile();
    }

    private HBox buildHeaderBar() {
        VBox titleBox = new VBox(1);
        Label title = new Label("Mizan");
        title.getStyleClass().add("app-title");
        Label subtitle = new Label("Full-Pipeline Interactive Compiler  •  CSC441  •  COMSATS University Islamabad, Abbottabad");
        subtitle.getStyleClass().add("app-subtitle");
        titleBox.getChildren().addAll(title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        ComboBox<String> sampleCombo = new ComboBox<>();
        Map<String, String> samples = SamplePrograms.getSamples();
        sampleCombo.getItems().addAll(samples.keySet());
        sampleCombo.setPromptText("Load Sample...");
        sampleCombo.setPrefWidth(220);
        sampleCombo.setOnAction(e -> {
            String key = sampleCombo.getValue();
            if (key != null && samples.containsKey(key)) {
                currentFile = null;
                editorArea.setText(samples.get(key));
                previewToggle.setSelected(false);
                updateLineNumbers();
                updateHighlightPreview();
                runCompile();
            }
        });

        Button openBtn = new Button("Open");
        openBtn.getStyleClass().add("toolbar-btn");
        openBtn.setOnAction(e -> openFile());

        Button saveBtn = new Button("Save");
        saveBtn.getStyleClass().add("toolbar-btn");
        saveBtn.setOnAction(e -> saveFile());

        Button compileBtn = new Button("▶  Compile  (F5)");
        compileBtn.getStyleClass().add("compile-btn");
        compileBtn.setOnAction(e -> runCompile());

        HBox bar = new HBox(10, titleBox, spacer, sampleCombo, openBtn, saveBtn, compileBtn);
        bar.getStyleClass().add("header-bar");
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private HBox buildPipelineBar() {
        HBox bar = new HBox(8);
        bar.getStyleClass().add("pipeline-bar");
        bar.setAlignment(Pos.CENTER_LEFT);

        for (int i = 0; i < MizanCompiler.PHASE_NAMES.length; i++) {
            final int idx = i;
            Label pill = new Label(MizanCompiler.PHASE_NAMES[i] + ": Pending");
            pill.getStyleClass().addAll("phase-pill", "phase-pending");
            pill.setOnMouseClicked(e -> focusPhase(idx));
            phasePills[i] = pill;
            bar.getChildren().add(pill);

            if (i < MizanCompiler.PHASE_NAMES.length - 1) {
                Label arrow = new Label("→");
                arrow.setStyle("-fx-text-fill: #8D9BAE; -fx-font-weight: bold;");
                bar.getChildren().add(arrow);
            }
        }

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        prevPhaseBtn = new Button("◀ Previous");
        prevPhaseBtn.getStyleClass().add("nav-btn");
        prevPhaseBtn.setOnAction(e -> stepPhase(-1));

        nextPhaseBtn = new Button("Next ▶");
        nextPhaseBtn.getStyleClass().add("nav-btn");
        nextPhaseBtn.setOnAction(e -> stepPhase(1));

        bar.getChildren().addAll(spacer, prevPhaseBtn, nextPhaseBtn);
        return bar;
    }

    private BorderPane buildEditorPane() {
        BorderPane pane = new BorderPane();

        Label headerTitle = new Label("Mizan Source Editor");
        headerTitle.getStyleClass().add("card-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        previewToggle = new CheckBox("Syntax Highlight View");
        previewToggle.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #1B4965;");
        previewToggle.setOnAction(e -> {
            boolean showHighlight = previewToggle.isSelected();
            if (showHighlight) {
                updateHighlightPreview();
            }
            highlightScroll.setVisible(showHighlight);
            editorArea.setVisible(!showHighlight);
            gutterArea.setVisible(!showHighlight);
        });

        HBox header = new HBox(8, headerTitle, spacer, previewToggle);
        header.getStyleClass().add("card-header");
        header.setAlignment(Pos.CENTER_LEFT);
        pane.setTop(header);

        gutterArea = new TextArea();
        gutterArea.setEditable(false);
        gutterArea.setFocusTraversable(false);
        gutterArea.setPrefWidth(48);
        gutterArea.getStyleClass().add("gutter-area");

        editorArea = new TextArea();
        editorArea.getStyleClass().add("code-area");
        editorArea.setWrapText(false);
        editorArea.textProperty().addListener((obs, o, n) -> {
            updateLineNumbers();
            if (previewToggle.isSelected()) {
                updateHighlightPreview();
            }
        });
        editorArea.scrollTopProperty().addListener((obs, o, n) -> gutterArea.setScrollTop(n.doubleValue()));
        editorArea.caretPositionProperty().addListener((obs, o, n) -> updateCursorLabel());

        HBox editableBox = new HBox(gutterArea, editorArea);
        HBox.setHgrow(editorArea, Priority.ALWAYS);

        highlightFlow = new TextFlow();
        highlightFlow.getStyleClass().add("highlight-pane");
        highlightFlow.setLineSpacing(3);
        highlightScroll = new ScrollPane(highlightFlow);
        highlightScroll.setFitToWidth(true);
        highlightScroll.setVisible(false);

        editorStack = new StackPane(editableBox, highlightScroll);
        pane.setCenter(editorStack);
        return pane;
    }

    private TabPane buildOutputTabs() {
        outputTabs = new TabPane();
        outputTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        outputTabs.getTabs().addAll(
                buildTokensTab(),
                buildAstTab(),
                buildSemanticTab(),
                buildTacOptTab(),
                buildAsmTab(),
                buildDiagnosticsTab()
        );

        outputTabs.getSelectionModel().selectedIndexProperty().addListener((obs, oldV, newV) -> {
            int idx = newV.intValue();
            if (idx >= 0 && idx <= 5) {
                activePhaseIndex = idx == 4 ? 5 : (idx == 3 ? Math.max(activePhaseIndex == 4 ? 4 : 3, 3) : idx);
                refreshPhasePillHighlight();
                updateNavButtons();
            }
        });

        return outputTabs;
    }

    private Tab buildTokensTab() {
        tokenTable = new TableView<>();
        tokenTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<TokenRecord, Number> idxCol = new TableColumn<>("#");
        idxCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getIndex()));
        idxCol.setMaxWidth(60);

        TableColumn<TokenRecord, String> lexCol = new TableColumn<>("Lexeme");
        lexCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getLexeme()));

        TableColumn<TokenRecord, String> typeCol = new TableColumn<>("Token Type");
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getType()));

        TableColumn<TokenRecord, Number> lineCol = new TableColumn<>("Line");
        lineCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getLine()));
        lineCol.setMaxWidth(70);

        TableColumn<TokenRecord, Number> colCol = new TableColumn<>("Col");
        colCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getColumn()));
        colCol.setMaxWidth(70);

        TableColumn<TokenRecord, String> valCol = new TableColumn<>("Note / Value");
        valCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getValueDisplay()));

        tokenTable.getColumns().addAll(idxCol, lexCol, typeCol, lineCol, colCol, valCol);

        tokenCountBadge = new Label("0 tokens");
        tokenCountBadge.getStyleClass().add("stat-badge");
        HBox bar = new HBox(8, new Label("Phase 1: JFlex Token Stream"), new Region(), tokenCountBadge);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);
        bar.getStyleClass().add("card-header");
        bar.setAlignment(Pos.CENTER_LEFT);

        BorderPane pane = new BorderPane(tokenTable, bar, null, null, null);
        return new Tab("1. Tokens", pane);
    }

    private Tab buildAstTab() {
        astTreeView = new TreeView<>();
        astTreeView.setShowRoot(true);

        Button expandBtn = new Button("Expand All");
        expandBtn.getStyleClass().add("nav-btn");
        expandBtn.setOnAction(e -> setTreeExpanded(astTreeView.getRoot(), true));

        Button collapseBtn = new Button("Collapse All");
        collapseBtn.getStyleClass().add("nav-btn");
        collapseBtn.setOnAction(e -> {
            setTreeExpanded(astTreeView.getRoot(), false);
            if (astTreeView.getRoot() != null) astTreeView.getRoot().setExpanded(true);
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(8, new Label("Phase 2: Abstract Syntax Tree (LALR(1))"), spacer, expandBtn, collapseBtn);
        bar.getStyleClass().add("card-header");
        bar.setAlignment(Pos.CENTER_LEFT);

        BorderPane pane = new BorderPane(astTreeView, bar, null, null, null);
        return new Tab("2. AST", pane);
    }

    private Tab buildSemanticTab() {
        semanticTabs = new TabPane();
        semanticTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        // Symbol Table
        symbolTableView = new TableView<>();
        symbolTableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        TableColumn<SymbolTable.Entry, String> sName = new TableColumn<>("Identifier");
        sName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        TableColumn<SymbolTable.Entry, String> sType = new TableColumn<>("Data Type");
        sType.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getType().toString()));
        TableColumn<SymbolTable.Entry, String> sKind = new TableColumn<>("Kind / Size");
        sKind.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getKindDisplay()));
        TableColumn<SymbolTable.Entry, Number> sLine = new TableColumn<>("Line");
        sLine.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getDeclLine()));
        symbolTableView.getColumns().addAll(sName, sType, sKind, sLine);

        // Function Table
        functionTableView = new TableView<>();
        functionTableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        TableColumn<FunctionTable.Entry, String> fName = new TableColumn<>("Function");
        fName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        TableColumn<FunctionTable.Entry, String> fParams = new TableColumn<>("Parameters");
        fParams.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSignature()));
        TableColumn<FunctionTable.Entry, String> fBody = new TableColumn<>("Body Expression");
        fBody.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getBodySummary()));
        TableColumn<FunctionTable.Entry, Number> fLine = new TableColumn<>("Line");
        fLine.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getDeclLine()));
        functionTableView.getColumns().addAll(fName, fParams, fBody, fLine);

        // Limit Table
        limitTableView = new TableView<>();
        limitTableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        TableColumn<LimitTable.Entry, String> lName = new TableColumn<>("Target");
        lName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTargetName()));
        TableColumn<LimitTable.Entry, String> lVal = new TableColumn<>("Max Value");
        lVal.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRawLexeme()));
        TableColumn<LimitTable.Entry, String> lKind = new TableColumn<>("Kind");
        lKind.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isArray() ? "array" : "scalar"));
        TableColumn<LimitTable.Entry, Number> lLine = new TableColumn<>("Line");
        lLine.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getDeclLine()));
        limitTableView.getColumns().addAll(lName, lVal, lKind, lLine);

        // Semantic Errors sub-tab
        semanticErrorTable = createErrorTable();

        semanticTabs.getTabs().addAll(
                new Tab("Symbol Table", symbolTableView),
                new Tab("Function Table", functionTableView),
                new Tab("Limit Table", limitTableView),
                new Tab("Semantic Errors", semanticErrorTable)
        );

        HBox bar = new HBox(new Label("Phase 3: Three HashMap Semantic Tables & Rule Checks"));
        bar.getStyleClass().add("card-header");
        BorderPane pane = new BorderPane(semanticTabs, bar, null, null, null);
        return new Tab("3. Semantic", pane);
    }

    private Tab buildTacOptTab() {
        rawTacArea = new TextArea();
        rawTacArea.setEditable(false);
        rawTacArea.getStyleClass().add("output-code");

        optTacArea = new TextArea();
        optTacArea.setEditable(false);
        optTacArea.getStyleClass().add("output-code");

        VBox rawBox = new VBox(new Label("  Phase 4 — Raw TAC (Before Optimization)"), rawTacArea);
        rawBox.setStyle("-fx-background-color: #E8EEF5; -fx-padding: 6 0 0 0;");
        ((Label) rawBox.getChildren().get(0)).getStyleClass().add("card-title");
        VBox.setVgrow(rawTacArea, Priority.ALWAYS);

        VBox optBox = new VBox(new Label("  Phase 5 — Optimized TAC (After Optimization)"), optTacArea);
        optBox.setStyle("-fx-background-color: #E3F7EF; -fx-padding: 6 0 0 0;");
        ((Label) optBox.getChildren().get(0)).getStyleClass().add("card-title");
        VBox.setVgrow(optTacArea, Priority.ALWAYS);

        SplitPane sideBySide = new SplitPane(rawBox, optBox);
        sideBySide.setDividerPositions(0.5);

        optLogTable = new TableView<>();
        optLogTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        TableColumn<OptimizationStep, String> pCol = new TableColumn<>("Optimization Pass");
        pCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPassName()));
        TableColumn<OptimizationStep, String> bCol = new TableColumn<>("Before");
        bCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getBefore()));
        TableColumn<OptimizationStep, String> aCol = new TableColumn<>("After");
        aCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAfter()));
        TableColumn<OptimizationStep, String> dCol = new TableColumn<>("Reason");
        dCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDescription()));
        optLogTable.getColumns().addAll(pCol, bCol, aCol, dCol);
        optLogTable.setPrefHeight(165);

        SplitPane verticalSplit = new SplitPane(sideBySide, optLogTable);
        verticalSplit.setOrientation(Orientation.VERTICAL);
        verticalSplit.setDividerPositions(0.72);

        tacStatsBadge = new Label("0 → 0 instructions");
        tacStatsBadge.getStyleClass().addAll("stat-badge", "stat-badge-green");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(8, new Label("Phases 4 & 5: TAC Comparison & Optimizer Log"), spacer, tacStatsBadge);
        bar.getStyleClass().add("card-header");
        bar.setAlignment(Pos.CENTER_LEFT);

        BorderPane pane = new BorderPane(verticalSplit, bar, null, null, null);
        return new Tab("4–5. TAC & Opt", pane);
    }

    private Tab buildAsmTab() {
        asmArea = new TextArea();
        asmArea.setEditable(false);
        asmArea.getStyleClass().add("output-code");

        asmStatsBadge = new Label("0 instructions");
        asmStatsBadge.getStyleClass().add("stat-badge");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(8, new Label("Phase 6: Register-Based Target Pseudo-Assembly"), spacer, asmStatsBadge);
        bar.getStyleClass().add("card-header");
        bar.setAlignment(Pos.CENTER_LEFT);

        BorderPane pane = new BorderPane(asmArea, bar, null, null, null);
        return new Tab("6. Target Asm", pane);
    }

    private Tab buildDiagnosticsTab() {
        diagnosticTable = createErrorTable();
        HBox bar = new HBox(new Label("Unified Diagnostics (Lexical, Syntax & Semantic)"));
        bar.getStyleClass().add("card-header");
        BorderPane pane = new BorderPane(diagnosticTable, bar, null, null, null);
        diagTab = new Tab("Diagnostics (0)", pane);
        return diagTab;
    }

    private TableView<CompilerError> createErrorTable() {
        TableView<CompilerError> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<CompilerError, String> phCol = new TableColumn<>("Phase");
        phCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhase()));
        phCol.setMaxWidth(110);

        TableColumn<CompilerError, Number> lCol = new TableColumn<>("Line");
        lCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getLine()));
        lCol.setMaxWidth(70);

        TableColumn<CompilerError, Number> cCol = new TableColumn<>("Col");
        cCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getColumn()));
        cCol.setMaxWidth(70);

        TableColumn<CompilerError, String> rCol = new TableColumn<>("Rule");
        rCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRule()));
        rCol.setMaxWidth(190);

        TableColumn<CompilerError, String> mCol = new TableColumn<>("Message");
        mCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMessage()));

        table.getColumns().addAll(phCol, lCol, cCol, rCol, mCol);
        table.setPlaceholder(new Label("No errors reported."));
        return table;
    }

    private HBox buildStatusBar() {
        statusLabel = new Label("Ready.");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        cursorLabel = new Label("Ln 1, Col 1");
        HBox bar = new HBox(12, statusLabel, spacer, cursorLabel);
        bar.getStyleClass().add("status-bar");
        return bar;
    }

    private void runCompile() {
        String source = editorArea.getText();
        lastResult = compiler.compile(source);

        // 1. Update pipeline pills
        for (int i = 0; i < 6; i++) {
            PhaseStatus ps = lastResult.getPhaseStatus(i);
            Label pill = phasePills[i];
            pill.setText(MizanCompiler.PHASE_NAMES[i] + ": " + ps.getLabel());
            pill.getStyleClass().removeAll("phase-pending", "phase-passed", "phase-failed", "phase-skipped");
            switch (ps) {
                case PASSED: pill.getStyleClass().add("phase-passed"); break;
                case FAILED: pill.getStyleClass().add("phase-failed"); break;
                case SKIPPED: pill.getStyleClass().add("phase-skipped"); break;
                default: pill.getStyleClass().add("phase-pending"); break;
            }
        }

        // 2. Populate Token Table
        ObservableList<TokenRecord> tokList = FXCollections.observableArrayList(lastResult.getTokens());
        tokenTable.setItems(tokList);
        tokenCountBadge.setText(tokList.size() + " tokens");

        // 3. Populate AST TreeView
        if (lastResult.getAst() != null) {
            TreeItem<String> rootItem = buildTreeItem(lastResult.getAst());
            setTreeExpanded(rootItem, true);
            astTreeView.setRoot(rootItem);
        } else {
            astTreeView.setRoot(new TreeItem<>("(no AST available)"));
        }

        // 4. Populate Semantic Tables
        symbolTableView.setItems(FXCollections.observableArrayList(lastResult.getSymbolTable().getAll()));
        functionTableView.setItems(FXCollections.observableArrayList(lastResult.getFunctionTable().getAll()));
        limitTableView.setItems(FXCollections.observableArrayList(lastResult.getLimitTable().getAll()));
        semanticErrorTable.setItems(FXCollections.observableArrayList(
                lastResult.getErrors().getErrorsByPhase("Semantic")));

        // 5. Populate TAC & Optimization side-by-side
        rawTacArea.setText(TACGenerator.formatList(lastResult.getRawTac()));
        optTacArea.setText(TACGenerator.formatList(lastResult.getOptimizedTac()));
        int rawCount = lastResult.getRawTac().size();
        int optCount = lastResult.getOptimizedTac().size();
        int saved = Math.max(0, rawCount - optCount);
        tacStatsBadge.setText(rawCount + " → " + optCount + " instructions (" + saved + " eliminated)");
        optLogTable.setItems(FXCollections.observableArrayList(lastResult.getOptimizationLog()));

        // 6. Populate Target Pseudo-Assembly
        asmArea.setText(TargetCodeGen.formatList(lastResult.getTargetAsm()));
        asmStatsBadge.setText(lastResult.getTargetAsm().size() + " instructions  •  Registers: "
                + (lastResult.getRegistersUsed().isEmpty() ? "none" : String.join(", ", lastResult.getRegistersUsed())));

        // 7. Populate Diagnostics
        ObservableList<CompilerError> allErrors = FXCollections.observableArrayList(lastResult.getErrors().getAll());
        diagnosticTable.setItems(allErrors);
        diagTab.setText("Diagnostics (" + allErrors.size() + ")");

        if (lastResult.isSuccess()) {
            statusLabel.setText("Compilation succeeded — all 6 phases passed ("
                    + rawCount + " TAC → " + optCount + " optimized → "
                    + lastResult.getTargetAsm().size() + " pseudo-assembly instructions).");
            statusLabel.setStyle("-fx-text-fill: #0F6E4E; -fx-font-weight: bold;");
            focusPhase(activePhaseIndex);
        } else {
            statusLabel.setText("Compilation halted with " + allErrors.size()
                    + " error(s). Downstream phases skipped.");
            statusLabel.setStyle("-fx-text-fill: #A61D24; -fx-font-weight: bold;");
            outputTabs.getSelectionModel().select(diagTab);
            for (int i = 0; i < 6; i++) {
                if (lastResult.getPhaseStatus(i) == PhaseStatus.FAILED) {
                    activePhaseIndex = i;
                    break;
                }
            }
            refreshPhasePillHighlight();
        }
        updateNavButtons();
    }

    private void focusPhase(int idx) {
        activePhaseIndex = Math.max(0, Math.min(5, idx));
        switch (activePhaseIndex) {
            case 0: outputTabs.getSelectionModel().select(0); break;
            case 1: outputTabs.getSelectionModel().select(1); break;
            case 2:
                outputTabs.getSelectionModel().select(2);
                if (lastResult != null && lastResult.getErrors().hasErrorsInPhase("Semantic")) {
                    semanticTabs.getSelectionModel().select(3);
                } else {
                    semanticTabs.getSelectionModel().select(0);
                }
                break;
            case 3:
            case 4:
                outputTabs.getSelectionModel().select(3);
                break;
            case 5:
                outputTabs.getSelectionModel().select(4);
                break;
        }
        refreshPhasePillHighlight();
        updateNavButtons();
    }

    private void stepPhase(int delta) {
        int next = activePhaseIndex + delta;
        if (lastResult != null) {
            while (next >= 0 && next < 6 && lastResult.getPhaseStatus(next) == PhaseStatus.SKIPPED) {
                next += delta;
            }
        }
        if (next >= 0 && next < 6) {
            focusPhase(next);
        }
    }

    private void refreshPhasePillHighlight() {
        for (int i = 0; i < 6; i++) {
            phasePills[i].getStyleClass().remove("phase-active");
            if (i == activePhaseIndex) {
                phasePills[i].getStyleClass().add("phase-active");
            }
        }
    }

    private void updateNavButtons() {
        prevPhaseBtn.setDisable(activePhaseIndex <= 0);
        boolean canGoNext = false;
        for (int i = activePhaseIndex + 1; i < 6; i++) {
            if (lastResult == null || lastResult.getPhaseStatus(i) != PhaseStatus.SKIPPED) {
                canGoNext = true;
                break;
            }
        }
        nextPhaseBtn.setDisable(!canGoNext);
    }

    private TreeItem<String> buildTreeItem(ASTNode node) {
        TreeItem<String> item = new TreeItem<>(node.getLabel());
        for (ASTNode child : node.getChildren()) {
            item.getChildren().add(buildTreeItem(child));
        }
        return item;
    }

    private void setTreeExpanded(TreeItem<?> item, boolean expanded) {
        if (item == null) return;
        item.setExpanded(expanded);
        for (TreeItem<?> child : item.getChildren()) {
            setTreeExpanded(child, expanded);
        }
    }

    private void updateLineNumbers() {
        String text = editorArea.getText();
        int lines = text.isEmpty() ? 1 : text.split("\n", -1).length;
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= lines; i++) {
            sb.append(i).append('\n');
        }
        gutterArea.setText(sb.toString());
    }

    private void updateCursorLabel() {
        int caret = editorArea.getCaretPosition();
        String upToCaret = editorArea.getText().substring(0, Math.min(caret, editorArea.getText().length()));
        int line = 1;
        int lastNewline = -1;
        for (int i = 0; i < upToCaret.length(); i++) {
            if (upToCaret.charAt(i) == '\n') {
                line++;
                lastNewline = i;
            }
        }
        int col = caret - lastNewline;
        cursorLabel.setText("Ln " + line + ", Col " + col);
    }

    private void updateHighlightPreview() {
        highlightFlow.getChildren().clear();
        String src = editorArea.getText();
        Matcher m = HIGHLIGHT_PATTERN.matcher(src);
        int lastEnd = 0;
        Font mono = Font.font("Consolas", 13.5);
        Font monoBold = Font.font("Consolas", FontWeight.BOLD, 13.5);

        while (m.find()) {
            if (m.start() > lastEnd) {
                Text plain = new Text(src.substring(lastEnd, m.start()));
                plain.setFont(mono);
                plain.setFill(Color.web("#1A2433"));
                highlightFlow.getChildren().add(plain);
            }
            String token = m.group();
            Text t = new Text(token);
            t.setFont(mono);
            if (m.group("COMMENT") != null) {
                t.setFill(Color.web("#6A7A8C"));
            } else if (m.group("BADPERCENT") != null) {
                t.setFill(Color.web("#C62828"));
                t.setUnderline(true);
            } else if (m.group("PERCENT") != null) {
                t.setFill(Color.web("#0E7C66"));
                t.setFont(monoBold);
            } else if (m.group("NUMBER") != null) {
                t.setFill(Color.web("#B45309"));
            } else if (m.group("WORD") != null) {
                if (KEYWORDS.contains(token)) {
                    t.setFill(Color.web("#1D4ED8"));
                    t.setFont(monoBold);
                } else {
                    t.setFill(Color.web("#1A2433"));
                }
            } else if (m.group("OP") != null) {
                t.setFill(Color.web("#7C3AED"));
            } else {
                t.setFill(Color.web("#475569"));
            }
            highlightFlow.getChildren().add(t);
            lastEnd = m.end();
        }
        if (lastEnd < src.length()) {
            Text tail = new Text(src.substring(lastEnd));
            tail.setFont(mono);
            tail.setFill(Color.web("#1A2433"));
            highlightFlow.getChildren().add(tail);
        }
    }

    private void openFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Open Mizan Source File");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Mizan Files (*.mizan)", "*.mizan"));
        File f = chooser.showOpenDialog(primaryStage);
        if (f != null) {
            try {
                editorArea.setText(Files.readString(f.toPath(), StandardCharsets.UTF_8));
                currentFile = f;
                previewToggle.setSelected(false);
                updateLineNumbers();
                updateHighlightPreview();
                runCompile();
            } catch (IOException ex) {
                showAlert("Open Failed", "Could not open file: " + ex.getMessage());
            }
        }
    }

    private void saveFile() {
        File target = currentFile;
        if (target == null) {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Save Mizan Source File");
            chooser.setInitialFileName("budget.mizan");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Mizan Files (*.mizan)", "*.mizan"));
            target = chooser.showSaveDialog(primaryStage);
        }
        if (target != null) {
            try {
                Files.writeString(target.toPath(), editorArea.getText(), StandardCharsets.UTF_8);
                currentFile = target;
                statusLabel.setText("Saved " + target.getName());
            } catch (IOException ex) {
                showAlert("Save Failed", "Could not save file: " + ex.getMessage());
            }
        }
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}
