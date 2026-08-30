package compiler.semantic;

import java.util.LinkedHashMap;
import java.util.Map;

public record SemanticIssue(
        Severity severity,
        String code,
        String phase,
        String file,
        int line,
        int column,
        String message
) {
    public enum Severity { ERROR, WARNING }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("severity", severity.name());
        map.put("code", code);
        map.put("phase", phase);
        map.put("file", file);
        map.put("line", line);
        map.put("column", column);
        map.put("message", message);
        return map;
    }

    @Override
    public String toString() {
        return severity + " [" + code + "] " + file + ":" + line + ":" + column + " - " + message;
    }
}
