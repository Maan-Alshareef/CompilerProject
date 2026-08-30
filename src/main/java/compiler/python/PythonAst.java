package compiler.python;

import compiler.common.AstNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Python AST hierarchy. All concrete nodes inherit from AstNode and are
 * visited polymorphically by the semantic analyzer, evaluator and printer. */
public final class PythonAst {
    private PythonAst() {}

    public abstract static class PyNode extends AstNode {
        protected PyNode(String kind, int line, int column) { super(kind, line, column); }
    }
    public abstract static class Statement extends PyNode {
        protected Statement(String kind, int line, int column) { super(kind, line, column); }
    }
    public abstract static class Expression extends PyNode {
        protected Expression(String kind, int line, int column) { super(kind, line, column); }
        public abstract String sourceText();
    }

    public static final class Program extends PyNode {
        public final List<Statement> statements;
        public Program(List<Statement> statements) { super("PythonProgram", 1, 1); this.statements = List.copyOf(statements); }
        @Override protected List<? extends AstNode> children() { return statements; }
    }

    public record ImportItem(String name, String alias) {
        @Override public String toString() { return alias == null ? name : name + " as " + alias; }
    }

    public static final class ImportStatement extends Statement {
        public final List<ImportItem> modules;
        public ImportStatement(List<ImportItem> modules, int line, int column) {
            super("ImportStatement", line, column); this.modules = List.copyOf(modules);
        }
        @Override protected Map<String, Object> attributes() { return Map.of("modules", modules.stream().map(Object::toString).toList()); }
    }

    public static final class FromImportStatement extends Statement {
        public final String module;
        public final List<ImportItem> names;
        public FromImportStatement(String module, List<ImportItem> names, int line, int column) {
            super("FromImportStatement", line, column); this.module = module; this.names = List.copyOf(names);
        }
        @Override protected Map<String, Object> attributes() {
            Map<String, Object> map = new LinkedHashMap<>(); map.put("module", module); map.put("names", names.stream().map(Object::toString).toList()); return map;
        }
    }

    public static final class Assignment extends Statement {
        public final Expression target;
        public final Expression value;
        public Assignment(Expression target, Expression value, int line, int column) {
            super("Assignment", line, column); this.target = target; this.value = value;
        }
        @Override protected List<? extends AstNode> children() { return List.of(target, value); }
    }

    public static final class FunctionDef extends Statement {
        public final String name;
        public final List<String> parameters;
        public final List<Expression> decorators;
        public final List<Statement> body;
        public FunctionDef(String name, List<String> parameters, List<Expression> decorators, List<Statement> body, int line, int column) {
            super("FunctionDef", line, column);
            this.name = name; this.parameters = List.copyOf(parameters); this.decorators = List.copyOf(decorators); this.body = List.copyOf(body);
        }
        @Override protected Map<String, Object> attributes() { return Map.of("name", name, "parameters", parameters); }
        @Override protected List<? extends AstNode> children() {
            List<AstNode> result = new ArrayList<>(); result.addAll(decorators); result.addAll(body); return result;
        }
    }

    public static final class ReturnStatement extends Statement {
        public final Expression value;
        public ReturnStatement(Expression value, int line, int column) { super("ReturnStatement", line, column); this.value = value; }
        @Override protected List<? extends AstNode> children() { return value == null ? List.of() : List.of(value); }
    }

    public static final class IfBranch extends PyNode {
        public final Expression condition;
        public final List<Statement> body;
        public IfBranch(Expression condition, List<Statement> body, int line, int column) {
            super("IfBranch", line, column); this.condition = condition; this.body = List.copyOf(body);
        }
        @Override protected List<? extends AstNode> children() { List<AstNode> all = new ArrayList<>(); all.add(condition); all.addAll(body); return all; }
    }

    public static final class IfStatement extends Statement {
        public final IfBranch primary;
        public final List<IfBranch> elifBranches;
        public final List<Statement> elseBody;
        public IfStatement(IfBranch primary, List<IfBranch> elifBranches, List<Statement> elseBody, int line, int column) {
            super("IfStatement", line, column); this.primary = primary; this.elifBranches = List.copyOf(elifBranches); this.elseBody = List.copyOf(elseBody);
        }
        @Override protected List<? extends AstNode> children() {
            List<AstNode> all = new ArrayList<>(); all.add(primary); all.addAll(elifBranches); all.addAll(elseBody); return all;
        }
    }

    public static final class ForStatement extends Statement {
        public final String variable;
        public final Expression iterable;
        public final List<Statement> body;
        public ForStatement(String variable, Expression iterable, List<Statement> body, int line, int column) {
            super("ForStatement", line, column); this.variable = variable; this.iterable = iterable; this.body = List.copyOf(body);
        }
        @Override protected Map<String, Object> attributes() { return Map.of("variable", variable); }
        @Override protected List<? extends AstNode> children() { List<AstNode> all = new ArrayList<>(); all.add(iterable); all.addAll(body); return all; }
    }

    public static final class WhileStatement extends Statement {
        public final Expression condition;
        public final List<Statement> body;
        public WhileStatement(Expression condition, List<Statement> body, int line, int column) {
            super("WhileStatement", line, column); this.condition = condition; this.body = List.copyOf(body);
        }
        @Override protected List<? extends AstNode> children() { List<AstNode> all = new ArrayList<>(); all.add(condition); all.addAll(body); return all; }
    }

    public static final class ExpressionStatement extends Statement {
        public final Expression expression;
        public ExpressionStatement(Expression expression, int line, int column) { super("ExpressionStatement", line, column); this.expression = expression; }
        @Override protected List<? extends AstNode> children() { return List.of(expression); }
    }

    public static final class PassStatement extends Statement {
        public PassStatement(int line, int column) { super("PassStatement", line, column); }
    }

    public static final class Name extends Expression {
        public final String identifier;
        public Name(String identifier, int line, int column) { super("Name", line, column); this.identifier = identifier; }
        @Override protected Map<String, Object> attributes() { return Map.of("identifier", identifier); }
        @Override public String sourceText() { return identifier; }
    }

    public static final class Literal extends Expression {
        public final Object value;
        public Literal(Object value, int line, int column) { super("Literal", line, column); this.value = value; }
        @Override protected Map<String, Object> attributes() { Map<String, Object> map = new LinkedHashMap<>(); map.put("value", value); return map; }
        @Override public String sourceText() { return value == null ? "None" : value instanceof String ? "'" + value + "'" : String.valueOf(value); }
    }

    public static final class ListLiteral extends Expression {
        public final List<Expression> elements;
        public ListLiteral(List<Expression> elements, int line, int column) { super("ListLiteral", line, column); this.elements = List.copyOf(elements); }
        @Override protected List<? extends AstNode> children() { return elements; }
        @Override public String sourceText() { return "[" + elements.stream().map(Expression::sourceText).reduce((a,b) -> a + ", " + b).orElse("") + "]"; }
    }

    public static final class TupleLiteral extends Expression {
        public final List<Expression> elements;
        public TupleLiteral(List<Expression> elements, int line, int column) { super("TupleLiteral", line, column); this.elements = List.copyOf(elements); }
        @Override protected List<? extends AstNode> children() { return elements; }
        @Override public String sourceText() { return "(" + elements.stream().map(Expression::sourceText).reduce((a,b) -> a + ", " + b).orElse("") + ")"; }
    }

    public record DictEntry(Expression key, Expression value) {}
    public static final class DictLiteral extends Expression {
        public final List<DictEntry> entries;
        public DictLiteral(List<DictEntry> entries, int line, int column) { super("DictLiteral", line, column); this.entries = List.copyOf(entries); }
        @Override protected List<? extends AstNode> children() {
            List<AstNode> all = new ArrayList<>(); for (DictEntry entry : entries) { all.add(entry.key()); all.add(entry.value()); } return all;
        }
        @Override protected Map<String, Object> attributes() { return Map.of("entryCount", entries.size()); }
        @Override public String sourceText() { return "{...}"; }
    }

    public static final class Unary extends Expression {
        public final String operator;
        public final Expression operand;
        public Unary(String operator, Expression operand, int line, int column) { super("UnaryExpression", line, column); this.operator = operator; this.operand = operand; }
        @Override protected Map<String, Object> attributes() { return Map.of("operator", operator); }
        @Override protected List<? extends AstNode> children() { return List.of(operand); }
        @Override public String sourceText() { return operator + " " + operand.sourceText(); }
    }

    public static final class Binary extends Expression {
        public final Expression left;
        public final String operator;
        public final Expression right;
        public Binary(Expression left, String operator, Expression right, int line, int column) { super("BinaryExpression", line, column); this.left = left; this.operator = operator; this.right = right; }
        @Override protected Map<String, Object> attributes() { return Map.of("operator", operator); }
        @Override protected List<? extends AstNode> children() { return List.of(left, right); }
        @Override public String sourceText() { return left.sourceText() + " " + operator + " " + right.sourceText(); }
    }

    public static final class Attribute extends Expression {
        public final Expression target;
        public final String name;
        public Attribute(Expression target, String name, int line, int column) { super("AttributeAccess", line, column); this.target = target; this.name = name; }
        @Override protected Map<String, Object> attributes() { return Map.of("name", name); }
        @Override protected List<? extends AstNode> children() { return List.of(target); }
        @Override public String sourceText() { return target.sourceText() + "." + name; }
    }

    public static final class Subscript extends Expression {
        public final Expression target;
        public final Expression index;
        public Subscript(Expression target, Expression index, int line, int column) { super("Subscript", line, column); this.target = target; this.index = index; }
        @Override protected List<? extends AstNode> children() { return List.of(target, index); }
        @Override public String sourceText() { return target.sourceText() + "[" + index.sourceText() + "]"; }
    }

    public record KeywordArgument(String name, Expression value) {}
    public static final class Call extends Expression {
        public final Expression callee;
        public final List<Expression> arguments;
        public final List<KeywordArgument> keywordArguments;
        public Call(Expression callee, List<Expression> arguments, List<KeywordArgument> keywordArguments, int line, int column) {
            super("CallExpression", line, column); this.callee = callee; this.arguments = List.copyOf(arguments); this.keywordArguments = List.copyOf(keywordArguments);
        }
        @Override protected Map<String, Object> attributes() { return Map.of("keywords", keywordArguments.stream().map(KeywordArgument::name).toList()); }
        @Override protected List<? extends AstNode> children() {
            List<AstNode> all = new ArrayList<>(); all.add(callee); all.addAll(arguments); keywordArguments.forEach(k -> all.add(k.value())); return all;
        }
        @Override public String sourceText() { return callee.sourceText() + "(...)"; }
    }
}
