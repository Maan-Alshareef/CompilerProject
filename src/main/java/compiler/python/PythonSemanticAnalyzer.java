package compiler.python;

import compiler.python.PythonAst.*;
import compiler.semantic.SemanticIssue;
import compiler.semantic.SemanticIssue.Severity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Semantic analyzer for the Python AST. It handles undefined names,
 * duplicate parameters, missing imports, out-of-range indexes, invalid map
 * attributes/keys, duplicate dictionary keys and duplicate Flask routes. */
public final class PythonSemanticAnalyzer {
    private static final Set<String> BUILTINS = Set.of(
            "print", "len", "range", "enumerate", "str", "int", "float", "list", "dict",
            "min", "max", "sum", "abs", "bool", "set", "tuple", "open", "__name__", "__file__"
    );
    private static final Set<String> KNOWN_MODULES = Set.of(
            "flask", "werkzeug", "werkzeug.utils", "os", "sys", "pathlib", "json", "typing", "pprint", "re", "subprocess"
    );

    private final String fileName;
    private final Path projectRoot;
    private final PythonEvaluator evaluator = new PythonEvaluator();
    private final List<SemanticIssue> issues = new ArrayList<>();
    private final Deque<Set<String>> scopes = new ArrayDeque<>();
    private final Map<String, Object> runtimeGlobals;
    private final Set<String> routes = new LinkedHashSet<>();

    public PythonSemanticAnalyzer(String fileName, Path projectRoot, Map<String, Object> runtimeGlobals) {
        this.fileName = fileName;
        this.projectRoot = projectRoot;
        this.runtimeGlobals = runtimeGlobals == null ? Map.of() : runtimeGlobals;
    }

    public List<SemanticIssue> analyze(Program program) {
        issues.clear(); routes.clear(); scopes.clear();
        scopes.push(new LinkedHashSet<>(BUILTINS));
        visitStatements(program.statements);
        return List.copyOf(issues);
    }

    private void visitStatements(List<Statement> statements) {
        for (Statement statement : statements) visitStatement(statement);
    }

    private void visitStatement(Statement statement) {
        if (statement instanceof ImportStatement imported) {
            for (ImportItem item : imported.modules) {
                checkModule(item.name(), statement.line(), statement.column());
                define(item.alias() != null ? item.alias() : item.name().split("\\.")[0]);
            }
            return;
        }
        if (statement instanceof FromImportStatement imported) {
            checkModule(imported.module, statement.line(), statement.column());
            for (ImportItem item : imported.names) define(item.alias() != null ? item.alias() : item.name());
            return;
        }
        if (statement instanceof Assignment assignment) {
            visitExpression(assignment.value);
            checkAssignmentTarget(assignment.target);
            if (assignment.target instanceof Name name) define(name.identifier);
            return;
        }
        if (statement instanceof FunctionDef function) {
            for (Expression decorator : function.decorators) {
                visitExpression(decorator);
                checkRouteDecorator(decorator, function);
            }
            define(function.name);
            Set<String> functionScope = new LinkedHashSet<>();
            scopes.push(functionScope);
            Set<String> seenParameters = new HashSet<>();
            for (String parameter : function.parameters) {
                if (!seenParameters.add(parameter)) {
                    add("PY_DUPLICATE_PARAMETER", function.line(), function.column(),
                            "Function '" + function.name + "' contains duplicate parameter '" + parameter + "'.");
                }
                define(parameter);
            }
            visitStatements(function.body);
            scopes.pop();
            return;
        }
        if (statement instanceof ReturnStatement returned) {
            visitExpression(returned.value);
            return;
        }
        if (statement instanceof ExpressionStatement expression) {
            visitExpression(expression.expression);
            return;
        }
        if (statement instanceof IfStatement conditional) {
            visitExpression(conditional.primary.condition);
            visitStatements(conditional.primary.body);
            for (IfBranch branch : conditional.elifBranches) {
                visitExpression(branch.condition);
                visitStatements(branch.body);
            }
            visitStatements(conditional.elseBody);
            return;
        }
        if (statement instanceof ForStatement loop) {
            visitExpression(loop.iterable);
            define(loop.variable); // Python loops do not create a new lexical scope.
            visitStatements(loop.body);
            return;
        }
        if (statement instanceof WhileStatement loop) {
            visitExpression(loop.condition);
            visitStatements(loop.body);
        }
    }

    private void visitExpression(Expression expression) {
        if (expression == null) return;
        if (expression instanceof Name name) {
            if (!defined(name.identifier)) {
                add("PY_UNDEFINED_NAME", name.line(), name.column(), "Name '" + name.identifier + "' is not defined.");
            }
            return;
        }
        if (expression instanceof ListLiteral list) {
            list.elements.forEach(this::visitExpression); return;
        }
        if (expression instanceof TupleLiteral tuple) {
            tuple.elements.forEach(this::visitExpression); return;
        }
        if (expression instanceof DictLiteral dict) {
            Set<String> keys = new LinkedHashSet<>();
            for (DictEntry entry : dict.entries) {
                visitExpression(entry.key()); visitExpression(entry.value());
                if (entry.key() instanceof Literal literal) {
                    String key = String.valueOf(literal.value);
                    if (!keys.add(key)) add("PY_DUPLICATE_DICT_KEY", entry.key().line(), entry.key().column(), "Duplicate dictionary key '" + key + "'.");
                }
            }
            return;
        }
        if (expression instanceof Unary unary) {
            visitExpression(unary.operand); return;
        }
        if (expression instanceof Binary binary) {
            visitExpression(binary.left); visitExpression(binary.right); return;
        }
        if (expression instanceof Attribute attribute) {
            visitExpression(attribute.target);
            Object target = evaluator.evaluate(attribute.target, runtimeGlobals);
            if (target instanceof Map<?, ?> map && !map.containsKey(attribute.name)) {
                add("PY_INVALID_ATTRIBUTE", attribute.line(), attribute.column(),
                        "Dictionary value has no key/attribute '" + attribute.name + "'.");
            }
            return;
        }
        if (expression instanceof Subscript subscript) {
            visitExpression(subscript.target); visitExpression(subscript.index);
            Object target = evaluator.evaluate(subscript.target, runtimeGlobals);
            Object index = evaluator.evaluate(subscript.index, runtimeGlobals);
            if (target instanceof List<?> list && index instanceof Number number) {
                int i = number.intValue();
                if (i < 0 || i >= list.size()) {
                    add("PY_INDEX_OUT_OF_RANGE", subscript.line(), subscript.column(),
                            "Index " + i + " is outside list bounds 0.." + Math.max(-1, list.size() - 1) + ".");
                }
            }
            if (target instanceof Map<?, ?> map && !(index instanceof PythonEvaluator.UnknownValue)
                    && !map.containsKey(index) && !map.containsKey(String.valueOf(index))) {
                add("PY_MISSING_DICT_KEY", subscript.line(), subscript.column(),
                        "Dictionary key '" + index + "' does not exist.");
            }
            return;
        }
        if (expression instanceof Call call) {
            visitExpression(call.callee);
            call.arguments.forEach(this::visitExpression);
            call.keywordArguments.forEach(keyword -> visitExpression(keyword.value()));
        }
    }

    private void checkAssignmentTarget(Expression target) {
        if (target instanceof Attribute attribute) visitExpression(attribute.target);
        if (target instanceof Subscript subscript) {
            visitExpression(subscript.target);
            visitExpression(subscript.index);
        }
    }

    private void checkRouteDecorator(Expression decorator, FunctionDef function) {
        if (!(decorator instanceof Call call)) return;
        if (!(call.callee instanceof Attribute attribute) || !"route".equals(attribute.name)) return;
        if (call.arguments.isEmpty() || !(call.arguments.get(0) instanceof Literal literal) || !(literal.value instanceof String path)) return;
        if (!routes.add(path)) {
            add("PY_DUPLICATE_ROUTE", decorator.line(), decorator.column(),
                    "Flask route '" + path + "' is declared more than once (function '" + function.name + "').");
        }
    }

    private void checkModule(String module, int line, int column) {
        if (KNOWN_MODULES.contains(module) || KNOWN_MODULES.contains(module.split("\\.")[0])) return;
        Path localPy = projectRoot.resolve(module.replace('.', '/') + ".py");
        Path packageInit = projectRoot.resolve(module.replace('.', '/')).resolve("__init__.py");
        if (!Files.exists(localPy) && !Files.exists(packageInit)) {
            add("PY_MISSING_IMPORT", line, column, "Imported module '" + module + "' cannot be resolved by the project compiler.");
        }
    }

    private void define(String name) { if (name != null && !name.isBlank()) scopes.peek().add(name); }
    private boolean defined(String name) {
        for (Set<String> scope : scopes) if (scope.contains(name)) return true;
        return false;
    }
    private void add(String code, int line, int column, String message) {
        issues.add(new SemanticIssue(Severity.ERROR, code, "Python", fileName, line, column, message));
    }
}
