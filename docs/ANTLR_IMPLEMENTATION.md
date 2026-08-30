# ANTLR4 Implementation Notes

## التنفيذ الفعلي

المشروع يعتمد على ANTLR4 في مرحلتي lexical analysis وsyntax analysis لكل من Python وJinja وHTML وCSS. ملفات `.g4` داخل `src/main/antlr/` هي source of truth، ويعاد توليد Java منها في كل build إلى `build/generated-src/antlr/`.

```text
.g4 grammar
  -> ANTLR4 code generation
  -> generated Lexer / Parser
  -> Parse Tree
  -> *AstBuilder (ANTLR Visitor)
  -> Existing custom AST
  -> Semantic Analysis / Evaluation / Code Generation
```

لا توجد classes يدوية باسم `PythonLexer`, `PythonParser`, `JinjaLexer`, `JinjaParser`, `HtmlLexer`, `HtmlParser`, `CssLexer`, أو `CssParser` داخل `src/main/java`.

## Python INDENT / DEDENT

Python يعتمد indentation كجزء من syntax. لذلك يعلن `PythonLexer.g4`:

```antlr
tokens { INDENT, DEDENT }
```

ثم يحتوي `@members` على:

- stack لمستويات indentation.
- queue للـtokens التي تُنشأ من `NEWLINE` واحدة.
- override لـ`nextToken()` لإرجاع `NEWLINE`, `INDENT`, `DEDENT` بالترتيب.
- `handleNewLine()` لحساب indentation وإصدار tokens المناسبة.
- flush للـ`DEDENT` المتبقية عند EOF.
- عداد `opened` لتعطيل أثر newline داخل `()`, `[]`, `{}`.

الـParser لا ينشئ indentation tokens؛ يستهلكها فقط:

```antlr
suite: NEWLINE INDENT statement+ DEDENT;
```

## Build

`build.sh` و`build.bat`:

1. ينزلان `antlr-4.13.2-complete.jar` إلى `.tools/` إذا لم يكن موجوداً.
2. يولدان Lexers أولاً ثم Parsers باستخدام `tokenVocab`.
3. يطلبان Visitor classes بواسطة `-visitor -no-listener`.
4. يجمعان generated sources مع كود المشروع.
5. يضمان ANTLR Java Runtime داخل `build/flask-jinja-compiler.jar` حتى يعمل `java -jar` أثناء regeneration من Flask.

## إثبات الاعتماد على ANTLR

بعد تشغيل test/build:

- `build/generated-src/antlr/` يحتوي الملفات المولدة من ANTLR.
- `compiler_output/antlr_info.txt` يسجل نسخة runtime ومسار AST.
- `compiler_output/tokens_python.txt` يأتي من `CommonTokenStream`/ANTLR vocabulary.
- حذف `build/generated-src/antlr/` لا يكسر المصدر؛ التشغيل التالي يعيد توليده من `.g4`.

## الفصل بين Parse Tree وAST

لا يُستخدم Parse Tree كـAST نهائي. الطبقات التالية تفصل ANTLR عن بقية المشروع:

- `PythonAstBuilder`
- `JinjaAstBuilder`
- `HtmlAstBuilder`
- `CssAstBuilder`

هذا يسمح بالإبقاء على Semantic Analyzers وEvaluator وGenerator الحاليين مع جعل Lexer/Parser معتمدين فعلياً على ANTLR4.
