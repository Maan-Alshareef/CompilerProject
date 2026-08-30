# مخطط AST ومسار التوليد

## المخطط العام

```mermaid
flowchart TD
    A[flask_app/app.py] --> B[PythonLexer]
    B --> C[PythonParser]
    C --> D[Python AST]
    D --> E[Python Semantic Analysis]
    D --> F[PythonEvaluator]
    F --> G[Context Data / compiler_pages]
    G --> H[JinjaLexer]
    H --> I[JinjaParser]
    I --> J[Jinja AST]
    J --> K[Jinja Semantic Analysis]
    G --> L[JinjaRenderer]
    J --> L
    L --> M[Generated HTML]
    M --> N[HtmlLexer / HtmlParser]
    N --> O[HTML AST]
    M --> P[output/*.html]
```

## Python AST مثال

```text
PythonProgram
+-- Assignment
|   +-- Name(products)
|   `-- ListLiteral
|       +-- DictLiteral(name, price, description, image)
|       `-- DictLiteral(name, price, description, image)
+-- Assignment
|   +-- Name(compiler_pages)
|   `-- ListLiteral
`-- FunctionDef(display_products)
    +-- Decorator(app.route("/"))
    `-- ReturnStatement
        `-- Call(render_template)
```

## Jinja AST مثال

```text
JinjaTemplate(index.jinja)
+-- HtmlText
+-- JinjaVariable(asset_prefix)
+-- JinjaIf(products)
|   `-- JinjaFor(product in products)
|       +-- JinjaIf(product.image)
|       +-- JinjaVariable(product.name)
|       +-- JinjaVariable(product.price)
|       `-- JinjaVariable(loop.index0)
`-- HtmlText
```

## مبدأ الـPolymorphism

كل عقدة ترث من `AstNode`، لذلك يستطيع التابع نفسه تنفيذ:

```java
node.printTree();
node.toMap();
```

من دون معرفة النوع الملموس للعقدة مسبقاً. ويقوم كل subclass بتحديد `attributes()` و`children()` الخاصة به.
