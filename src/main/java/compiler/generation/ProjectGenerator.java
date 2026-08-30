package compiler.generation;

import compiler.common.JsonUtil;
import compiler.css.CssAst;
import compiler.html.HtmlAst;
import compiler.html.HtmlAntlrFrontend;
import compiler.html.HtmlSemanticAnalyzer;
import compiler.jinja.JinjaAst;
import compiler.jinja.JinjaAntlrFrontend;
import compiler.jinja.JinjaRenderer;
import compiler.jinja.JinjaSemanticAnalyzer;
import compiler.semantic.SemanticIssue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ProjectGenerator {
    public record GeneratedPage(
            GenerationPage configuration,
            JinjaAst.Template jinjaAst,
            HtmlAst.Document htmlAst,
            String html,
            List<SemanticIssue> semanticIssues
    ) {}

    private final JinjaRenderer renderer = new JinjaRenderer();

    public List<GeneratedPage> generate(
            Path projectRoot,
            List<GenerationPage> pages,
            Path outputDirectory,
            Path compilerOutputDirectory,
            List<String> log
    ) throws IOException {
        Files.createDirectories(outputDirectory);
        Files.createDirectories(compilerOutputDirectory);
        List<GeneratedPage> generated = new ArrayList<>();
        log.add("Generation started: " + OffsetDateTime.now());
        log.add("Context source: evaluated Python AST variable 'compiler_pages'");
        log.add("Symbol table usage in generation: NONE (semantic analysis only)");
        log.add("");

        for (GenerationPage page : pages) {
            Path templatePath = projectRoot.resolve("flask_app/templates").resolve(page.template());
            if (!Files.exists(templatePath)) throw new IOException("Template not found: " + templatePath);
            String templateSource = Files.readString(templatePath, StandardCharsets.UTF_8);
            JinjaAst.Template jinjaAst = new JinjaAntlrFrontend().parse(page.template(), templateSource);
            List<SemanticIssue> issues = new ArrayList<>(new JinjaSemanticAnalyzer().analyze(jinjaAst, page.context()));
            String html = renderer.render(jinjaAst, page.context());
            HtmlAst.Document htmlAst = new HtmlAntlrFrontend().parse(page.output(), html);
            issues.addAll(new HtmlSemanticAnalyzer().analyze(htmlAst));
            Path outputPath = outputDirectory.resolve(page.output());
            Files.writeString(outputPath, html, StandardCharsets.UTF_8);
            generated.add(new GeneratedPage(page, jinjaAst, htmlAst, html, List.copyOf(issues)));

            log.add("Template: " + page.template());
            log.add("  Output: " + page.output());
            log.add("  Context keys: " + page.context().keySet());
            log.add("  HTML bytes: " + Files.size(outputPath));
            log.add("  Semantic issues: " + issues.size());
        }

        copySupportingFiles(projectRoot, outputDirectory, log);
        writeAstFiles(generated, compilerOutputDirectory);
        writeContextData(pages, compilerOutputDirectory);
        log.add("");
        log.add("Generation completed: " + OffsetDateTime.now());
        Files.writeString(compilerOutputDirectory.resolve("generation_log.txt"), String.join(System.lineSeparator(), log) + System.lineSeparator(), StandardCharsets.UTF_8);
        return List.copyOf(generated);
    }

    private void writeAstFiles(List<GeneratedPage> pages, Path compilerOutputDirectory) throws IOException {
        List<Map<String, Object>> jinja = pages.stream().map(page -> page.jinjaAst().toMap()).toList();
        List<Map<String, Object>> html = pages.stream().map(page -> page.htmlAst().toMap()).toList();
        JsonUtil.write(compilerOutputDirectory.resolve("ast_jinja.json"), Map.of("templates", jinja));
        JsonUtil.write(compilerOutputDirectory.resolve("ast_html.json"), Map.of("pages", html));
    }

    private void writeContextData(List<GenerationPage> pages, Path compilerOutputDirectory) throws IOException {
        List<Map<String, Object>> data = new ArrayList<>();
        for (GenerationPage page : pages) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("template", page.template()); row.put("output", page.output()); row.put("context", page.context()); data.add(row);
        }
        JsonUtil.write(compilerOutputDirectory.resolve("context_data.json"), Map.of("pages", data));
    }

    private void copySupportingFiles(Path projectRoot, Path outputDirectory, List<String> log) throws IOException {
        copyFile(projectRoot.resolve("flask_app/app.py"), outputDirectory.resolve("app.py"));
        copyFile(projectRoot.resolve("flask_app/static/style.css"), outputDirectory.resolve("style.css"));
        copyFile(projectRoot.resolve("flask_app/static/script.js"), outputDirectory.resolve("script.js"));
        copyFile(projectRoot.resolve("flask_app/requirements.txt"), outputDirectory.resolve("requirements.txt"));
        Path sourceUploads = projectRoot.resolve("flask_app/static/uploads");
        Path targetUploads = outputDirectory.resolve("uploads");
        if (Files.exists(sourceUploads)) copyDirectory(sourceUploads, targetUploads);
        copyDirectory(projectRoot.resolve("flask_app/templates"), outputDirectory.resolve("templates"));
        copyDirectory(projectRoot.resolve("flask_app/static"), outputDirectory.resolve("static"));
        log.add("");
        log.add("Supporting files copied unchanged: app.py, style.css, script.js, requirements.txt, templates/, static/, uploads/");
    }

    private void copyFile(Path source, Path destination) throws IOException {
        if (!Files.exists(source)) throw new IOException("Supporting file not found: " + source);
        Files.createDirectories(destination.getParent());
        Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
    }

    private void copyDirectory(Path source, Path destination) throws IOException {
        try (var stream = Files.walk(source)) {
            for (Path path : stream.toList()) {
                Path relative = source.relativize(path);
                Path target = destination.resolve(relative);
                if (Files.isDirectory(path)) Files.createDirectories(target);
                else Files.copy(path, target, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
}
