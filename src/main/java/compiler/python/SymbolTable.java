package compiler.python;

import compiler.python.PythonAst.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Scope-aware Python symbol table. Python if/for/while blocks deliberately do
 * not create lexical scopes; only modules and functions do. */
public final class SymbolTable {
    public record Symbol(String name, String kind, String type, String scope, int line) {}

    private final List<Symbol> symbols = new ArrayList<>();
    private final Map<String, Object> evaluatedGlobals;

    public SymbolTable(Map<String, Object> evaluatedGlobals) {
        this.evaluatedGlobals = evaluatedGlobals == null ? Map.of() : evaluatedGlobals;
    }

    public List<Symbol> build(Program program) {
        symbols.clear();
        visitStatements(program.statements, "module", new LinkedHashMap<>());
        return List.copyOf(symbols);
    }

    private void visitStatements(List<Statement> statements, String scope, Map<String, String> localKinds) {
        for (Statement statement : statements) {
            if (statement instanceof ImportStatement imported) {
                for (ImportItem item : imported.modules) {
                    String name = item.alias() != null ? item.alias() : item.name().split("\\.")[0];
                    add(name, "import", "module", scope, statement.line(), localKinds);
                }
            } else if (statement instanceof FromImportStatement imported) {
                for (ImportItem item : imported.names) {
                    String name = item.alias() != null ? item.alias() : item.name();
                    add(name, "import", "imported-symbol", scope, statement.line(), localKinds);
                }
            } else if (statement instanceof Assignment assignment && assignment.target instanceof Name name) {
                Object runtime = "module".equals(scope) ? evaluatedGlobals.get(name.identifier) : null;
                String type = "module".equals(scope) ? PythonEvaluator.typeName(runtime) : "dynamic";
                addOrUpdate(name.identifier, "variable", type, scope, statement.line(), localKinds);
            } else if (statement instanceof FunctionDef function) {
                add(function.name, "function", "callable", scope, function.line(), localKinds);
                Map<String, String> functionLocals = new LinkedHashMap<>();
                for (String parameter : function.parameters) add(parameter, "parameter", "dynamic", function.name, function.line(), functionLocals);
                visitStatements(function.body, function.name, functionLocals);
            } else if (statement instanceof ForStatement loop) {
                addOrUpdate(loop.variable, "loop-variable", "dynamic", scope, loop.line(), localKinds);
                visitStatements(loop.body, scope, localKinds);
            } else if (statement instanceof IfStatement conditional) {
                visitStatements(conditional.primary.body, scope, localKinds);
                for (IfBranch branch : conditional.elifBranches) visitStatements(branch.body, scope, localKinds);
                visitStatements(conditional.elseBody, scope, localKinds);
            } else if (statement instanceof WhileStatement loop) {
                visitStatements(loop.body, scope, localKinds);
            }
        }
    }

    private void add(String name, String kind, String type, String scope, int line, Map<String, String> localKinds) {
        if (!localKinds.containsKey(name)) {
            localKinds.put(name, kind);
            symbols.add(new Symbol(name, kind, type, scope, line));
        }
    }

    private void addOrUpdate(String name, String kind, String type, String scope, int line, Map<String, String> localKinds) {
        if (!localKinds.containsKey(name)) add(name, kind, type, scope, line, localKinds);
    }

    public static String format(List<Symbol> symbols) {
        StringBuilder out = new StringBuilder();
        out.append(String.format("%-24s %-16s %-16s %-24s %s%n", "NAME", "KIND", "TYPE", "SCOPE", "LINE"));
        out.append("-".repeat(92)).append(System.lineSeparator());
        for (Symbol symbol : symbols) {
            out.append(String.format("%-24s %-16s %-16s %-24s %d%n",
                    symbol.name(), symbol.kind(), symbol.type(), symbol.scope(), symbol.line()));
        }
        return out.toString();
    }
}
