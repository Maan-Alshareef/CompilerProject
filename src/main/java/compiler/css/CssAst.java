package compiler.css;

import compiler.common.AstNode;

import java.util.List;
import java.util.Map;

public final class CssAst {
    private CssAst() {}
    public abstract static class Node extends AstNode { protected Node(String kind, int line, int column) { super(kind, line, column); } }
    public static final class Stylesheet extends Node {
        public final String name; public final List<Rule> rules;
        public Stylesheet(String name, List<Rule> rules) { super("CssStylesheet", 1, 1); this.name = name; this.rules = List.copyOf(rules); }
        @Override protected Map<String, Object> attributes() { return Map.of("name", name); }
        @Override protected List<? extends AstNode> children() { return rules; }
    }
    public static final class Rule extends Node {
        public final String selector; public final List<Declaration> declarations;
        public Rule(String selector, List<Declaration> declarations, int line, int column) { super("CssRule", line, column); this.selector = selector; this.declarations = List.copyOf(declarations); }
        @Override protected Map<String, Object> attributes() { return Map.of("selector", selector); }
        @Override protected List<? extends AstNode> children() { return declarations; }
    }
    public static final class Declaration extends Node {
        public final String property; public final String value;
        public Declaration(String property, String value, int line, int column) { super("CssDeclaration", line, column); this.property = property; this.value = value; }
        @Override protected Map<String, Object> attributes() { return Map.of("property", property, "value", value); }
    }
}
