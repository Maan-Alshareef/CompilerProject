package compiler.html;

import compiler.common.AstNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class HtmlAst {
    private HtmlAst() {}
    public abstract static class Node extends AstNode { protected Node(String kind, int line, int column) { super(kind, line, column); } }
    public static final class Document extends Node {
        public final String name; public final List<Node> nodes;
        public Document(String name, List<Node> nodes) { super("HtmlDocument", 1, 1); this.name = name; this.nodes = List.copyOf(nodes); }
        @Override protected Map<String, Object> attributes() { return Map.of("name", name); }
        @Override protected List<? extends AstNode> children() { return nodes; }
    }
    public static final class Element extends Node {
        public final String tagName; public final Map<String, String> attributes; public final List<Node> children; public final boolean selfClosing;
        public Element(String tagName, Map<String, String> attributes, List<Node> children, boolean selfClosing, int line, int column) {
            super("HtmlElement", line, column); this.tagName = tagName; this.attributes = Map.copyOf(attributes); this.children = List.copyOf(children); this.selfClosing = selfClosing;
        }
        @Override protected Map<String, Object> attributes() { return Map.of("tag", tagName, "attributes", attributes, "selfClosing", selfClosing); }
        @Override protected List<? extends AstNode> children() { return children; }
    }
    public static final class Text extends Node {
        public final String text;
        public Text(String text, int line, int column) { super("HtmlText", line, column); this.text = text; }
        @Override protected Map<String, Object> attributes() { String p = text.replaceAll("\\s+", " ").trim(); if (p.length() > 80) p = p.substring(0,77)+"..."; return Map.of("text", p); }
    }
    public static final class Comment extends Node {
        public final String text;
        public Comment(String text, int line, int column) { super("HtmlComment", line, column); this.text = text; }
        @Override protected Map<String, Object> attributes() { return Map.of("text", text.trim()); }
    }
    public static final class Doctype extends Node {
        public final String text;
        public Doctype(String text, int line, int column) { super("HtmlDoctype", line, column); this.text = text; }
        @Override protected Map<String, Object> attributes() { return Map.of("value", text); }
    }
}
