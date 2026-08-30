package compiler.generation;

import compiler.python.PythonAst.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads generation page definitions from the evaluated Python variable
 * compiler_pages. No page name or product data is hardcoded in Java. */
public final class CompilerPageExtractor {
    public record TemplateCall(String functionName, String template, Set<String> contextNames, int line) {}

    public List<GenerationPage> extract(Map<String, Object> globals) {
        Object value = globals.get("compiler_pages");
        if (!(value instanceof List<?> pages)) {
            throw new IllegalStateException("app.py must define compiler_pages as a list of page dictionaries.");
        }
        List<GenerationPage> result = new ArrayList<>();
        Set<String> outputs = new LinkedHashSet<>();
        for (int i = 0; i < pages.size(); i++) {
            Object item = pages.get(i);
            if (!(item instanceof Map<?, ?> map)) throw new IllegalStateException("compiler_pages[" + i + "] must be a dictionary.");
            String template = requireString(map, "template", i);
            String output = requireString(map, "output", i);
            Object contextValue = map.get("context");
            if (!(contextValue instanceof Map<?, ?> rawContext)) throw new IllegalStateException("compiler_pages[" + i + "][context] must be a dictionary.");
            if (!template.matches("[A-Za-z0-9_.-]+")) throw new IllegalStateException("Unsafe template path: " + template);
            if (!output.matches("[A-Za-z0-9_.-]+\\.html")) throw new IllegalStateException("Output must be a simple .html file name: " + output);
            if (!outputs.add(output)) throw new IllegalStateException("Duplicate generated output: " + output);
            Map<String, Object> context = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : rawContext.entrySet()) context.put(String.valueOf(entry.getKey()), entry.getValue());
            result.add(new GenerationPage(template, output, context));
        }
        return List.copyOf(result);
    }

    private String requireString(Map<?, ?> map, String key, int index) {
        Object value = map.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalStateException("compiler_pages[" + index + "][" + key + "] must be a non-empty string.");
        }
        return text;
    }

    public List<TemplateCall> scanRenderTemplateCalls(Program program) {
        List<TemplateCall> calls = new ArrayList<>();
        for (Statement statement : program.statements) {
            if (statement instanceof FunctionDef function) scanStatements(function.name, function.body, calls);
        }
        return List.copyOf(calls);
    }

    private void scanStatements(String functionName, List<Statement> statements, List<TemplateCall> calls) {
        for (Statement statement : statements) {
            if (statement instanceof ReturnStatement returned) scanExpression(functionName, returned.value, calls);
            else if (statement instanceof ExpressionStatement expr) scanExpression(functionName, expr.expression, calls);
            else if (statement instanceof Assignment assignment) scanExpression(functionName, assignment.value, calls);
            else if (statement instanceof IfStatement conditional) {
                scanStatements(functionName, conditional.primary.body, calls);
                for (IfBranch branch : conditional.elifBranches) scanStatements(functionName, branch.body, calls);
                scanStatements(functionName, conditional.elseBody, calls);
            } else if (statement instanceof ForStatement loop) scanStatements(functionName, loop.body, calls);
            else if (statement instanceof WhileStatement loop) scanStatements(functionName, loop.body, calls);
        }
    }

    private void scanExpression(String functionName, Expression expression, List<TemplateCall> calls) {
        if (expression == null) return;
        if (expression instanceof Call call) {
            if (call.callee instanceof Name name && "render_template".equals(name.identifier)
                    && !call.arguments.isEmpty() && call.arguments.get(0) instanceof Literal literal
                    && literal.value instanceof String template) {
                Set<String> names = new LinkedHashSet<>();
                call.keywordArguments.forEach(keyword -> names.add(keyword.name()));
                calls.add(new TemplateCall(functionName, template, names, call.line()));
            }
            scanExpression(functionName, call.callee, calls);
            call.arguments.forEach(arg -> scanExpression(functionName, arg, calls));
            call.keywordArguments.forEach(arg -> scanExpression(functionName, arg.value(), calls));
        } else if (expression instanceof Binary binary) {
            scanExpression(functionName, binary.left, calls); scanExpression(functionName, binary.right, calls);
        } else if (expression instanceof Unary unary) scanExpression(functionName, unary.operand, calls);
        else if (expression instanceof Attribute attribute) scanExpression(functionName, attribute.target, calls);
        else if (expression instanceof Subscript subscript) {
            scanExpression(functionName, subscript.target, calls); scanExpression(functionName, subscript.index, calls);
        } else if (expression instanceof ListLiteral list) list.elements.forEach(item -> scanExpression(functionName, item, calls));
        else if (expression instanceof TupleLiteral tuple) tuple.elements.forEach(item -> scanExpression(functionName, item, calls));
        else if (expression instanceof DictLiteral dict) dict.entries.forEach(entry -> {
            scanExpression(functionName, entry.key(), calls); scanExpression(functionName, entry.value(), calls);
        });
    }
}
