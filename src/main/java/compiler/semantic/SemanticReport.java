package compiler.semantic;

import compiler.common.JsonUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SemanticReport {
    private final List<SemanticIssue> issues = new ArrayList<>();

    public void add(SemanticIssue issue) {
        if (issue != null) issues.add(issue);
    }

    public void addAll(List<SemanticIssue> values) {
        if (values != null) issues.addAll(values);
    }

    public List<SemanticIssue> issues() { return List.copyOf(issues); }
    public long errorCount() { return issues.stream().filter(i -> i.severity() == SemanticIssue.Severity.ERROR).count(); }
    public long warningCount() { return issues.stream().filter(i -> i.severity() == SemanticIssue.Severity.WARNING).count(); }
    public boolean hasErrors() { return errorCount() > 0; }

    public void writeText(Path path, String title) throws IOException {
        Files.createDirectories(path.getParent());
        StringBuilder out = new StringBuilder();
        out.append(title).append(System.lineSeparator());
        out.append("=".repeat(title.length())).append(System.lineSeparator());
        out.append("Errors: ").append(errorCount()).append(System.lineSeparator());
        out.append("Warnings: ").append(warningCount()).append(System.lineSeparator()).append(System.lineSeparator());
        if (issues.isEmpty()) {
            out.append("No semantic issues were found.").append(System.lineSeparator());
        } else {
            for (SemanticIssue issue : issues) out.append(issue).append(System.lineSeparator());
        }
        Files.writeString(path, out.toString(), StandardCharsets.UTF_8);
    }

    public void writeJson(Path path) throws IOException {
        List<Map<String, Object>> rows = issues.stream().map(SemanticIssue::toMap).toList();
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("errors", errorCount());
        root.put("warnings", warningCount());
        root.put("issues", rows);
        JsonUtil.write(path, root);
    }
}
