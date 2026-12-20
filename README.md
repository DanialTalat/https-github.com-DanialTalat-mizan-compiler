# Mizan — Interactive 6-Phase Compiler for a Personal Budgeting DSL

**COMSATS University Islamabad — Abbottabad Campus**  
**Department of Computer Science**  
**Course:** CSC441 – Compiler Construction (Laboratory)  
**Submitted by:** Danial Talat (`FA23-BCS-014`)  
**Submitted to:** Ms. Kainat Khalid  

---

## Overview

**Mizan** is a complete, interactive 6-phase visual compiler for a personal budgeting domain-specific language (DSL). It implements all six canonical compiler phases in a clean, decoupled architecture inside a JavaFX desktop workspace and a headless CLI runner:

1. **Phase 1 — Lexical Analysis (JFlex):** Recognizes keywords (`int`, `float`, `func`, `limit`, `warn`, `total`), identifiers, integer/decimal literals, percent literals (`15%` → `0.15`), operators, delimiters, `//` comments, malformed percent literals (`15 %`), and illegal characters.
2. **Phase 2 — Syntax Analysis (CUP LALR(1)):** Validates the full context-free grammar with **0 shift/reduce and 0 reduce/reduce conflicts**, builds an AST, and performs semicolon-based error recovery (`error SEMICOLON`).
3. **Phase 3 — Semantic Analysis (Three HashMaps):** Populates `SymbolTable`, `FunctionTable`, and `LimitTable`; enforces duplicate/undeclared checks, variable/function clashes, type compatibility (`float` → `int` rejected), constant division by zero (including constant expressions), function ordering (no recursion), parameter-only scope, array size (`1..1000`), compile-time bounds (`0..size-1`), initializer length matching, bare-array rejection, and limit-before-warn ordering.
4. **Phase 4 — Intermediate Code Generation (TAC):** Emits Three-Address Code with sequential temporaries (`t1, t2, ...`), labels (`L1, L2, ...`), inline function expansion (arguments evaluated once left-to-right), `total(array)` summation, and conditional `warn` jumps.
5. **Phase 5 — Intermediate Code Optimization:** Multi-pass fixed-point optimizer performing constant folding, algebraic simplification (`x + 0`, `x - 0`, `x * 1`, `x / 1`, `x * 0`), redundant store elimination, copy propagation / temp folding, and dead temporary removal.
6. **Phase 6 — Target Code Generation:** Lowers optimized TAC into clean, register-based pseudo-assembly (`MOV`, `LOAD`, `STORE`, `ALLOC`, `ADD`, `SUB`, `MUL`, `DIV`, `CMPGT`, `JFALSE`, `CALL_WARN`) with virtual registers (`R1, R2, R3, ...`).

---

## Quick Start (Windows — Zero Extra Setup Required)

All required JARs (JFlex 1.9.1, Java CUP 11b, JavaFX 21.0.5 Windows) are bundled in `lib/`.

### 1. Build (JFlex + CUP + javac)
```bat
build.bat
```

### 2. Launch the Interactive Web Workspace *(NEW — works 100% offline!)*
```bat
run-web.bat
```
Opens `http://localhost:8080` powered directly by the real 6-phase Java compiler via JDK's built-in `HttpServer` (zero extra dependencies!). Features:
- Live syntax-highlighted editor with line numbers, red error-line highlighting, Open/Save `.mizan`, and Light/Dark theme toggle
- Searchable & filterable Token Table with token-type distribution chips
- Interactive **AST Expandable Tree** **and** zoomable **SVG Node-Link Graph**
- Semantic Tables (`SymbolTable`, `FunctionTable`, `LimitTable`)
- Side-by-side **Raw vs. Optimized TAC diff**, Reduction % KPI cards, and Transformation Log
- Syntax-colored Target Pseudo-Assembly with opcode frequency bar & `.asm` download
- **Live Budget & Limit Warning Preview** with visual bar chart
- **Export Full Compiler Report** (printable HTML report of all 6 phases)
- Clickable Diagnostics rows that jump straight to the offending line in the editor

### 3. Launch the Interactive JavaFX Desktop Workspace
```bat
run.bat
```

### 4. Run the Headless CLI
```bat
run-cli.bat samples\monthly_budget.mizan --all
run-cli.bat samples\monthly_budget.mizan --tokens
run-cli.bat samples\monthly_budget.mizan --ast
run-cli.bat samples\monthly_budget.mizan --tables
run-cli.bat samples\monthly_budget.mizan --tac --opt
run-cli.bat samples\monthly_budget.mizan --asm
```

### 5. Run the Automated Test Suite (T1–T9 + Figure 1 + Web/Simulator)
```bat
run-tests.bat
```

### Optional: Maven
```bash
mvn javafx:run
```

---

## Sample Mizan Program

```text
// Monthly budget written in Mizan
func remainder(inc, exp) = inc - exp;

float income = 80000;
float rent = 25000;
float food = 12000;
float tax = income * 15%;
float groceries[3] = {4000, 4500, 5200};
groceries[0] = 4100;
float groceryTotal = total(groceries);
float expenses = rent + food + groceryTotal;
float savings = remainder(income, expenses);
limit food = 10000;
warn food;
```

---

## Project Structure

```text
mizan/
├── build.bat / run.bat / run-cli.bat / run-tests.bat
├── build.sh / run.sh
├── pom.xml
├── lib/                               # Bundled JFlex, CUP, JavaFX 21 JARs
├── samples/                           # Figure 1 + T1-T9 .mizan test programs
└── src/
    ├── main/java/mizan/
    │   ├── lexer/Mizan.flex           # Phase 1: JFlex specification
    │   ├── parser/Mizan.cup           # Phase 2: CUP LALR(1) grammar
    │   ├── ast/                       # AST node hierarchy
    │   ├── semantic/                  # Phase 3: Symbol, Function, Limit tables & analyzer
    │   ├── tac/TACGenerator.java      # Phase 4: Three-Address Code generator
    │   ├── opt/TACOptimizer.java      # Phase 5: Multi-pass optimizer
    │   ├── codegen/TargetCodeGen.java # Phase 6: Pseudo-assembly emitter
    │   ├── diagnostics/ErrorList.java # Unified error collector
    │   ├── compiler/MizanCompiler.java# Decoupled 6-phase pipeline driver
    │   ├── cli/MizanCLI.java          # Headless CLI runner
    │   └── ui/MizanApp.java           # JavaFX visual workspace
    └── test/java/mizan/
        └── MizanTestRunner.java       # Automated T1-T9 + Figure 1 test suite
```
