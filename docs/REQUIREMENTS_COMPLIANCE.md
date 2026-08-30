# مطابقة المشروع مع إعلان وملاحظة مشروع المترجمات 2

| المتطلب | التنفيذ في النسخة الجديدة | الحالة |
|---|---|---|
| Python Lexer/Parser | `PythonLexer.g4`/`PythonParser.g4` -> ANTLR-generated Java + `PythonAstBuilder` | مكتمل |
| Jinja Lexer/Parser | ANTLR-generated `JinjaLexer`/`JinjaParser` + `JinjaAstBuilder` | مكتمل |
| HTML Lexer/Parser | ANTLR-generated lexer/parser ثم `HtmlAstBuilder` | مكتمل |
| CSS Lexer/Parser | ANTLR-generated lexer/parser ثم `CssAstBuilder` | مكتمل |
| Python AST | عقد للجمل والتعابير والقوائم والقواميس والدوال | مكتمل |
| Jinja AST | `Variable`, `ForBlock`, `IfBlock`, `Text` مع body/else | مكتمل |
| OOP / Inheritance / Polymorphism | جميع العقد ترث من `AstNode` وتطبع/تُسلسل polymorphically | مكتمل |
| معلومات العقدة | كل عقدة تخزن `kind`, `line`, `column` | مكتمل |
| Symbol Table | scopes صحيحة لـmodule/functions، ولا تُنشأ scopes خاطئة لـif/for | مكتمل |
| خمسة أخطاء دلالية على الأقل | 12 خطأ و3 تحذيرات موثقة في Python/Jinja/HTML/CSS | مكتمل |
| تحليل Python الحقيقي | يقرأ `flask_app/app.py` وليس ملفات test مصغرة | مكتمل |
| استخراج البيانات من Python | `PythonEvaluator` يقيّم `products` و`compiler_pages` من AST | مكتمل |
| ربط Python بـJinja | كل `context` يمر إلى Jinja AST ثم Renderer | مكتمل |
| عدم استخدام Symbol Table بالتوليد | الـGenerator يستقبل Context Data فقط | مكتمل |
| توليد `index.html` | من `index.jinja` والبيانات الفعلية | مكتمل |
| توليد `add_product.html` | من `add_product.jinja` | مكتمل |
| توليد `edit_product.html` | من `edit_product.jinja` | مكتمل |
| تفاصيل المنتج | صفحة إضافية `product_details.html` | مكتمل |
| نسخ `app.py/style.css/script.js` | نسخ byte-for-byte دون تعديل | مكتمل |
| `compiler_output/ast_python.json` | يُنتج عند كل تشغيل | مكتمل |
| `compiler_output/ast_jinja.json` | يُنتج عند كل تشغيل | مكتمل |
| `semantic_report.txt` | قسم Production وقسم Samples | مكتمل |
| `generation_log.txt` | يسجل القوالب، context keys، الملفات والأحجام | مكتمل |
| إثبات ANTLR Runtime | `compiler_output/antlr_info.txt` + generated sources أثناء build | مكتمل |
| واجهات CRUD | عرض، إضافة، تفاصيل، تعديل، حذف | مكتمل |
| تنقل سلس | روابط واضحة بين الواجهات | مكتمل |
| إعادة التوليد بعد تغيير البيانات | `RUN_COMPILER.bat` يعيد بناء جميع الصفحات | مكتمل |
| اختبار عدم الـHardcoding | `CompilerSmokeTest` يغير Python data ويتحقق من HTML | مكتمل |
| تقرير نهائي ومخطط AST | `FINAL_REPORT_AR.pdf` و`AST_DIAGRAM.md` | مكتمل |
| GitHub وأسماء الأعضاء | ملف قالب جاهز للتعبئة | يحتاج بيانات المجموعة فقط |
| تسمية ZIP برقم المجموعة | يجب على الطلاب إعادة التسمية قبل التسليم | إجراء يدوي أخير |

## ملاحظات تصميمية

- التحليل الدلالي للتطبيق الفعلي يجب أن ينجح دون أخطاء، لذلك وُضعت الأخطاء التجريبية في ملفات مستقلة.
- إعادة إسناد متغير في Python لا تُعد خطأً؛ لذلك لم يُستخدم `DuplicateVariableError` بالطريقة الخاطئة الموجودة في النسخة القديمة.
- كتل `if`, `for`, `while` لا تنشئ lexical scope في Python؛ تم تصحيح هذا السلوك.
- ملفات الدعم تُحلل عند الحاجة، لكنها لا تُعاد كتابتها بواسطة الـGenerator.
- ملفات Java الخاصة بالـLexer/Parser تُولد من `.g4` في كل build؛ لا توجد نسخة handwritten بديلة في مسار التنفيذ.
- معالجة Python indentation موجودة في `PythonLexer.g4 @members`; الـParser يستهلك `INDENT/DEDENT` في `suite`.
