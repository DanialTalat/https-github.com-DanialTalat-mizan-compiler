package mizan.ui;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Curated built-in Mizan sample programs matching Figure 1 and Test Plan T1-T9.
 */
public final class SamplePrograms {
    private SamplePrograms() {
    }

    public static final String MONTHLY_BUDGET = String.join("\n",
            "// Monthly budget written in Mizan",
            "func remainder(inc, exp) = inc - exp;",
            "",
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

    public static Map<String, String> getSamples() {
        Map<String, String> map = new LinkedHashMap<>();

        map.put("Monthly Budget (Figure 1)", MONTHLY_BUDGET);

        map.put("T1: Core & Precedence", String.join("\n",
                "// T1: Declarations, arithmetic, precedence, parentheses",
                "int a = 10;",
                "int b = 20;",
                "int c = a + b * 3;",
                "int d = (a + b) * 3;",
                "float ratio = d / 4.0;"
        ));

        map.put("T2: Inline Functions", String.join("\n",
                "// T2: Single-expression, nested calls & complex arguments",
                "func addTax(x, rate) = x + x * rate;",
                "func netAfterFee(val, fee, rate) = addTax(val, rate) - fee;",
                "",
                "float base = 50000;",
                "float extra = 5000;",
                "float finalAmount = netAfterFee(base + extra, 1200, 10%);"
        ));

        map.put("T3: Percent Literal (Error Demo)", String.join("\n",
                "// T3: Valid vs invalid malformed percent literal with space",
                "float salary = 60000;",
                "float validTax = salary * 15%;",
                "float badTax = salary * 15 %;"
        ));

        map.put("T4: Arrays & total()", String.join("\n",
                "// T4: Array initializer, element update, total()",
                "float bills[4] = {12000, 3500, 2200, 1800};",
                "bills[2] = 2500;",
                "float totalBills = total(bills);",
                "limit bills = 18000;",
                "warn bills;"
        ));

        map.put("T5: Limits & Warnings (Error)", String.join("\n",
                "// T5: warn without prior limit triggers semantic error",
                "float dining = 8500;",
                "warn dining;"
        ));

        map.put("T6: Semantic Errors Demo", String.join("\n",
                "// T6: Multiple semantic rules checked in one pass",
                "int whole = 10.5;",
                "float x = unknownVar + 5;",
                "float badDiv = 100 / (5 - 5);"
        ));

        map.put("T7: Heavy Optimization Demo", String.join("\n",
                "// T7: Constant folding, algebraic identities, dead store, copy prop",
                "float bonus = 100 * 15%;",
                "float base = 50000;",
                "float temp = base * 1;",
                "float shifted = temp + 0;",
                "float trimmed = shifted - 0;",
                "float divided = trimmed / 1;",
                "float items[2] = {100, 200};",
                "items[0] = 999;",
                "float totalItems = total(items);"
        ));

        map.put("T9: Syntax Recovery Demo", String.join("\n",
                "// T9: Illegal chars & missing ';' recovered at next semicolon",
                "float income = 80000",
                "float bad = @100;",
                "float rent = 25000;",
                "float broken = + + ;",
                "float food = 12000;"
        ));

        return map;
    }
}
