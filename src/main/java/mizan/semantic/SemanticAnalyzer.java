package mizan.semantic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mizan.ast.*;
import mizan.diagnostics.ErrorList;

/**
 * Phase 3: Semantic Analyzer.
 * Populates SymbolTable, FunctionTable, and LimitTable while enforcing all
 * Mizan declaration, scope, type, array-bounds, function, division-by-zero,
 * and limit/warning rules.
 */
public class SemanticAnalyzer {
    public static final int MIN_ARRAY_SIZE = 1;
    public static final int MAX_ARRAY_SIZE = 1000;

    private final SymbolTable symbolTable = new SymbolTable();
    private final FunctionTable functionTable = new FunctionTable();
    private final LimitTable limitTable = new LimitTable();
    private final ErrorList errors;

    public SemanticAnalyzer(ErrorList errors) {
        this.errors = errors;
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

    public void analyze(ProgramNode program) {
        if (program == null) {
            return;
        }
        for (StmtNode stmt : program.getStatements()) {
            if (stmt instanceof VarDeclNode) {
                checkVarDecl((VarDeclNode) stmt);
            } else if (stmt instanceof ArrayNode) {
                checkArrayDecl((ArrayNode) stmt);
            } else if (stmt instanceof ArrayAssignNode) {
                checkArrayAssign((ArrayAssignNode) stmt);
            } else if (stmt instanceof FuncDefNode) {
                checkFuncDef((FuncDefNode) stmt);
            } else if (stmt instanceof LimitNode) {
                checkLimit((LimitNode) stmt);
            } else if (stmt instanceof WarnNode) {
                checkWarn((WarnNode) stmt);
            }
        }
    }

    private void checkVarDecl(VarDeclNode node) {
        String name = node.getName();
        if (symbolTable.contains(name)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "DUPLICATE_DECL",
                    "Variable '" + name + "' is already declared on line " + symbolTable.get(name).getDeclLine());
        } else if (functionTable.contains(name)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "NAME_CLASH",
                    "Variable '" + name + "' clashes with function declared on line " + functionTable.get(name).getDeclLine());
        }

        DataType exprType = checkExpr(node.getInitializer(), null);
        if (exprType != null && !DataType.isAssignable(node.getType(), exprType)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "TYPE_MISMATCH",
                    "Cannot assign expression of type '" + exprType + "' to '" + node.getType()
                            + "' variable '" + name + "'");
        }

        if (!symbolTable.contains(name) && !functionTable.contains(name)) {
            symbolTable.putScalar(name, node.getType(), node.getLine());
        }
    }

    private void checkArrayDecl(ArrayNode node) {
        String name = node.getName();
        if (symbolTable.contains(name)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "DUPLICATE_DECL",
                    "Array '" + name + "' is already declared on line " + symbolTable.get(name).getDeclLine());
        } else if (functionTable.contains(name)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "NAME_CLASH",
                    "Array '" + name + "' clashes with function declared on line " + functionTable.get(name).getDeclLine());
        }

        boolean validSize = true;
        int size = -1;
        if (!node.isIntegerSize()) {
            errors.addSemantic(node.getSizeLiteral().getLine(), node.getSizeLiteral().getColumn(),
                    "ARRAY_SIZE_TYPE",
                    "Array size for '" + name + "' must be an integer constant, got '"
                            + node.getSizeLiteral().getRawLexeme() + "'");
            validSize = false;
        } else {
            size = node.getSizeAsInt();
            if (size < MIN_ARRAY_SIZE || size > MAX_ARRAY_SIZE) {
                errors.addSemantic(node.getSizeLiteral().getLine(), node.getSizeLiteral().getColumn(),
                        "ARRAY_SIZE_RANGE",
                        "Array size for '" + name + "' must be between " + MIN_ARRAY_SIZE
                                + " and " + MAX_ARRAY_SIZE + ", got " + size);
                validSize = false;
            }
        }

        if (node.hasInitializer()) {
            List<ExprNode> inits = node.getInitializers();
            if (validSize && inits.size() != size) {
                errors.addSemantic(node.getLine(), node.getColumn(), "ARRAY_INIT_LENGTH",
                        "Initializer for array '" + name + "[" + size + "]' has " + inits.size()
                                + " elements, expected " + size);
            }
            for (int i = 0; i < inits.size(); i++) {
                ExprNode initExpr = inits.get(i);
                DataType elemType = checkExpr(initExpr, null);
                if (elemType != null && !DataType.isAssignable(node.getElementType(), elemType)) {
                    errors.addSemantic(initExpr.getLine(), initExpr.getColumn(), "TYPE_MISMATCH",
                            "Cannot initialize '" + node.getElementType() + "' array '" + name
                                    + "' element [" + i + "] with type '" + elemType + "'");
                }
            }
        }

        if (!symbolTable.contains(name) && !functionTable.contains(name)) {
            symbolTable.putArray(name, node.getElementType(), Math.max(size, 0), node.getLine());
        }
    }

    private void checkArrayAssign(ArrayAssignNode node) {
        String name = node.getArrayName();
        SymbolTable.Entry entry = symbolTable.get(name);

        if (entry == null) {
            if (functionTable.contains(name)) {
                errors.addSemantic(node.getLine(), node.getColumn(), "INVALID_ARRAY_ACCESS",
                        "'" + name + "' is a function, not an array");
            } else {
                errors.addSemantic(node.getLine(), node.getColumn(), "UNDECLARED_VAR",
                        "Undeclared array '" + name + "'");
            }
            checkExpr(node.getValue(), null);
            return;
        }

        if (!entry.isArray()) {
            errors.addSemantic(node.getLine(), node.getColumn(), "NOT_AN_ARRAY",
                    "Scalar variable '" + name + "' cannot be indexed as an array");
        } else if (!node.isIntegerIndex()) {
            errors.addSemantic(node.getIndexLiteral().getLine(), node.getIndexLiteral().getColumn(),
                    "ARRAY_INDEX_TYPE",
                    "Array index for '" + name + "' must be an integer constant, got '"
                            + node.getIndexLiteral().getRawLexeme() + "'");
        } else {
            int idx = node.getIndexAsInt();
            if (idx < 0 || idx >= entry.getSize()) {
                errors.addSemantic(node.getIndexLiteral().getLine(), node.getIndexLiteral().getColumn(),
                        "ARRAY_BOUNDS",
                        "Index " + idx + " out of bounds for array '" + name
                                + "' of size " + entry.getSize() + " (valid: 0.." + (entry.getSize() - 1) + ")");
            }
        }

        DataType valueType = checkExpr(node.getValue(), null);
        if (entry.isArray() && valueType != null && !DataType.isAssignable(entry.getType(), valueType)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "TYPE_MISMATCH",
                    "Cannot assign expression of type '" + valueType + "' to '"
                            + entry.getType() + "' array element '" + name + "["
                            + node.getIndexLiteral().getRawLexeme() + "]'");
        }
    }

    private void checkFuncDef(FuncDefNode node) {
        String name = node.getName();
        if (functionTable.contains(name)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "DUPLICATE_FUNC",
                    "Function '" + name + "' is already declared on line " + functionTable.get(name).getDeclLine());
        } else if (symbolTable.contains(name)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "NAME_CLASH",
                    "Function '" + name + "' clashes with variable/array declared on line "
                            + symbolTable.get(name).getDeclLine());
        }

        // Check unique parameter names
        Set<String> params = new HashSet<>();
        for (String param : node.getParameters()) {
            if (!params.add(param)) {
                errors.addSemantic(node.getLine(), node.getColumn(), "DUPLICATE_PARAM",
                        "Duplicate parameter '" + param + "' in function '" + name + "'");
            }
        }

        // Validate body using ONLY parameters, constants, and EARLIER functions (before registering this one!)
        checkExpr(node.getBody(), params);

        if (!functionTable.contains(name) && !symbolTable.contains(name)) {
            functionTable.put(name, node.getParameters(), node.getBody(), node.getLine());
        }
    }

    private void checkLimit(LimitNode node) {
        String name = node.getTargetName();
        SymbolTable.Entry entry = symbolTable.get(name);
        if (entry == null) {
            errors.addSemantic(node.getLine(), node.getColumn(), "UNDECLARED_VAR",
                    "Cannot set limit on undeclared variable or array '" + name + "'");
            return;
        }
        if (limitTable.contains(name)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "DUPLICATE_LIMIT",
                    "Limit for '" + name + "' is already defined on line " + limitTable.get(name).getDeclLine());
            return;
        }
        limitTable.put(name, node.getMaxValue().getValue(), node.getMaxValue().getRawLexeme(),
                entry.isArray(), node.getLine());
    }

    private void checkWarn(WarnNode node) {
        String name = node.getTargetName();
        if (!symbolTable.contains(name)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "UNDECLARED_VAR",
                    "Cannot warn on undeclared variable or array '" + name + "'");
            return;
        }
        if (!limitTable.contains(name)) {
            errors.addSemantic(node.getLine(), node.getColumn(), "MISSING_LIMIT",
                    "Statement 'warn " + name + ";' requires a prior 'limit " + name + " = value;' declaration");
        }
    }

    /**
     * Checks an expression. If {@code funcParams} is non-null, we are inside a
     * function definition body where only parameters, constants, and earlier
     * functions are in scope.
     */
    private DataType checkExpr(ExprNode expr, Set<String> funcParams) {
        if (expr == null) {
            return null;
        }

        if (expr instanceof NumberLiteralNode) {
            return expr.getResolvedType();
        }

        if (expr instanceof PercentLiteralNode) {
            return DataType.FLOAT;
        }

        if (expr instanceof VarRefNode) {
            VarRefNode ref = (VarRefNode) expr;
            String name = ref.getName();

            if (funcParams != null) {
                if (funcParams.contains(name)) {
                    // Polymorphic parameter; default to INT for body check unless combined with float
                    ref.setResolvedType(DataType.INT);
                    return DataType.INT;
                }
                if (symbolTable.contains(name)) {
                    errors.addSemantic(ref.getLine(), ref.getColumn(), "FUNC_SCOPE_GLOBAL",
                            "Function body cannot reference global variable/array '" + name
                                    + "'; use a parameter instead");
                } else {
                    errors.addSemantic(ref.getLine(), ref.getColumn(), "UNDECLARED_PARAM",
                            "Identifier '" + name + "' is not a parameter of this function");
                }
                return null;
            }

            SymbolTable.Entry entry = symbolTable.get(name);
            if (entry == null) {
                if (functionTable.contains(name)) {
                    errors.addSemantic(ref.getLine(), ref.getColumn(), "FUNC_AS_VAR",
                            "Function '" + name + "' must be called with parentheses");
                } else {
                    errors.addSemantic(ref.getLine(), ref.getColumn(), "UNDECLARED_VAR",
                            "Undeclared variable '" + name + "'");
                }
                return null;
            }
            if (entry.isArray()) {
                errors.addSemantic(ref.getLine(), ref.getColumn(), "BARE_ARRAY_USE",
                        "Bare array '" + name + "' cannot be used outside total(" + name + ") or indexing");
                return null;
            }
            ref.setResolvedType(entry.getType());
            return entry.getType();
        }

        if (expr instanceof ArrayAccessNode) {
            ArrayAccessNode acc = (ArrayAccessNode) expr;
            if (funcParams != null) {
                errors.addSemantic(acc.getLine(), acc.getColumn(), "FUNC_SCOPE_ARRAY",
                        "Function body cannot access global array '" + acc.getArrayName() + "'");
                return null;
            }
            SymbolTable.Entry entry = symbolTable.get(acc.getArrayName());
            if (entry == null) {
                errors.addSemantic(acc.getLine(), acc.getColumn(), "UNDECLARED_VAR",
                        "Undeclared array '" + acc.getArrayName() + "'");
                return null;
            }
            if (!entry.isArray()) {
                errors.addSemantic(acc.getLine(), acc.getColumn(), "NOT_AN_ARRAY",
                        "Scalar variable '" + acc.getArrayName() + "' cannot be indexed");
                return null;
            }
            if (!acc.isIntegerIndex()) {
                errors.addSemantic(acc.getIndexLiteral().getLine(), acc.getIndexLiteral().getColumn(),
                        "ARRAY_INDEX_TYPE",
                        "Array index for '" + acc.getArrayName() + "' must be an integer constant");
            } else {
                int idx = acc.getIndexAsInt();
                if (idx < 0 || idx >= entry.getSize()) {
                    errors.addSemantic(acc.getIndexLiteral().getLine(), acc.getIndexLiteral().getColumn(),
                            "ARRAY_BOUNDS",
                            "Index " + idx + " out of bounds for array '" + acc.getArrayName()
                                    + "' of size " + entry.getSize() + " (valid: 0.." + (entry.getSize() - 1) + ")");
                }
            }
            acc.setResolvedType(entry.getType());
            return entry.getType();
        }

        if (expr instanceof TotalCallNode) {
            TotalCallNode total = (TotalCallNode) expr;
            if (funcParams != null) {
                errors.addSemantic(total.getLine(), total.getColumn(), "FUNC_SCOPE_ARRAY",
                        "Function body cannot call total() on global array '" + total.getArrayName() + "'");
                return null;
            }
            SymbolTable.Entry entry = symbolTable.get(total.getArrayName());
            if (entry == null) {
                errors.addSemantic(total.getLine(), total.getColumn(), "UNDECLARED_VAR",
                        "Undeclared array '" + total.getArrayName() + "' in total()");
                return null;
            }
            if (!entry.isArray()) {
                errors.addSemantic(total.getLine(), total.getColumn(), "TOTAL_NOT_ARRAY",
                        "total() requires a declared array, but '" + total.getArrayName() + "' is a scalar");
                return null;
            }
            total.setResolvedType(entry.getType());
            return entry.getType();
        }

        if (expr instanceof FuncCallNode) {
            FuncCallNode call = (FuncCallNode) expr;
            FunctionTable.Entry fn = functionTable.get(call.getFunctionName());
            List<DataType> argTypes = new ArrayList<>();
            boolean allArgsValid = true;
            for (ExprNode arg : call.getArguments()) {
                DataType argType = checkExpr(arg, funcParams);
                if (argType == null) {
                    allArgsValid = false;
                }
                argTypes.add(argType == null ? DataType.INT : argType);
            }

            if (fn == null) {
                if (funcParams != null) {
                    errors.addSemantic(call.getLine(), call.getColumn(), "FUNC_ORDER_OR_RECURSION",
                            "Function '" + call.getFunctionName() + "' is not defined earlier (recursion is disallowed)");
                } else if (symbolTable.contains(call.getFunctionName())) {
                    errors.addSemantic(call.getLine(), call.getColumn(), "VAR_AS_FUNC",
                            "'" + call.getFunctionName() + "' is a variable/array, not a function");
                } else {
                    errors.addSemantic(call.getLine(), call.getColumn(), "UNDECLARED_FUNC",
                            "Function '" + call.getFunctionName() + "' is not declared before use");
                }
                return null;
            }

            if (call.getArguments().size() != fn.getParameters().size()) {
                errors.addSemantic(call.getLine(), call.getColumn(), "ARG_COUNT_MISMATCH",
                        "Function '" + fn.getName() + "' expects " + fn.getParameters().size()
                                + " argument(s), got " + call.getArguments().size());
                return null;
            }

            if (!allArgsValid) {
                return null;
            }

            Map<String, DataType> paramTypeMap = new HashMap<>();
            for (int i = 0; i < fn.getParameters().size(); i++) {
                paramTypeMap.put(fn.getParameters().get(i), argTypes.get(i));
            }
            DataType returnType = inferFuncReturnType(fn.getBody(), paramTypeMap);
            call.setResolvedType(returnType);
            return returnType;
        }

        if (expr instanceof BinaryExprNode) {
            BinaryExprNode bin = (BinaryExprNode) expr;
            DataType leftType = checkExpr(bin.getLeft(), funcParams);
            DataType rightType = checkExpr(bin.getRight(), funcParams);

            if ("/".equals(bin.getOperator())) {
                Double constDivisor = evaluateConstant(bin.getRight());
                if (constDivisor != null && Math.abs(constDivisor) == 0.0) {
                    errors.addSemantic(bin.getRight().getLine(), bin.getRight().getColumn(), "DIV_BY_ZERO",
                            "Constant division by zero detected");
                }
            }

            if (leftType != null && rightType != null) {
                DataType result = DataType.promote(leftType, rightType);
                bin.setResolvedType(result);
                return result;
            }
            return null;
        }

        return null;
    }

    private DataType inferFuncReturnType(ExprNode expr, Map<String, DataType> paramTypes) {
        if (expr instanceof NumberLiteralNode) {
            return ((NumberLiteralNode) expr).isFloat() ? DataType.FLOAT : DataType.INT;
        }
        if (expr instanceof PercentLiteralNode) {
            return DataType.FLOAT;
        }
        if (expr instanceof VarRefNode) {
            return paramTypes.getOrDefault(((VarRefNode) expr).getName(), DataType.INT);
        }
        if (expr instanceof BinaryExprNode) {
            BinaryExprNode bin = (BinaryExprNode) expr;
            return DataType.promote(
                    inferFuncReturnType(bin.getLeft(), paramTypes),
                    inferFuncReturnType(bin.getRight(), paramTypes));
        }
        if (expr instanceof FuncCallNode) {
            FuncCallNode call = (FuncCallNode) expr;
            FunctionTable.Entry fn = functionTable.get(call.getFunctionName());
            if (fn == null || call.getArguments().size() != fn.getParameters().size()) {
                return DataType.INT;
            }
            Map<String, DataType> innerMap = new HashMap<>();
            for (int i = 0; i < fn.getParameters().size(); i++) {
                innerMap.put(fn.getParameters().get(i), inferFuncReturnType(call.getArguments().get(i), paramTypes));
            }
            return inferFuncReturnType(fn.getBody(), innerMap);
        }
        return DataType.INT;
    }

    private Double evaluateConstant(ExprNode expr) {
        if (expr instanceof NumberLiteralNode) {
            return ((NumberLiteralNode) expr).getValue();
        }
        if (expr instanceof PercentLiteralNode) {
            return ((PercentLiteralNode) expr).getDecimalValue();
        }
        if (expr instanceof BinaryExprNode) {
            BinaryExprNode bin = (BinaryExprNode) expr;
            Double l = evaluateConstant(bin.getLeft());
            Double r = evaluateConstant(bin.getRight());
            if (l == null || r == null) {
                return null;
            }
            switch (bin.getOperator()) {
                case "+": return l + r;
                case "-": return l - r;
                case "*": return l * r;
                case "/": return Math.abs(r) == 0.0 ? null : l / r;
                default: return null;
            }
        }
        return null;
    }
}
