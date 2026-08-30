package compiler.common;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Base class for every AST node. It stores source location and provides
 * polymorphic JSON/tree rendering used by Python, Jinja, HTML and CSS ASTs. */
public abstract class AstNode {
    private final String kind;
    private final int line;
    private final int column;

    protected AstNode(String kind, int line, int column) {
        this.kind = kind;
        this.line = line;
        this.column = column;
    }

    public final String kind() { return kind; }
    public final int line() { return line; }
    public final int column() { return column; }

    protected Map<String, Object> attributes() { return Map.of(); }
    protected List<? extends AstNode> children() { return List.of(); }

    public final Map<String, Object> toMap() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("kind", kind);
        result.put("line", line);
        result.put("column", column);
        result.putAll(attributes());
        List<Map<String, Object>> childMaps = new ArrayList<>();
        for (AstNode child : children()) {
            if (child != null) childMaps.add(child.toMap());
        }
        if (!childMaps.isEmpty()) result.put("children", childMaps);
        return result;
    }

    protected String label() {
        if (attributes().isEmpty()) return kind;
        StringBuilder builder = new StringBuilder(kind).append(" ");
        boolean first = true;
        for (Map.Entry<String, Object> entry : attributes().entrySet()) {
            if (entry.getValue() == null) continue;
            if (!first) builder.append(", ");
            builder.append(entry.getKey()).append('=').append(entry.getValue());
            first = false;
        }
        return builder.toString();
    }

    public final void printTree() {
        printTree("", true);
    }

    public final void printTree(String prefix, boolean last) {
        System.out.println(prefix + (last ? "`-- " : "+-- ") + label()
                + (line > 0 ? " [line " + line + ", col " + column + "]" : ""));
        List<? extends AstNode> nodes = children();
        String nextPrefix = prefix + (last ? "    " : "|   ");
        for (int i = 0; i < nodes.size(); i++) {
            AstNode child = nodes.get(i);
            if (child != null) child.printTree(nextPrefix, i == nodes.size() - 1);
        }
    }
}
