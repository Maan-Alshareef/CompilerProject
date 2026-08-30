package compiler.css;

import compiler.css.CssAst.*;
import compiler.semantic.SemanticIssue;
import compiler.semantic.SemanticIssue.Severity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CssSemanticAnalyzer {
    public List<SemanticIssue> analyze(Stylesheet stylesheet) {
        List<SemanticIssue> issues = new ArrayList<>();
        for (Rule rule : stylesheet.rules) {
            Set<String> properties = new HashSet<>();
            for (Declaration declaration : rule.declarations) {
                if (!properties.add(declaration.property)) {
                    issues.add(new SemanticIssue(Severity.WARNING, "CSS_DUPLICATE_PROPERTY", "CSS", stylesheet.name,
                            declaration.line(), declaration.column(), "Property '" + declaration.property + "' is repeated in selector '" + rule.selector + "'."));
                }
            }
        }
        return issues;
    }
}
