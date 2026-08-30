package compiler;

import compiler.antlr.generated.PythonLexer;
import compiler.common.SourceException;
import compiler.html.HtmlAntlrFrontend;
import compiler.python.PythonAntlrFrontend;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Integration test for the ANTLR-backed compiler.
 *
 * This test verifies that:
 *
 * 1. Python data propagates into generated HTML.
 * 2. Required output/compiler_output artifacts are created.
 * 3. Generated HTML contains no remaining Jinja syntax.
 * 4. Generated HTML can be parsed again successfully.
 * 5. Python INDENT/DEDENT handling works correctly.
 * 6. Inconsistent Python indentation is rejected.
 * 7. Production semantic analysis passes without errors.
 * 8. Semantic demonstration samples actually produce diagnostics.
 * 9. Optional ERROR/WARNING markers inside compiler_samples are
 *    verified automatically.
 * 10. Supporting files are copied byte-for-byte.
 *
 * IMPORTANT:
 *
 * Semantic error/warning counts are NOT hardcoded.
 *
 * Therefore the number of semantic errors inside compiler_samples
 * can be changed without modifying this test.
 */
public final class CompilerSmokeTest {

    /**
     * Optional semantic expectation marker.
     *
     * Examples that can appear inside compiler_samples:
     *
     * ERROR PY_UNDEFINED_NAME:
     * WARNING CSS_DUPLICATE_PROPERTY:
     *
     * The surrounding comment syntax does not matter.
     */
    private static final Pattern DIAGNOSTIC_MARKER =
            Pattern.compile(
                    "\\b(ERROR|WARNING)\\s+([A-Z][A-Z0-9_]+)\\s*:"
            );

    private CompilerSmokeTest() {
    }

    public static void main(String[] args) throws Exception {

        Path projectRoot =
                (args.length > 0
                        ? Path.of(args[0])
                        : Path.of("."))
                        .toAbsolutePath()
                        .normalize();

        Path temporary =
                Files.createTempDirectory(
                        "flask-jinja-compiler-test-"
                );

        try {

            /*
             * ============================================================
             * 1) Copy project inputs into an isolated temporary directory
             * ============================================================
             */

            copyDirectory(
                    projectRoot.resolve("flask_app"),
                    temporary.resolve("flask_app")
            );

            copyDirectory(
                    projectRoot.resolve("compiler_samples"),
                    temporary.resolve("compiler_samples")
            );

            /*
             * ============================================================
             * 2) Read optional semantic expectation markers
             * ============================================================
             *
             * Old sample files may contain no ERROR/WARNING markers.
             * That is allowed.
             *
             * New sample files may contain markers such as:
             *
             * ERROR PY_UNDEFINED_NAME:
             * WARNING HTML_IMG_MISSING_ALT:
             *
             * If markers exist, their diagnostic codes will be checked
             * automatically after compilation.
             */

            SemanticExpectations semanticExpectations =
                    readSemanticExpectations(
                            temporary.resolve("compiler_samples")
                    );

            /*
             * ============================================================
             * 3) Modify Python input to prove generation is not hardcoded
             * ============================================================
             */

            Path app =
                    temporary.resolve(
                            "flask_app/app.py"
                    );

            String source =
                    Files.readString(
                                    app,
                                    StandardCharsets.UTF_8
                            )
                            .replace(
                                    "Camera",
                                    "CompilerProbe"
                            );

            Files.writeString(
                    app,
                    source,
                    StandardCharsets.UTF_8
            );

            /*
             * ============================================================
             * 4) Execute the complete compiler pipeline
             * ============================================================
             */

            PrintStream original =
                    System.out;

            try (PrintStream silent =
                         new PrintStream(
                                 OutputStream.nullOutputStream()
                         )) {

                System.setOut(silent);

                Main.compile(temporary);

            } finally {

                System.setOut(original);
            }

            /*
             * ============================================================
             * 5) Verify required output files
             * ============================================================
             */

            assertExists(
                    temporary,
                    "output/index.html"
            );

            assertExists(
                    temporary,
                    "output/add_product.html"
            );

            assertExists(
                    temporary,
                    "output/edit_product.html"
            );

            assertExists(
                    temporary,
                    "output/product_details.html"
            );

            assertExists(
                    temporary,
                    "compiler_output/ast_python.json"
            );

            assertExists(
                    temporary,
                    "compiler_output/ast_jinja.json"
            );

            assertExists(
                    temporary,
                    "compiler_output/ast_html.json"
            );

            assertExists(
                    temporary,
                    "compiler_output/ast_css.json"
            );

            assertExists(
                    temporary,
                    "compiler_output/context_data.json"
            );

            assertExists(
                    temporary,
                    "compiler_output/semantic_report.txt"
            );

            assertExists(
                    temporary,
                    "compiler_output/semantic_report.json"
            );

            assertExists(
                    temporary,
                    "compiler_output/generation_log.txt"
            );

            assertExists(
                    temporary,
                    "compiler_output/antlr_info.txt"
            );

            assertExists(
                    temporary,
                    "compiler_output/symbol_table.txt"
            );

            assertExists(
                    temporary,
                    "compiler_output/tokens_python.txt"
            );

            assertExists(
                    temporary,
                    "output/templates/index.jinja"
            );

            assertExists(
                    temporary,
                    "output/static/style.css"
            );

            /*
             * ============================================================
             * 6) Verify Python data reached generated HTML
             * ============================================================
             */

            String indexHtml =
                    Files.readString(
                            temporary.resolve(
                                    "output/index.html"
                            ),
                            StandardCharsets.UTF_8
                    );

            require(
                    indexHtml.contains("CompilerProbe"),
                    "Generated HTML did not reflect the changed Python product data."
            );

            /*
             * ============================================================
             * 7) Verify all generated HTML pages
             * ============================================================
             *
             * Generated pages:
             *
             * - must not contain Jinja syntax
             * - must be parseable by HtmlAntlrFrontend
             */

            for (String generatedPage : new String[]{
                    "index.html",
                    "add_product.html",
                    "edit_product.html",
                    "product_details.html"
            }) {

                Path pagePath =
                        temporary
                                .resolve("output")
                                .resolve(generatedPage);

                String html =
                        Files.readString(
                                pagePath,
                                StandardCharsets.UTF_8
                        );

                require(
                        !html.contains("{{")
                                && !html.contains("{%"),
                        "Generated page still contains Jinja syntax: "
                                + generatedPage
                );

                new HtmlAntlrFrontend().parse(
                        "output/" + generatedPage,
                        html
                );
            }

            /*
             * ============================================================
             * 8) Verify ANTLR implementation proof
             * ============================================================
             */

            String antlrInfo =
                    Files.readString(
                            temporary.resolve(
                                    "compiler_output/antlr_info.txt"
                            ),
                            StandardCharsets.UTF_8
                    );

            require(
                    antlrInfo.contains(
                            "ANTLR4 IMPLEMENTATION"
                    )
                            && antlrInfo.contains(
                            "INDENT/DEDENT"
                    ),
                    "ANTLR implementation proof artifact is incomplete."
            );

            /*
             * ============================================================
             * 9) Verify generated Python tokens
             * ============================================================
             */

            String pythonTokens =
                    Files.readString(
                            temporary.resolve(
                                    "compiler_output/tokens_python.txt"
                            ),
                            StandardCharsets.UTF_8
                    );

            require(
                    pythonTokens.contains(
                            " INDENT '"
                    )
                            && pythonTokens.contains(
                            " DEDENT '"
                    ),
                    "Python ANTLR lexer did not emit both INDENT and DEDENT tokens."
            );

            /*
             * Additional indentation tests.
             */

            verifyPythonIndentationHandling();

            /*
             * ============================================================
             * 10) Read semantic report
             * ============================================================
             */

            String semantic =
                    Files.readString(
                            temporary.resolve(
                                    "compiler_output/semantic_report.txt"
                            ),
                            StandardCharsets.UTF_8
                    );

            /*
             * ============================================================
             * 11) Production application semantic analysis must pass
             * ============================================================
             */

            require(
                    semantic.contains(
                            "A) PRODUCTION APPLICATION"
                    )
                            && semantic.contains(
                            "Errors: 0"
                    ),
                    "Production semantic analysis did not pass."
            );

            /*
             * ============================================================
             * 12) Dynamic semantic demonstration verification
             * ============================================================
             *
             * No fixed values such as:
             *
             * Detected errors: 12
             *
             * or:
             *
             * Detected errors: 35
             *
             * are required.
             *
             * The real values are read directly from semantic_report.txt.
             */

            int detectedErrors =
                    extractCount(
                            semantic,
                            "Detected errors:"
                    );

            int detectedWarnings =
                    extractCount(
                            semantic,
                            "Detected warnings:"
                    );

            /*
             * Semantic demonstration samples must produce at least
             * one diagnostic.
             *
             * This keeps the smoke test meaningful.
             */

            require(
                    detectedErrors > 0
                            || detectedWarnings > 0,
                    "Semantic demonstration samples produced no diagnostics."
            );

            /*
             * ============================================================
             * 13) Verify optional ERROR diagnostic markers
             * ============================================================
             *
             * If the sample files contain markers, they are verified.
             *
             * If old sample files contain no markers, these loops are
             * simply empty and the test continues normally.
             */

            for (String code :
                    semanticExpectations.errorCodes()) {

                require(
                        semantic.contains(code),
                        "Expected semantic ERROR diagnostic "
                                + code
                                + " was not produced."
                );
            }

            /*
             * ============================================================
             * 14) Verify optional WARNING diagnostic markers
             * ============================================================
             */

            for (String code :
                    semanticExpectations.warningCodes()) {

                require(
                        semantic.contains(code),
                        "Expected semantic WARNING diagnostic "
                                + code
                                + " was not produced."
                );
            }

            /*
             * ============================================================
             * 15) Supporting files must be copied unchanged
             * ============================================================
             */

            require(
                    Files.mismatch(
                            app,
                            temporary.resolve(
                                    "output/app.py"
                            )
                    ) == -1,
                    "app.py was modified instead of being copied unchanged."
            );

            require(
                    Files.mismatch(
                            temporary.resolve(
                                    "flask_app/static/style.css"
                            ),
                            temporary.resolve(
                                    "output/style.css"
                            )
                    ) == -1,
                    "style.css was modified instead of being copied unchanged."
            );

            require(
                    Files.mismatch(
                            temporary.resolve(
                                    "flask_app/static/script.js"
                            ),
                            temporary.resolve(
                                    "output/script.js"
                            )
                    ) == -1,
                    "script.js was modified instead of being copied unchanged."
            );

            /*
             * ============================================================
             * 16) Final test result
             * ============================================================
             */

            System.out.println(
                    "ALL TESTS PASSED"
            );

            System.out.println(
                    "- Python data change propagated to generated HTML"
            );

            System.out.println(
                    "- Required output/ and compiler_output/ files exist"
            );

            System.out.println(
                    "- All generated HTML pages parsed successfully"
            );

            System.out.println(
                    "- Python INDENT/DEDENT, implicit line joining "
                            + "and bad-indentation rejection passed"
            );

            System.out.println(
                    "- Semantic samples verified dynamically: "
                            + detectedErrors
                            + " errors, "
                            + detectedWarnings
                            + " warnings"
            );

            if (!semanticExpectations.errorCodes().isEmpty()
                    || !semanticExpectations.warningCodes().isEmpty()) {

                System.out.println(
                        "- Semantic diagnostic markers from compiler_samples were verified"
                );

            } else {

                System.out.println(
                        "- Semantic samples contain no diagnostic markers; "
                                + "dynamic diagnostic-count verification was used"
                );
            }

            System.out.println(
                    "- Supporting files were copied byte-for-byte"
            );

        } finally {

            /*
             * Always remove the temporary test project.
             */

            deleteDirectory(temporary);
        }
    }

    /*
     * ================================================================
     * Python indentation verification
     * ================================================================
     */

    private static void verifyPythonIndentationHandling() {

        /*
         * Valid nested Python indentation.
         *
         * The multiline list also verifies implicit line joining.
         */

        String valid = """
                if True:
                    values = [
                        1,
                        2,
                    ]
                    if values:
                        result = 1
                result = 2
                """;

        PythonLexer lexer =
                new PythonLexer(
                        CharStreams.fromString(
                                valid,
                                "indentation_probe.py"
                        )
                );

        CommonTokenStream stream =
                new CommonTokenStream(lexer);

        stream.fill();

        long indents =
                stream
                        .getTokens()
                        .stream()
                        .filter(
                                token ->
                                        token.getType()
                                                == PythonLexer.INDENT
                        )
                        .count();

        long dedents =
                stream
                        .getTokens()
                        .stream()
                        .filter(
                                token ->
                                        token.getType()
                                                == PythonLexer.DEDENT
                        )
                        .count();

        require(
                indents == 2
                        && dedents == 2,
                "Expected exactly two INDENT and two DEDENT "
                        + "tokens in the nested indentation probe."
        );

        /*
         * The valid source must also pass the complete
         * Python ANTLR frontend.
         */

        new PythonAntlrFrontend().parse(
                "indentation_probe.py",
                valid
        );

        /*
         * Invalid indentation sample.
         */

        String invalid =
                "if True:\n"
                        + "    value = 1\n"
                        + "  broken = 2\n";

        boolean rejected =
                false;

        try {

            new PythonAntlrFrontend().parse(
                    "bad_indentation_probe.py",
                    invalid
            );

        } catch (SourceException expected) {

            rejected =
                    expected
                            .getMessage()
                            .contains(
                                    "Inconsistent indentation"
                            );
        }

        require(
                rejected,
                "Inconsistent Python indentation was not rejected "
                        + "by the ANTLR lexer."
        );
    }

    /*
     * ================================================================
     * Read optional semantic markers from compiler_samples
     * ================================================================
     *
     * This method works with BOTH:
     *
     * 1) Old samples without markers.
     * 2) Extended samples with markers.
     *
     * Example markers:
     *
     * ERROR PY_UNDEFINED_NAME:
     * WARNING JINJA_SHADOWED_VARIABLE:
     * ERROR HTML_DUPLICATE_ID:
     * WARNING CSS_DUPLICATE_PROPERTY:
     */

    private static SemanticExpectations readSemanticExpectations(
            Path samplesDirectory
    ) throws Exception {

        Set<String> errorCodes =
                new LinkedHashSet<>();

        Set<String> warningCodes =
                new LinkedHashSet<>();

        require(
                Files.exists(samplesDirectory),
                "Missing compiler_samples directory: "
                        + samplesDirectory
        );

        try (var stream =
                     Files.walk(samplesDirectory)) {

            for (Path file :
                    stream
                            .filter(Files::isRegularFile)
                            .sorted()
                            .toList()) {

                String content =
                        Files.readString(
                                file,
                                StandardCharsets.UTF_8
                        );

                Matcher matcher =
                        DIAGNOSTIC_MARKER.matcher(
                                content
                        );

                while (matcher.find()) {

                    String severity =
                            matcher.group(1);

                    String code =
                            matcher.group(2);

                    if ("ERROR".equals(severity)) {

                        errorCodes.add(code);

                    } else if ("WARNING".equals(severity)) {

                        warningCodes.add(code);
                    }
                }
            }
        }

        /*
         * IMPORTANT:
         *
         * We DO NOT require markers to exist.
         *
         * Therefore old compiler_samples files work normally.
         */

        return new SemanticExpectations(
                errorCodes,
                warningCodes
        );
    }

    /*
     * ================================================================
     * Extract a dynamic number from semantic_report.txt
     * ================================================================
     *
     * Example:
     *
     * Detected errors: 35
     *
     * Returns:
     *
     * 35
     */

    private static int extractCount(
            String report,
            String label
    ) {

        Pattern pattern =
                Pattern.compile(
                        Pattern.quote(label)
                                + "\\s*(\\d+)"
                );

        Matcher matcher =
                pattern.matcher(
                        report
                );

        require(
                matcher.find(),
                "Missing semantic report counter: "
                        + label
        );

        return Integer.parseInt(
                matcher.group(1)
        );
    }

    /*
     * ================================================================
     * Required-file verification helper
     * ================================================================
     */

    private static void assertExists(
            Path root,
            String relative
    ) {

        require(
                Files.exists(
                        root.resolve(relative)
                ),
                "Missing required file: "
                        + relative
        );
    }

    /*
     * ================================================================
     * Simple assertion helper
     * ================================================================
     */

    private static void require(
            boolean condition,
            String message
    ) {

        if (!condition) {

            throw new AssertionError(
                    message
            );
        }
    }

    /*
     * ================================================================
     * Recursive directory-copy helper
     * ================================================================
     */

    private static void copyDirectory(
            Path source,
            Path destination
    ) throws Exception {

        require(
                Files.exists(source),
                "Missing directory required by smoke test: "
                        + source
        );

        try (var stream =
                     Files.walk(source)) {

            for (Path path :
                    stream.toList()) {

                Path target =
                        destination.resolve(
                                source.relativize(path)
                        );

                if (Files.isDirectory(path)) {

                    Files.createDirectories(
                            target
                    );

                } else {

                    Files.copy(
                            path,
                            target,
                            StandardCopyOption.REPLACE_EXISTING
                    );
                }
            }
        }
    }

    /*
     * ================================================================
     * Recursive temporary-directory cleanup
     * ================================================================
     */

    private static void deleteDirectory(
            Path directory
    ) throws Exception {

        if (!Files.exists(directory)) {
            return;
        }

        try (var stream =
                     Files.walk(directory)) {

            for (Path path :
                    stream
                            .sorted(
                                    Comparator.reverseOrder()
                            )
                            .toList()) {

                Files.deleteIfExists(
                        path
                );
            }
        }
    }

    /*
     * ================================================================
     * Immutable semantic expectations container
     * ================================================================
     */

    private record SemanticExpectations(
            Set<String> errorCodes,
            Set<String> warningCodes
    ) {
    }
}