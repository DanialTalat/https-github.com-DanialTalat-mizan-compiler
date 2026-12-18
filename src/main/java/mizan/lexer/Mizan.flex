package mizan.lexer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java_cup.runtime.Symbol;
import mizan.diagnostics.ErrorList;
import mizan.parser.sym;

%%

%class MizanLexer
%public
%unicode
%cup
%line
%column
%function next_token

%{
    private ErrorList errorList = new ErrorList();
    private final List<TokenRecord> tokens = new ArrayList<>();
    private int tokenCounter = 1;

    public void setErrorList(ErrorList errorList) {
        this.errorList = errorList;
    }

    public List<TokenRecord> getTokens() {
        return Collections.unmodifiableList(tokens);
    }

    private Symbol emit(int symId, String typeName, Object value, String displayValue) {
        int line = yyline + 1;
        int col = yycolumn + 1;
        tokens.add(new TokenRecord(tokenCounter++, yytext(), typeName, line, col, displayValue));
        return new Symbol(symId, line, col, value);
    }

    private Symbol emit(int symId, String typeName) {
        return emit(symId, typeName, yytext(), "");
    }

    private String formatPercent(String raw) {
        try {
            String stripped = raw.substring(0, raw.length() - 1);
            java.math.BigDecimal bd = new java.math.BigDecimal(stripped)
                    .divide(java.math.BigDecimal.valueOf(100))
                    .stripTrailingZeros();
            String plain = bd.toPlainString();
            return plain.contains(".") ? plain : plain + ".0";
        } catch (Exception ex) {
            return raw;
        }
    }
%}

LineTerminator = \r|\n|\r\n
WhiteSpace     = {LineTerminator} | [ \t\f]
Comment        = "//"[^\r\n]*

Digits         = [0-9]+
Decimal        = [0-9]+\.[0-9]+
Percent        = [0-9]+(\.[0-9]+)?%
BadPercent     = [0-9]+(\.[0-9]+)?[ \t]+%
Identifier     = [A-Za-z_][A-Za-z0-9_]*

%%

/* Whitespace and single-line comments */
{WhiteSpace}    { /* skip */ }
{Comment}       { /* skip */ }

/* Reserved keywords (placed before Identifier rule so keywords win on equal length) */
"int"           { return emit(sym.INT, "INT"); }
"float"         { return emit(sym.FLOAT, "FLOAT"); }
"func"          { return emit(sym.FUNC, "FUNC"); }
"limit"         { return emit(sym.LIMIT, "LIMIT"); }
"warn"          { return emit(sym.WARN, "WARN"); }
"total"         { return emit(sym.TOTAL, "TOTAL"); }

/* Malformed percent literal (e.g., "15 %") -> report lexical error and skip */
{BadPercent}    {
                    int line = yyline + 1;
                    int col = yycolumn + 1;
                    errorList.addLexical(line, col, "PERCENT_LIT_FORMAT",
                            "Malformed percent literal '" + yytext() + "' (no space allowed before '%')");
                }

/* Valid percent literal (e.g., 15% -> 0.15 float) */
{Percent}       { return emit(sym.PERCENT_LIT, "PERCENT_LIT", yytext(), "-> " + formatPercent(yytext()) + " (float)"); }

/* Numeric literals */
{Decimal}       { return emit(sym.NUMBER, "NUMBER", yytext(), "float"); }
{Digits}        { return emit(sym.NUMBER, "NUMBER", yytext(), "int"); }

/* Identifiers (case-sensitive) */
{Identifier}    { return emit(sym.ID, "ID", yytext(), ""); }

/* Arithmetic & assignment operators */
"+"             { return emit(sym.PLUS, "PLUS"); }
"-"             { return emit(sym.MINUS, "MINUS"); }
"*"             { return emit(sym.MULT, "MULT"); }
"/"             { return emit(sym.DIV, "DIV"); }
"="             { return emit(sym.ASSIGN, "ASSIGN"); }

/* Delimiters */
";"             { return emit(sym.SEMICOLON, "SEMICOLON"); }
","             { return emit(sym.COMMA, "COMMA"); }
"("             { return emit(sym.LPAREN, "LPAREN"); }
")"             { return emit(sym.RPAREN, "RPAREN"); }
"["             { return emit(sym.LBRACKET, "LBRACKET"); }
"]"             { return emit(sym.RBRACKET, "RBRACKET"); }
"{"             { return emit(sym.LBRACE, "LBRACE"); }
"}"             { return emit(sym.RBRACE, "RBRACE"); }

/* Illegal characters: record line/column and continue scanning */
[^]             {
                    int line = yyline + 1;
                    int col = yycolumn + 1;
                    errorList.addLexical(line, col, "ILLEGAL_CHAR",
                            "Illegal character '" + yytext() + "'");
                }

<<EOF>>         { return new Symbol(sym.EOF, yyline + 1, yycolumn + 1, "EOF"); }
