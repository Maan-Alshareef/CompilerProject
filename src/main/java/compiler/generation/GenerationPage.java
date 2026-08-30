package compiler.generation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record GenerationPage(String template, String output, Map<String, Object> context) {
    public GenerationPage {
        context = Collections.unmodifiableMap(new LinkedHashMap<>(context));
    }
}
