package compiler.jinja;

import compiler.jinja.JinjaAst.*;
import compiler.python.PythonEvaluator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JinjaRenderer {
    private final JinjaExpressionEngine expressions = new JinjaExpressionEngine();

    public String render(Template template, Map<String, Object> context) {
        StringBuilder out = new StringBuilder();
        renderNodes(template.name, template.nodes, new LinkedHashMap<>(context), out);
        return out.toString();
    }

    private void renderNodes(String sourceName, List<Node> nodes, Map<String, Object> context, StringBuilder out) {
        for (Node node : nodes) {
            if (node instanceof Text text) {
                out.append(text.value);
            } else if (node instanceof Variable variable) {
                Object value = expressions.compile(sourceName, variable.line(), variable.expression).evaluate(context);
                out.append(escapeHtml(value == null ? "" : String.valueOf(value)));
            } else if (node instanceof IfBlock conditional) {
                Object condition = expressions.compile(sourceName, conditional.line(), conditional.conditionExpression).evaluate(context);
                renderNodes(sourceName, PythonEvaluator.truthy(condition) ? conditional.body : conditional.elseBody, context, out);
            } else if (node instanceof ForBlock loop) {
                Object value = expressions.compile(sourceName, loop.line(), loop.iterableExpression).evaluate(context);
                List<?> items = toList(value);
                if (items.isEmpty()) {
                    renderNodes(sourceName, loop.elseBody, context, out);
                } else {
                    for (int i = 0; i < items.size(); i++) {
                        Map<String, Object> child = new LinkedHashMap<>(context);
                        child.put(loop.variable, items.get(i));
                        Map<String, Object> loopInfo = new LinkedHashMap<>();
                        loopInfo.put("index0", (long) i);
                        loopInfo.put("index", (long) i + 1);
                        loopInfo.put("first", i == 0);
                        loopInfo.put("last", i == items.size() - 1);
                        loopInfo.put("length", (long) items.size());
                        child.put("loop", loopInfo);
                        renderNodes(sourceName, loop.body, child, out);
                    }
                }
            }
        }
    }

    private List<?> toList(Object value) {
        if (value instanceof List<?> list) return list;
        if (value instanceof Map<?, ?> map) return new ArrayList<>(map.entrySet());
        return List.of();
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
