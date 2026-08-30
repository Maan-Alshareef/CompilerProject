# دليل المقابلة العملية

## كيف تشرح المشروع خلال دقيقتين؟

المشروع يقرأ `app.py`، يمرره أولاً إلى `PythonLexer` و`PythonParser` المولدين فعلياً بواسطة ANTLR4، ثم يحول Parse Tree إلى Python AST بواسطة `PythonAstBuilder` ويفحص الأخطاء الدلالية. بعد ذلك يقيّم الجزء الآمن المسؤول عن البيانات فقط ليستخرج `products` و`compiler_pages`. لكل صفحة يقرأ قالب Jinja، يبني Jinja AST متداخلة، يفحص أن المتغيرات والخصائص موجودة في الـContext، ثم ينفذ الـRenderer ويكتب HTML داخل `output/`. بعد التوليد يحلل HTML الناتج مرة ثانية ويبني HTML AST. كما يحلل CSS ويبني CSS AST، ويكتب كل تقارير المراحل داخل `compiler_output/`.

## أين يتم استخراج المنتجات؟

```text
flask_app/app.py -> products
PythonParser -> ListLiteral/DictLiteral
PythonEvaluator -> List<Map<String,Object>>
compiler_pages[index].context.products -> JinjaRenderer
```

لا توجد قائمة منتجات ثابتة داخل Java.

## ما دور `compiler_pages`؟

هو عقد بين Python والـGenerator، ويحتوي لكل صفحة على:

```python
{
    "template": "index.jinja",
    "output": "index.html",
    "context": {"products": products, ...}
}
```

إضافة صفحة جديدة لا تتطلب تعديل Java؛ يكفي إضافة قالب وإدخال جديد إلى `compiler_pages`.

## لماذا لا يُستخدم Symbol Table في التوليد؟

الـSymbol Table خاص بفحص التعريفات والـscopes أثناء Semantic Analysis. التوليد يحتاج القيم الفعلية، لذلك يأخذ `Context Data` الناتجة من `PythonEvaluator` مباشرة.

## كيف تثبت أن Jinja AST صحيحة؟

عقدة `JinjaFor` تحتوي `body` فعلياً، وعقدة `JinjaIf` تحتوي `body` و`elseBody`. يمكن رؤية ذلك في `ast_jinja.json` وفي الطباعة على Console. هذه كانت مشكلة أساسية في النسخة القديمة.

## ما الأخطاء الدلالية المنفذة؟

Python:

1. اسم غير معرّف.
2. import غير موجود.
3. index خارج حدود list.
4. key غير موجود في dict.
5. key مكرر في dict.
6. Flask route مكرر.
7. parameter مكرر داخل function.

Jinja/HTML/CSS:

1. متغير Jinja غير موجود في Context.
2. attribute/key غير موجود.
3. تعبير `for` غير قابل للتكرار.
4. shadowing تحذيري لمتغير loop.
5. HTML id مكرر.
6. صورة HTML بلا `alt` تحذير.
7. CSS property مكررة تحذير.

## لماذا إعادة إسناد متغير ليست DuplicateVariableError؟

لأن Python تسمح قانونياً بـ:

```python
x = 1
x = 2
```

اعتبار ذلك خطأ كان غير صحيح. التكرار الحقيقي يُفحص في parameters, dictionary keys وFlask routes.

## كيف تتعامل مع Scopes؟

- Module scope.
- Function scope.
- `if`, `for`, `while` لا تنشئ lexical scopes جديدة في Python.
- loop variable يبقى في scope الحالي كما يحدث في Python.

## كيف تختبر المشروع؟

`TEST_PROJECT.bat` يبني المشروع وينفذ integration test. الاختبار يغير بيانات Python في نسخة مؤقتة، يعيد التوليد، ويتأكد من تغير HTML ومن وجود المخرجات المطلوبة ونسخ ملفات الدعم دون تعديل.

## ما الفرق بين الخرج الثابت وتطبيق Flask؟

- `output/*.html`: snapshots مولدة بواسطة المترجم من الـContext وقت التشغيل.
- Flask: يستخدم `render_template()` عند كل request لإنتاج HTML ديناميكي.
- بعد تغيير البيانات الدائمة في `app.py` يجب إعادة تشغيل المترجم لتحديث snapshots.

## سؤال متوقع: هل تنفذون Python كاملاً؟

لا. المشروع يطبق Python subset محدداً ومناسباً للتطبيق: imports, assignments, lists, dictionaries, functions, decorators, calls, attributes, indexes, conditions, loops وreturns. تنفيذ Python كاملاً خارج نطاق مشروع المادة.

## سؤال متوقع: أين ملفات الـGrammar؟

داخل `src/main/antlr/`، وهناك ثمانية ملفات Lexer/Parser لـPython, Jinja, HTML, CSS. هذه الملفات ليست توثيقاً فقط؛ `build.sh`/`build.bat` يشغّلان ANTLR4 عليها في كل build ويولدان Java داخل `build/generated-src/antlr/`. لا توجد Lexers/Parsers مكتوبة يدوياً في مسار التنفيذ.


## سؤال متوقع: كيف عالجتم `INDENT` و`DEDENT` في Python؟

داخل `PythonLexer.g4` يوجد `@members` يحفظ stack لمستويات indentation ويعمل override لـ`nextToken()`. عند كل `NEWLINE` يحسب indentation للسطر التالي، فيصدر `INDENT` عند الزيادة وواحداً أو أكثر من `DEDENT` عند النقصان. كما يتتبع `opened` حتى يتجاهل `NEWLINE` داخل `()`, `[]`, `{}`. الـParser لا يولد هذه الرموز؛ قاعدة `suite` تستهلكها بالشكل:

```antlr
suite: NEWLINE INDENT statement+ DEDENT;
```

## سؤال متوقع: كيف تثبتون أن ANTLR مستخدم فعلاً؟

1. احذف `build/generated-src/antlr/` إن كان موجوداً.
2. شغّل `TEST_PROJECT.bat` أو `./test_project.sh`.
3. سيشغّل build ملف `antlr-4.13.2-complete.jar` على ملفات `.g4` ويعيد توليد Java.
4. افحص `compiler_output/antlr_info.txt` و`generation_log.txt`.
5. ابحث في `src/main/java`: ستجد Frontends وAstBuilders فقط، وليس `PythonLexer.java` أو `PythonParser.java` handwritten.

## إثبات المزامنة التلقائية بعد Add / Edit / Delete

عند إضافة أو تعديل أو حذف منتج من Flask، لا تبقى البيانات في الذاكرة فقط. يستدعي التطبيق `sync_generated_output()` التي تقوم بمرحلتين:

1. `persist_products_to_source()` تحفظ قائمة `products` الجديدة داخل القسم المحدد في `flask_app/app.py`.
2. `regenerate_static_output()` تشغّل Compiler JAR تلقائياً، فيعيد تحليل `app.py` وبناء Python AST واستخراج Context وتحليل Jinja ثم إعادة إنشاء `output/index.html` وباقي ملفات `compiler_output`.

لإثبات ذلك في المقابلة: شغّل `RUN_GENERATED_APP.bat`، أضف منتجاً من المتصفح، ثم افتح `output/index.html` وابحث عن اسم المنتج الجديد. ستجده دون الحاجة إلى تشغيل `RUN_COMPILER.bat` يدوياً. ويمكن تشغيل `RUN_COMPILER.bat` يدوياً في أي وقت أيضاً.
