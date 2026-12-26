# Flask & Jinja compiler

A Java 17 compiler for a teaching subset of Python, Jinja, HTML and CSS. It reads a Flask product catalog, extracts the data used by templates, generates HTML and validates the generated pages. You can inspect the tokens, syntax trees, symbol table and diagnostics at each stage.

[Arabic report](docs/FINAL_REPORT_AR.md) · [PDF](docs/FINAL_REPORT_AR.pdf) · [AST diagrams](docs/AST_DIAGRAM.md) · [Grammar notes](docs/ANTLR_IMPLEMENTATION.md)

```mermaid
flowchart LR
  P[Python source] --> A[ANTLR parsers and ASTs]
  A --> S[Symbols and context]
  S --> R[Render Jinja templates]
  J[Jinja templates] --> R
  R --> H[Generated HTML]
  H --> V[HTML analysis]
  C[CSS source] --> D[CSS analysis]
  V --> T[Diagnostic report]
  D --> T
  A --> T
```

## Run the compiler

Start in the repository root with a **JDK 17 or newer**. Check that `java`, `javac` and `jar` are on your path. The build downloads ANTLR 4.13.2 into `.tools/` on first use. Bash builds use `curl` or `wget`. You need Python 3.10+ with pip and venv only to serve the Flask application.

| Task | Windows PowerShell | Linux / macOS |
| --- | --- | --- |
| Build and generate the site | `.\RUN_COMPILER.bat` | `./run_compiler.sh` |
| Run the integration test | `.\TEST_PROJECT.bat` | `./test_project.sh` |
| Serve the generated app | `.\RUN_GENERATED_APP.bat` | `./run_generated_app.sh` |
| Serve the original app | `.\RUN_FLASK.bat` | `./run_flask.sh` |

If you downloaded a ZIP on Linux or macOS, run `chmod +x ./*.sh` first. Both Flask apps use the development server. Run one at a time and open the address printed in the terminal. Stop it with **Ctrl+C**.

## Follow one change

1. Open [flask_app/app.py](flask_app/app.py) and change a product name in the sample data.
2. Run the compiler. Inspect [context_data.json](compiler_output/context_data.json) and [index.html](output/index.html) for the updated name.
3. Compare [the Python AST](compiler_output/ast_python.json) and [the symbol table](compiler_output/symbol_table.txt) with the source.
4. Run the integration test and look for `ALL TESTS PASSED`.

Edit source files under `flask_app/`. Compilation recreates `compiler_output/` and refreshes generated files under `output/`. Save any work you want to keep elsewhere before regenerating.

## Read the test results

[The semantic report](compiler_output/semantic_report.txt) separates the catalog from deliberately invalid examples in [compiler_samples](compiler_samples/). The checked-in catalog reports zero errors and zero warnings. The negative examples produce **13 errors and 3 warnings**. The test also checks indentation, data propagation, generated HTML and copied files.

| Path | What to explore |
| --- | --- |
| [src/main/antlr](src/main/antlr/) | Four lexer/parser pairs |
| [Main.java](src/main/java/compiler/Main.java) | Compilation order and artifact generation |
| [compiler](src/main/java/compiler/) | AST builders, visitors, semantic checks and page generation |
| [CompilerSmokeTest.java](src/test/java/compiler/CompilerSmokeTest.java) | Integration checks using a temporary project |
| [docs](docs/) | Arabic reports and implementation notes |

To isolate a build issue, run `.\build.bat` or `./build.sh` and then `java -jar build/flask-jinja-compiler.jar` from the project root.
