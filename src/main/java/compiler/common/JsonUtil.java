package compiler.common;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Map;

/** Minimal dependency-free JSON writer. */
public final class JsonUtil {
    private JsonUtil() {}

    public static void write(Path path, Object value) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, stringify(value) + System.lineSeparator(), StandardCharsets.UTF_8);
    }

    public static String stringify(Object value) {
        StringBuilder out = new StringBuilder();
        append(out, value, 0);
        return out.toString();
    }

    private static void append(StringBuilder out, Object value, int indent) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof String text) {
            out.append('"').append(escape(text)).append('"');
        } else if (value instanceof Number || value instanceof Boolean) {
            out.append(value);
        } else if (value instanceof AstNode node) {
            append(out, node.toMap(), indent);
        } else if (value instanceof Map<?, ?> map) {
            out.append("{\n");
            int index = 0;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                indent(out, indent + 1);
                out.append('"').append(escape(String.valueOf(entry.getKey()))).append("\": ");
                append(out, entry.getValue(), indent + 1);
                if (++index < map.size()) out.append(',');
                out.append('\n');
            }
            indent(out, indent);
            out.append('}');
        } else if (value instanceof Collection<?> collection) {
            out.append("[\n");
            int index = 0;
            for (Object item : collection) {
                indent(out, indent + 1);
                append(out, item, indent + 1);
                if (++index < collection.size()) out.append(',');
                out.append('\n');
            }
            indent(out, indent);
            out.append(']');
        } else {
            append(out, String.valueOf(value), indent);
        }
    }

    private static void indent(StringBuilder out, int count) {
        out.append("  ".repeat(Math.max(0, count)));
    }

    private static String escape(String text) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
                    else out.append(c);
                }
            }
        }
        return out.toString();
    }
}
