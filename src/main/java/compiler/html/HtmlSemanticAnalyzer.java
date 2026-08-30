package compiler.html;

import compiler.html.HtmlAst.*;
import compiler.semantic.SemanticIssue;
import compiler.semantic.SemanticIssue.Severity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HtmlSemanticAnalyzer {
    private final List<SemanticIssue> issues = new ArrayList<>();
    private final Map<String, Element> ids = new LinkedHashMap<>();
    private String fileName;

    public List<SemanticIssue> analyze(Document document) {
        issues.clear(); ids.clear(); fileName = document.name;
        visit(document.nodes);
        return List.copyOf(issues);
    }

    private void visit(List<Node> nodes) {
        for (Node node : nodes) {
            if (node instanceof Element element) {
                String id = element.attributes.get("id");
                if (id != null && !id.isBlank()) {
                    if (ids.containsKey(id)) {
                        issues.add(new SemanticIssue(Severity.ERROR, "HTML_DUPLICATE_ID", "HTML", fileName,
                                element.line(), element.column(), "HTML id '" + id + "' is duplicated."));
                    } else ids.put(id, element);
                }
                if ("img".equals(element.tagName) && !element.attributes.containsKey("alt")) {
                    issues.add(new SemanticIssue(Severity.WARNING, "HTML_IMG_MISSING_ALT", "HTML", fileName,
                            element.line(), element.column(), "Image element should contain an alt attribute."));
                }
                visit(element.children);
            }
        }
    }
}
