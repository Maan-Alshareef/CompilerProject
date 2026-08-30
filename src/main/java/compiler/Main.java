package compiler;

import compiler.common.JsonUtil;
import compiler.common.SourceException;
import compiler.css.CssAst;
import compiler.css.CssAntlrFrontend;
import compiler.css.CssSemanticAnalyzer;
import compiler.generation.CompilerPageExtractor;
import compiler.generation.GenerationPage;
import compiler.generation.ProjectGenerator;
import compiler.html.HtmlAst;
import compiler.html.HtmlAntlrFrontend;
import compiler.html.HtmlSemanticAnalyzer;
import compiler.jinja.JinjaAst;
import compiler.jinja.JinjaAntlrFrontend;
import compiler.jinja.JinjaSemanticAnalyzer;
import compiler.python.PythonAst;
import compiler.python.PythonEvaluator;
import compiler.python.PythonAntlrFrontend;
import compiler.python.PythonSemanticAnalyzer;
import compiler.python.SymbolTable;
import compiler.semantic.SemanticIssue;
import compiler.semantic.SemanticReport;
import org.antlr.v4.runtime.RuntimeMetaData;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Complete ANTLR4 compiler pipeline:
 * app.py -> generated Python Lexer/Parser -> custom AST -> Semantic Analysis -> Context Data ->
 * generated Jinja Lexer/Parser -> custom AST -> HTML generation -> generated HTML Parser -> AST.
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        try {
            Path root = locateProjectRoot(args);
            compile(root);
        } catch (Exception exception) {
            System.err.println("COMPILATION FAILED: " + exception.getMessage());
            if (Boolean.getBoolean("compiler.debug")) exception.printStackTrace();
            System.exit(1);
        }
    }

    public static void compile(Path root) throws IOException {
        Path appPath = root.resolve("flask_app/app.py");
        Path outputDirectory = root.resolve("output");
        Path compilerOutputDirectory = root.resolve("compiler_output");
        // output/ may host a running Flask process. Do not delete the whole directory
        // during regeneration; overwrite generated/supporting files in place instead.
        Files.createDirectories(outputDirectory);
        recreateDirectory(compilerOutputDirectory);

        List<String> generationLog = new ArrayList<>();
        generationLog.add("Flask/Jinja Compiler - Generation Log");
        generationLog.add("Project root: " + root.getFileName());
        generationLog.add("Compiler run: " + OffsetDateTime.now());
        generationLog.add("ANTLR runtime: " + RuntimeMetaData.VERSION);
        generationLog.add("");
        writeAntlrInfo(compilerOutputDirectory);

        System.out.println("[1/7] Python lexical and syntax analysis");
        String pythonSource = Files.readString(appPath, StandardCharsets.UTF_8);
        PythonAntlrFrontend.Result pythonResult = new PythonAntlrFrontend().parse("flask_app/app.py", pythonSource);
        PythonAst.Program pythonAst = pythonResult.ast();
        JsonUtil.write(compilerOutputDirectory.resolve("ast_python.json"), pythonAst.toMap());
        writeTokens(compilerOutputDirectory.resolve("tokens_python.txt"), pythonResult.tokenDump());

        System.out.println("[2/7] Python data evaluation and symbol table");
        PythonEvaluator.ModuleRuntime runtime = new PythonEvaluator().evaluate(pythonAst);
        SymbolTable symbolTable = new SymbolTable(runtime.globals());
        List<SymbolTable.Symbol> symbols = symbolTable.build(pythonAst);
        String symbolText = SymbolTable.format(symbols);
        Files.writeString(compilerOutputDirectory.resolve("symbol_table.txt"), symbolText, StandardCharsets.UTF_8);

        SemanticReport applicationReport = new SemanticReport();
        applicationReport.addAll(new PythonSemanticAnalyzer("flask_app/app.py", root.resolve("flask_app"), runtime.globals()).analyze(pythonAst));

        System.out.println("[3/7] CSS lexical, syntax and semantic analysis");
        Path cssPath = root.resolve("flask_app/static/style.css");
        String cssSource = Files.readString(cssPath, StandardCharsets.UTF_8);
        CssAst.Stylesheet cssAst = new CssAntlrFrontend().parse("flask_app/static/style.css", cssSource);
        JsonUtil.write(compilerOutputDirectory.resolve("ast_css.json"), cssAst.toMap());
        applicationReport.addAll(new CssSemanticAnalyzer().analyze(cssAst));

        System.out.println("[4/7] Extracting contexts from evaluated Python AST");
        CompilerPageExtractor pageExtractor = new CompilerPageExtractor();
        List<GenerationPage> pages = pageExtractor.extract(runtime.globals());
        List<CompilerPageExtractor.TemplateCall> templateCalls = pageExtractor.scanRenderTemplateCalls(pythonAst);
        validatePageContracts(pages, templateCalls, applicationReport, generationLog);

        System.out.println("[5/7] Jinja analysis and HTML code generation");
        ProjectGenerator generator = new ProjectGenerator();
        List<ProjectGenerator.GeneratedPage> generatedPages = generator.generate(
                root, pages, outputDirectory, compilerOutputDirectory, generationLog);
        for (ProjectGenerator.GeneratedPage page : generatedPages) applicationReport.addAll(page.semanticIssues());

        System.out.println("[6/7] Semantic error demonstration samples");
        SemanticReport sampleReport = analyzeSamples(root, runtime.globals(), compilerOutputDirectory);
        writeSemanticReports(applicationReport, sampleReport, compilerOutputDirectory);

        System.out.println("[7/7] Printing AST and symbol table");
        System.out.println("\n--- Python AST ---");
        pythonAst.printTree();
        for (ProjectGenerator.GeneratedPage page : generatedPages) {
            System.out.println("\n--- Jinja AST (" + page.configuration().template() + ") ---");
            page.jinjaAst().printTree();
        }
        System.out.println("\n--- Python Symbol Table ---");
        System.out.println(symbolText);

        if (applicationReport.hasErrors()) {
            throw new IllegalStateException("Production inputs contain " + applicationReport.errorCount()
                    + " semantic error(s). See compiler_output/semantic_report.txt.");
        }

        System.out.println("Compilation completed successfully.");
        System.out.println("Generated HTML: " + outputDirectory.toAbsolutePath());
        System.out.println("Compiler artifacts: " + compilerOutputDirectory.toAbsolutePath());
        System.out.println("Demonstrated semantic errors: " + sampleReport.errorCount());
    }

    private static SemanticReport analyzeSamples(Path root, Map<String, Object> productionGlobals, Path compilerOutput) throws IOException {
        SemanticReport report = new SemanticReport();
        Path invalidPython = root.resolve("compiler_samples/invalid_python.py");
        String invalidSource = Files.readString(invalidPython, StandardCharsets.UTF_8);
        PythonAst.Program invalidAst = new PythonAntlrFrontend().parse(
                "compiler_samples/invalid_python.py", invalidSource).ast();
        PythonEvaluator.ModuleRuntime invalidRuntime = new PythonEvaluator().evaluate(invalidAst);
        report.addAll(new PythonSemanticAnalyzer("compiler_samples/invalid_python.py", root,
                invalidRuntime.globals()).analyze(invalidAst));
        JsonUtil.write(compilerOutput.resolve("sample_ast_python_invalid.json"), invalidAst.toMap());

        Path invalidTemplate = root.resolve("compiler_samples/invalid_template.jinja");
        String invalidJinjaSource = Files.readString(invalidTemplate, StandardCharsets.UTF_8);
        JinjaAst.Template invalidJinja = new JinjaAntlrFrontend().parse(
                "compiler_samples/invalid_template.jinja", invalidJinjaSource);
        Map<String, Object> sampleContext = new LinkedHashMap<>();
        Object products = productionGlobals.get("products");
        sampleContext.put("products", products);
        if (products instanceof List<?> list && !list.isEmpty()) sampleContext.put("product", list.get(0));
        report.addAll(new JinjaSemanticAnalyzer().analyze(invalidJinja, sampleContext));
        JsonUtil.write(compilerOutput.resolve("sample_ast_jinja_invalid.json"), invalidJinja.toMap());

        Path invalidHtml = root.resolve("compiler_samples/invalid_page.html");
        String invalidHtmlSource = Files.readString(invalidHtml, StandardCharsets.UTF_8);
        HtmlAst.Document invalidHtmlAst = new HtmlAntlrFrontend().parse(
                "compiler_samples/invalid_page.html", invalidHtmlSource);
        report.addAll(new HtmlSemanticAnalyzer().analyze(invalidHtmlAst));
        JsonUtil.write(compilerOutput.resolve("sample_ast_html_invalid.json"), invalidHtmlAst.toMap());

        Path invalidCss = root.resolve("compiler_samples/invalid_style.css");
        String invalidCssSource = Files.readString(invalidCss, StandardCharsets.UTF_8);
        CssAst.Stylesheet invalidCssAst = new CssAntlrFrontend().parse(
                "compiler_samples/invalid_style.css", invalidCssSource);
        report.addAll(new CssSemanticAnalyzer().analyze(invalidCssAst));
        JsonUtil.write(compilerOutput.resolve("sample_ast_css_invalid.json"), invalidCssAst.toMap());

        writeIssuesByCode(report.issues(), compilerOutput.resolve("semantic_errors"));
        return report;
    }

    private static void validatePageContracts(
            List<GenerationPage> pages,
            List<CompilerPageExtractor.TemplateCall> calls,
            SemanticReport report,
            List<String> log
    ) {
        Set<String> calledTemplates = new LinkedHashSet<>();
        for (CompilerPageExtractor.TemplateCall call : calls) {
            calledTemplates.add(call.template());
            log.add("render_template call: function=" + call.functionName() + ", template=" + call.template()
                    + ", context=" + call.contextNames() + ", line=" + call.line());
        }
        for (GenerationPage page : pages) {
            if (!calledTemplates.contains(page.template())) {
                report.add(new SemanticIssue(SemanticIssue.Severity.ERROR, "GEN_TEMPLATE_NOT_USED_BY_FLASK", "Generation",
                        "flask_app/app.py", 1, 1, "Template '" + page.template() + "' is in compiler_pages but is not used by render_template()."));
            }
        }
        Set<String> outputs = pages.stream().map(GenerationPage::output).collect(java.util.stream.Collectors.toSet());
        for (String required : List.of("index.html", "add_product.html", "edit_product.html")) {
            if (!outputs.contains(required)) {
                report.add(new SemanticIssue(SemanticIssue.Severity.ERROR, "GEN_REQUIRED_OUTPUT_MISSING", "Generation",
                        "flask_app/app.py", 1, 1, "Required generated page '" + required + "' is missing from compiler_pages."));
            }
        }
        log.add("");
    }

    private static void writeSemanticReports(SemanticReport application, SemanticReport samples, Path directory) throws IOException {
        StringBuilder text = new StringBuilder();
        text.append("SEMANTIC ANALYSIS REPORT").append(System.lineSeparator());
        text.append("========================").append(System.lineSeparator()).append(System.lineSeparator());
        text.append("A) PRODUCTION APPLICATION").append(System.lineSeparator());
        text.append("Errors: ").append(application.errorCount()).append(System.lineSeparator());
        text.append("Warnings: ").append(application.warningCount()).append(System.lineSeparator());
        if (application.issues().isEmpty()) text.append("Status: PASS - no semantic issues were found in the real application inputs.").append(System.lineSeparator());
        else for (SemanticIssue issue : application.issues()) text.append(issue).append(System.lineSeparator());

        text.append(System.lineSeparator()).append("B) ERROR-HANDLING DEMONSTRATION").append(System.lineSeparator());
        text.append("Detected errors: ").append(samples.errorCount()).append(System.lineSeparator());
        text.append("Detected warnings: ").append(samples.warningCount()).append(System.lineSeparator());
        for (SemanticIssue issue : samples.issues()) text.append(issue).append(System.lineSeparator());
        text.append(System.lineSeparator());
        text.append("Implemented semantic checks include undefined names, missing imports, out-of-range indexes, missing dictionary keys, duplicate dictionary keys, duplicate Flask routes, undefined Jinja variables, invalid Jinja attributes, non-iterable for expressions, duplicate HTML ids and duplicate CSS properties.").append(System.lineSeparator());
        Files.writeString(directory.resolve("semantic_report.txt"), text.toString(), StandardCharsets.UTF_8);

        Map<String, Object> json = new LinkedHashMap<>();
        json.put("production", Map.of(
                "errors", application.errorCount(),
                "warnings", application.warningCount(),
                "issues", application.issues().stream().map(SemanticIssue::toMap).toList()));
        json.put("demonstration", Map.of(
                "errors", samples.errorCount(),
                "warnings", samples.warningCount(),
                "issues", samples.issues().stream().map(SemanticIssue::toMap).toList()));
        JsonUtil.write(directory.resolve("semantic_report.json"), json);
    }

    private static void writeIssuesByCode(List<SemanticIssue> issues, Path directory) throws IOException {
        Files.createDirectories(directory);
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (SemanticIssue issue : issues) grouped.computeIfAbsent(issue.code(), ignored -> new ArrayList<>()).add(issue.toString());
        for (Map.Entry<String, List<String>> entry : grouped.entrySet()) {
            Files.writeString(directory.resolve(entry.getKey() + ".txt"), String.join(System.lineSeparator(), entry.getValue()) + System.lineSeparator(), StandardCharsets.UTF_8);
        }
    }

    private static void writeAntlrInfo(Path directory) throws IOException {
        String text = String.join(System.lineSeparator(),
                "ANTLR4 IMPLEMENTATION",
                "=====================",
                "Runtime version: " + RuntimeMetaData.VERSION,
                "Generated grammars: Python, Jinja, HTML, CSS",
                "Python indentation: INDENT/DEDENT are emitted by PythonLexer.g4 @members/nextToken().",
                "Parse tree conversion: generated parser -> *AstBuilder visitor -> project AST.",
                "Handwritten Lexer/Parser implementations: none in the execution path.",
                "");
        Files.writeString(directory.resolve("antlr_info.txt"), text, StandardCharsets.UTF_8);
    }

    private static void writeTokens(Path path, List<String> lines) throws IOException {
        Files.writeString(path, String.join(System.lineSeparator(), lines) + System.lineSeparator(), StandardCharsets.UTF_8);
    }

    private static Path locateProjectRoot(String[] args) {
        Path candidate = args.length > 0 ? Path.of(args[0]) : Path.of(".");
        candidate = candidate.toAbsolutePath().normalize();
        if (Files.exists(candidate.resolve("flask_app/app.py"))) return candidate;
        throw new IllegalArgumentException("Project root not found. Run the compiler from the project folder or pass its path as the first argument.");
    }

    private static void recreateDirectory(Path directory) throws IOException {
        if (Files.exists(directory)) {
            try (var stream = Files.walk(directory)) {
                for (Path path : stream.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        Files.createDirectories(directory);
    }
}
