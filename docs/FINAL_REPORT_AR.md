---
title: "التقرير النهائي لمشروع المترجمات 2"
subtitle: "Flask / Jinja Code Generation Compiler"
lang: ar
date: "المترجمات 2 - العام الدراسي 2025/2026"
---

# بيانات المشروع

**المقرر:** المترجمات 2  
**العام الدراسي:** 2025/2026  
**رقم المجموعة:** [يُكتب هنا]  
**أعضاء المجموعة:** [تُكتب الأسماء هنا]  
**رابط GitHub:** [يُكتب هنا]

# 1. الملخص التنفيذي

يطبق المشروع مسار مترجم مصغر لتطبيق ويب مبني باستخدام Python Flask وقوالب Jinja وHTML وCSS. تبدأ العملية بقراءة ملف `app.py` الحقيقي، ثم تمريره إلى Lexer وParser مولدين من قواعد ANTLR4 لبناء Parse Tree، وبعدها يحول `PythonAstBuilder` الشجرة إلى Python AST. بعد ذلك تنفذ مرحلة التحليل الدلالي وتُبنى Symbol Table، ثم يقيّم المترجم الجزء الآمن المسؤول عن تعريف البيانات لاستخراج قائمة المنتجات وتعريفات الصفحات الموجودة في `compiler_pages`.

لكل صفحة، يقرأ المترجم قالب Jinja الموافق، ويبني Jinja AST متداخلة تمثل المتغيرات والحلقات والشروط. بعد التحقق من توافق متغيرات القالب مع الـContext القادم من Python، ينفذ الـRenderer ويكتب HTML نهائياً. يُحلل HTML الناتج أيضاً لبناء HTML AST، بينما يمر `style.css` عبر CSS Lexer وCSS Parser لبناء CSS AST. تحفظ جميع المخرجات المرحلية والتقارير في `compiler_output/`، وتحفظ صفحات التشغيل النهائية في `output/`.

الفرق الأساسي عن النسخة السابقة هو إزالة البيانات الثابتة من الـGenerator وربط Python AST وJinja AST فعلياً ضمن pipeline واحدة قابلة للاختبار.

# 2. أهداف المشروع

1. تطبيق مراحل Lexer, Parser, AST, Semantic Analysis وCode Generation عملياً.
2. دعم subset واضح من Python المستخدم في تطبيق Flask.
3. بناء Python AST وJinja AST باستخدام OOP, Inheritance وPolymorphism.
4. نقل البيانات من Python إلى Jinja عبر Context Data حقيقية.
5. توليد صفحات HTML قابلة للفتح والعمل مع ملفات التصميم.
6. معالجة أكثر من خمسة أنواع من الأخطاء الدلالية.
7. توفير واجهات عرض وإضافة وتفاصيل وتعديل وحذف المنتجات.
8. طباعة الأشجار وجدول الرموز وتصديرهما إلى ملفات قابلة للفحص.

# 3. المتطلبات التي تم تنفيذها

| المتطلب | النتيجة |
|---|---|
| Python Lexer/Parser | منفذ |
| Jinja Lexer/Parser | منفذ |
| HTML Lexer/Parser | منفذ |
| CSS Lexer/Parser | منفذ |
| Python AST | منفذة ومصدرة JSON |
| Jinja AST | منفذة ومصدرة JSON |
| OOP/Inheritance/Polymorphism | مطبقة في جميع AST nodes |
| line/column لكل عقدة | متوفر |
| خمسة أخطاء دلالية أو أكثر | 12 errors و3 warnings موثقة |
| Code Generation مترابط | Python Context -> Jinja AST -> HTML |
| واجهات CRUD | عرض/إضافة/تفاصيل/تعديل/حذف |
| طباعة AST وSymbol Table | Console وملفات |
| output/ المطلوب | متوفر |
| compiler_output/ المطلوب | متوفر |

# 4. البنية العامة

```text
app.py
  -> ANTLR-generated PythonLexer
  -> ANTLR-generated PythonParser
  -> PythonAstBuilder Visitor
  -> Python AST
  -> Python Semantic Analysis
  -> PythonEvaluator
  -> Context Data
  -> ANTLR-generated JinjaLexer
  -> ANTLR-generated JinjaParser
  -> JinjaAstBuilder Visitor
  -> Jinja AST
  -> Jinja Semantic Analysis
  -> JinjaRenderer
  -> HTML
  -> ANTLR-generated HtmlLexer / HtmlParser
  -> HtmlAstBuilder
  -> output/*.html
```

الـSymbol Table لا تدخل إلى الـGenerator. دورها ينتهي في التحليل الدلالي، بينما يستخدم الـGenerator القيم الفعلية في Context Data.

# 5. ملفات الدخل

## 5.1 ملف Python

```text
flask_app/app.py
```

يحتوي على:

- imports الخاصة بـFlask وWerkzeug وos.
- إعداد التطبيق.
- قائمة `products`.
- قائمة `compiler_pages` التي تربط القوالب بالمخرجات والـContexts.
- routes الخاصة بواجهات CRUD.
- استدعاءات `render_template()`.

## 5.2 قوالب Jinja

```text
flask_app/templates/index.jinja
flask_app/templates/add_product.jinja
flask_app/templates/edit_product.jinja
flask_app/templates/product_details.jinja
```

تستخدم القوالب المتغيرات والحلقات والشروط، مثل:

```jinja2
{% for product in products %}
    <h2>{{ product.name }}</h2>
{% endfor %}
```

## 5.3 ملفات الواجهة

```text
flask_app/static/style.css
flask_app/static/script.js
```

CSS يخضع للتحليل وبناء AST، لكنه يُنسخ إلى الخرج دون إعادة كتابة. JavaScript اختياري ويُنسخ كما هو.

# 6. Python Lexer باستخدام ANTLR4

يُولد `PythonLexer` من `src/main/antlr/PythonLexer.g4` بواسطة ANTLR4 في كل build، ويحوّل النص إلى Tokens مع حفظ رقم السطر والعمود. يدعم:

- Keywords: `def`, `return`, `if`, `elif`, `else`, `for`, `in`, `while`, `from`, `import`, `as`, `pass`.
- Literals: strings, integers, decimals, booleans و`None`.
- Operators: arithmetic, comparison, boolean operators وassignment.
- Delimiters: parentheses, brackets, braces, comma, dot وcolon.
- `INDENT` و`DEDENT` لتمثيل indentation. يتم توليدهما داخل `@members` باستخدام stack وoverride لـ`nextToken()`.
- تجاهل comments والفراغات غير المهمة.
- تعطيل أثر newline داخل list/dict/call متعددة الأسطر عبر عداد `opened` للأقواس.

# 6.1 معالجة INDENT/DEDENT

تُعالج indentation في الـLexer، وليس في الـParser. يحتوي `PythonLexer.g4` على `@members` مع stack لمستويات indentation. قاعدة `NEWLINE` تستدعي `handleNewLine()` التي تصدر `INDENT` عند زيادة العمق و`DEDENT` عند الرجوع إلى مستوى سابق، وتكشف indentation غير المتسق. عند EOF تُصدر DEDENTs المتبقية. قاعدة الـParser المقابلة هي:

```antlr
suite: NEWLINE INDENT statement+ DEDENT;
```

وهذا يبقي مسؤولية tokenization داخل الـLexer ومسؤولية syntax داخل الـParser.

# 7. Python Parser وAST

يُولد `PythonParser` من `PythonParser.g4` بواسطة ANTLR4، ويطبق precedence عبر طبقات قواعد `orExpression`, `andExpression`, `comparison`, `additive`, `multiplicative`, `unary`. بعد parsing يحول `PythonAstBuilder` الـParse Tree إلى الـAST المخصص للمشروع باستخدام Visitor. يدعم تراكيب Flask المستخدمة فعلياً:

- import/from-import.
- assignments.
- list/dict/tuple literals.
- function definitions وparameters.
- decorators مثل `@app.route(...)`.
- `if`, `elif`, `else`, `for`, `while`.
- `return` وexpression statements.
- function calls وkeyword arguments.
- attribute access وsubscript/index access.

جميع العقد ترث من:

```java
AstNode
  -> PythonAst.PyNode
      -> Statement
      -> Expression
```

كل عقدة تخزن `kind`, `line`, `column` وتطبق `attributes()` و`children()`. وبسبب الـPolymorphism يمكن طباعة أي شجرة أو تحويلها إلى JSON من خلال التابعين نفسيهما.

# 8. Symbol Table والـScopes

تُبنى Symbol Table من Python AST، وتسجل:

- imports.
- variables.
- functions.
- parameters.
- loop variables.
- scope والـline لكل symbol.

تم تصحيح نقطة مهمة: كتل `if`, `for`, `while` لا تنشئ lexical scope جديداً في Python. الـscope الجديد يُنشأ عند دخول function فقط.

لا يُعتبر إعادة الإسناد خطأً:

```python
x = 1
x = 2
```

لأن ذلك قانوني في Python.

# 9. Python Semantic Analysis

ينفذ `PythonSemanticAnalyzer` الفحوص التالية:

1. `PY_UNDEFINED_NAME`: استخدام اسم غير معرف.
2. `PY_MISSING_IMPORT`: import لا يمكن حله.
3. `PY_INDEX_OUT_OF_RANGE`: index ثابت خارج حدود list معلومة.
4. `PY_MISSING_DICT_KEY`: الوصول إلى key غير موجود.
5. `PY_DUPLICATE_DICT_KEY`: تكرار key داخل dict literal.
6. `PY_DUPLICATE_ROUTE`: تكرار Flask route نفسه.
7. Duplicate parameter داخل function.
8. Invalid dictionary attribute عند إمكان استنتاج schema.

يجب أن يمر `app.py` الحقيقي دون أخطاء. ملفات `compiler_samples/` مخصصة لإثبات معالجة الأخطاء ولا تدخل في التطبيق النهائي.

# 10. استخراج Context Data

يقيم `PythonEvaluator` subset بيانات آمنة فقط، ولا ينفذ Python عشوائياً. يدعم literals, lists, dictionaries, references, indexes وبعض العمليات البسيطة.

المتغير المركزي هو:

```python
compiler_pages = [
    {
        "template": "index.jinja",
        "output": "index.html",
        "context": {"products": products, ...}
    }
]
```

هذه البنية تجعل إضافة صفحة جديدة data-driven بدلاً من تعديل Java. كما يفحص المترجم أن القالب موجود أيضاً في أحد استدعاءات `render_template()` داخل Flask.

# 11. Jinja Lexer وParser

يُولد `JinjaLexer` و`JinjaParser` بواسطة ANTLR4 من ملفات `.g4`. يقسم الـLexer القالب إلى:

- HTML/Text.
- `{{ variable }}`.
- `{% block %}`.
- comments.

يبني `JinjaParser` Parse Tree متداخلة، ثم يحولها `JinjaAstBuilder` إلى عقد AST:

- `JinjaTemplate`.
- `HtmlText`.
- `JinjaVariable`.
- `JinjaFor` مع `body` و`elseBody`.
- `JinjaIf` مع `body` و`elseBody`.

وجود body الحقيقي داخل `JinjaFor` و`JinjaIf` ضروري للتوليد وللـscopes، ويعالج الخلل الموجود في النسخة القديمة التي كانت تنشئ end nodes منفصلة.

# 12. Jinja Expression Engine

يدعم محرك التعابير:

- names.
- dotted attributes مثل `product.name`.
- string/integer indexes.
- `and`, `or`, `not`.
- comparisons و`in`.
- `loop.index0`, `loop.index`, `loop.first`, `loop.last`, `loop.length`.

لا يسمح بتنفيذ functions عشوائية داخل القالب، ما يجعل التوليد deterministic وآمناً. تحليل syntax للتعابير نفسه يستخدم `JinjaParser.expressionOnly()` المولد بواسطة ANTLR4؛ لا يوجد expression parser handwritten موازٍ.

# 13. Jinja Semantic Analysis

يفحص `JinjaSemanticAnalyzer`:

1. وجود root variable في الـContext.
2. وجود attribute/key داخل object schema.
3. قابلية تعبير `for` للتكرار.
4. shadowing لمتغير loop كتحذير.
5. صحة expression syntax.

يُستنتج schema للعنصر من أول عنصر في قائمة Python، لذلك `product.name` و`product.price` يُفحصان اعتماداً على البيانات الفعلية لا على قائمة attributes ثابتة داخل Java.

# 14. Code Generation

ينفذ `JinjaRenderer` الشجرة recursively:

- `Text`: ينسخ كما هو.
- `Variable`: يقيم التعبير ويطبق HTML escaping.
- `If`: يختار body أو elseBody.
- `For`: يكرر body ويضيف `loop` context.

ثم يكتب الملفات:

```text
output/index.html
output/add_product.html
output/edit_product.html
output/product_details.html
```

لا يحتوي الـGenerator على أسماء منتجات أو HTML cards ثابتة.

# 15. HTML وCSS

بعد التوليد، يحلل `HtmlLexer` و`HtmlParser` الصفحات النهائية، ويبنيان عقد:

- Document.
- Element.
- Text.
- Comment.
- Doctype.

تخزن عقدة Element اسم الوسم، attributes والأبناء. ويكشف التحليل الدلالي duplicate HTML ids وصوراً بلا `alt`.

يحلل `CssLexer` و`CssParser` selectors وdeclarations ويبنيان CSS AST. ويكشف `CssSemanticAnalyzer` تكرار property داخل rule.

# 16. ملفات الخرج

## 16.1 output

يحتوي على صفحات HTML المولدة والملفات الداعمة المنسوخة. تُنسخ الملفات التالية byte-for-byte:

- `app.py`.
- `style.css`.
- `script.js`.
- `requirements.txt`.
- templates/static/uploads.

## 16.2 compiler_output

- `ast_python.json`: Python AST.
- `ast_jinja.json`: جميع Jinja ASTs.
- `ast_html.json`: HTML AST لكل صفحة مولدة.
- `ast_css.json`: CSS AST.
- `context_data.json`: الـContexts المستخدمة.
- `symbol_table.txt`: جدول الرموز.
- `semantic_report.txt`: تقرير Production وSamples.
- `generation_log.txt`: سجل التوليد.
- `tokens_python.txt`: Tokens الصادرة من ANTLR Python Lexer.
- `antlr_info.txt`: نسخة ANTLR والـgrammars ومسار Parse Tree -> AST المستخدم وقت التشغيل.

# 17. واجهات Flask

يوفر التطبيق:

- عرض المنتجات في `/`.
- إضافة منتج في `/add`.
- تعديل المنتج في `/edit/<index>`.
- تفاصيل المنتج في `/product/<index>`.
- حذف المنتج في `/delete/<index>`.

بعد أي إضافة أو تعديل أثناء تشغيل Flask، يحدث render ديناميكي عند redirect إلى الصفحة المناسبة. أما تحديث snapshots داخل `output/` فيتطلب إعادة تشغيل المترجم بعد تعديل البيانات الدائمة في `app.py`.

# 18. الاختبارات

يوفر المشروع Integration Test مستقلاً بلا JUnit:

```text
src/test/java/compiler/CompilerSmokeTest.java
```

الاختبار:

1. ينسخ ملفات الدخل إلى مجلد مؤقت.
2. يغير منتجاً داخل Python source.
3. يشغل pipeline كاملة.
4. يتحقق من انتقال التغيير إلى HTML.
5. يتحقق من غياب Jinja syntax من الخرج.
6. يعيد تحليل HTML الناتج.
7. يتحقق من وجود الملفات المطلوبة.
8. يتحقق أن ملفات الدعم نُسخت دون تعديل.
9. تشغّل عينات HTML وCSS غير صحيحة لإثبات اكتشاف duplicate ids وduplicate properties.

النتيجة المتوقعة:

```text
ALL TESTS PASSED
```

# 19. طريقة التشغيل

## Windows

```text
TEST_PROJECT.bat
RUN_COMPILER.bat
RUN_GENERATED_APP.bat
```

يمكن استخدام `RUN_FLASK.bat` لتشغيل ملفات الدخل الأصلية، بينما يشغل `RUN_GENERATED_APP.bat` الحزمة الموجودة داخل `output/` لإثبات أن الأجزاء المنسوخة والمولدة تعمل معاً.

## Linux/macOS

```bash
./test_project.sh
./run_compiler.sh
./run_generated_app.sh
```

بعد تشغيل Flask:

```text
http://127.0.0.1:5000/
```

# 20. القيود والقرارات التصميمية

- المشروع لا ينفذ لغة Python كاملة؛ بل subset مناسباً لتطبيق Flask الحالي.
- بيانات Flask مخزنة في الذاكرة لأغراض المشروع الجامعي، ولا توجد قاعدة بيانات.
- الـGenerator لا ينفذ arbitrary Python أو arbitrary Jinja functions لأسباب الأمان وقابلية الاختبار.
- ملفات `.g4` هي التنفيذ النحوي الفعلي؛ `build.sh`/`build.bat` يولدان منها Java بواسطة ANTLR4 في كل build.
- يُنزّل ANTLR Complete JAR تلقائياً لأول build ثم يُضمّن Java Runtime داخل Compiler JAR الناتج.
- الصفحات الثابتة snapshots؛ يجب إعادة التوليد بعد تغيير مصدر البيانات الدائم.

# 21. الخلاصة

تحقق النسخة الجديدة الربط المطلوب بين Python وJinja بصورة فعلية. بيانات المنتجات تُستخرج من Python AST، وتنتقل عبر Context Data إلى Jinja AST، ثم تنتج ملفات HTML حقيقية. كما توفر المشروع تقارير AST وSemantic Analysis وGeneration Log وSymbol Table، وتنفذ واجهات CRUD واختباراً يثبت أن التوليد يعتمد على المدخلات وليس على بيانات hardcoded.
