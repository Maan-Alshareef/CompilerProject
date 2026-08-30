package compiler.jinja;

import compiler.common.SourceException;
import compiler.jinja.JinjaAst.*;
import compiler.jinja.JinjaExpressionEngine.Reference;
import compiler.python.PythonEvaluator;
import compiler.semantic.SemanticIssue;
import compiler.semantic.SemanticIssue.Severity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JinjaSemanticAnalyzer {
    private final JinjaExpressionEngine expressions = new JinjaExpressionEngine();
    private final List<SemanticIssue> issues = new ArrayList<>();
    private final Deque<Map<String, Object>> scopes = new ArrayDeque<>();
    private String fileName;

    public List<SemanticIssue> analyze(Template template, Map<String, Object> context) {
        issues.clear(); scopes.clear(); fileName = template.name;
        scopes.push(new LinkedHashMap<>(context));
        visit(template.nodes);
        return List.copyOf(issues);
    }

    private void visit(List<Node> nodes) {
        for (Node node : nodes) {
            if (node instanceof Variable variable) {
                checkExpression(variable.expression, variable.line(), variable.column(), false);
            } else if (node instanceof IfBlock conditional) {
                checkExpression(conditional.conditionExpression, conditional.line(), conditional.column(), false);
                visit(conditional.body); visit(conditional.elseBody);
            } else if (node instanceof ForBlock loop) {
                Object iterable = checkExpression(loop.iterableExpression, loop.line(), loop.column(), true);
                Map<String, Object> child = new LinkedHashMap<>();
                if (scopes.peek().containsKey(loop.variable)) {
                    add("JINJA_SHADOWED_VARIABLE", Severity.WARNING, loop.line(), loop.column(),
                            "Loop variable '" + loop.variable + "' shadows an existing name.");
                }
                Object sample = null;
                if (iterable instanceof List<?> list && !list.isEmpty()) sample = list.get(0);
                else if (iterable instanceof Map<?, ?> map && !map.isEmpty()) sample = map.entrySet().iterator().next();
                child.put(loop.variable, sample);
                child.put("loop", Map.of("index0", 0L, "index", 1L, "first", true, "last", true, "length", 1L));
                scopes.push(child);
                visit(loop.body);
                scopes.pop();
                visit(loop.elseBody);
            }
        }
    }

    private Object checkExpression(String source, int line, int column, boolean requireIterable) {
        try {
            var compiled = expressions.compile(fileName, line, source);
            for (Reference reference : compiled.references()) checkReference(reference, line, column);
            Object value = compiled.evaluate(flatten());
            if (requireIterable && !(value instanceof List<?> || value instanceof Map<?, ?>)) {
                add("JINJA_NOT_ITERABLE", Severity.ERROR, line, column,
                        "Expression '" + source + "' is not a list or map and cannot be used in a for loop.");
            }
            return value;
        } catch (SourceException exception) {
            add("JINJA_INVALID_EXPRESSION", Severity.ERROR, line, column, exception.getMessage());
            return null;
        }
    }

    private void checkReference(Reference reference, int line, int column) {
        Object value = resolveRoot(reference.root());
        if (value == Missing.INSTANCE) {
            add("JINJA_UNDEFINED_VARIABLE", Severity.ERROR, line, column,
                    "Variable '" + reference.root() + "' is not provided by the Python context.");
            return;
        }
        for (String part : reference.path()) {
            if (part.startsWith("[")) continue;
            if (value instanceof Map<?, ?> map) {
                if (!map.containsKey(part)) {
                    add("JINJA_UNKNOWN_ATTRIBUTE", Severity.ERROR, line, column,
                            "Object '" + reference.root() + "' has no attribute/key '" + part + "'.");
                    return;
                }
                value = map.get(part);
            } else if (value == null) {
                return; // Schema may be empty; root existence has already been checked.
            } else {
                add("JINJA_UNKNOWN_ATTRIBUTE", Severity.ERROR, line, column,
                        "Value '" + reference.root() + "' does not support attribute '" + part + "'.");
                return;
            }
        }
    }

    private Object resolveRoot(String name) {
        for (Map<String, Object> scope : scopes) if (scope.containsKey(name)) return scope.get(name);
        return Missing.INSTANCE;
    }

    private Map<String, Object> flatten() {
        Map<String, Object> all = new LinkedHashMap<>();
        var descending = scopes.descendingIterator();
        while (descending.hasNext()) all.putAll(descending.next());
        return all;
    }

    private enum Missing { INSTANCE }
    private void add(String code, Severity severity, int line, int column, String message) {
        issues.add(new SemanticIssue(severity, code, "Jinja", fileName, line, column, message));
    }
}
