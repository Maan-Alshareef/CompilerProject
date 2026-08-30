package compiler.jinja;

import compiler.common.AstNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JinjaAst {
    private JinjaAst() {}

    public abstract static class Node extends AstNode {
        protected Node(String kind, int line, int column) { super(kind, line, column); }
    }

    public static final class Template extends Node {
        public final String name;
        public final List<Node> nodes;
        public Template(String name, List<Node> nodes) { super("JinjaTemplate", 1, 1); this.name = name; this.nodes = List.copyOf(nodes); }
        @Override protected Map<String, Object> attributes() { return Map.of("name", name); }
        @Override protected List<? extends AstNode> children() { return nodes; }
    }

    public static final class Text extends Node {
        public final String value;
        public Text(String value, int line, int column) { super("HtmlText", line, column); this.value = value; }
        @Override protected Map<String, Object> attributes() {
            String preview = value.replaceAll("\\s+", " ").trim();
            if (preview.length() > 80) preview = preview.substring(0, 77) + "...";
            return Map.of("text", preview);
        }
    }

    public static final class Variable extends Node {
        public final String expression;
        public Variable(String expression, int line, int column) { super("JinjaVariable", line, column); this.expression = expression; }
        @Override protected Map<String, Object> attributes() { return Map.of("expression", expression); }
    }

    public static final class ForBlock extends Node {
        public final String variable;
        public final String iterableExpression;
        public final List<Node> body;
        public final List<Node> elseBody;
        public ForBlock(String variable, String iterableExpression, List<Node> body, List<Node> elseBody, int line, int column) {
            super("JinjaFor", line, column); this.variable = variable; this.iterableExpression = iterableExpression;
            this.body = List.copyOf(body); this.elseBody = List.copyOf(elseBody);
        }
        @Override protected Map<String, Object> attributes() { return Map.of("variable", variable, "iterable", iterableExpression); }
        @Override protected List<? extends AstNode> children() { List<AstNode> all = new ArrayList<>(); all.addAll(body); all.addAll(elseBody); return all; }
    }

    public static final class IfBlock extends Node {
        public final String conditionExpression;
        public final List<Node> body;
        public final List<Node> elseBody;
        public IfBlock(String conditionExpression, List<Node> body, List<Node> elseBody, int line, int column) {
            super("JinjaIf", line, column); this.conditionExpression = conditionExpression;
            this.body = List.copyOf(body); this.elseBody = List.copyOf(elseBody);
        }
        @Override protected Map<String, Object> attributes() { return Map.of("condition", conditionExpression); }
        @Override protected List<? extends AstNode> children() { List<AstNode> all = new ArrayList<>(); all.addAll(body); all.addAll(elseBody); return all; }
    }
}
