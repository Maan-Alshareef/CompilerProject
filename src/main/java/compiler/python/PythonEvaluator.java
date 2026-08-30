package compiler.python;

import compiler.python.PythonAst.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Evaluates the data-oriented subset of the Python AST. It intentionally does
 * not execute arbitrary Python or Flask code; it evaluates module constants,
 * lists, dictionaries and references used to build compiler_pages contexts. */
public final class PythonEvaluator {
    public record UnknownValue(String expression) {
        @Override public String toString() { return "<unknown:" + expression + ">"; }
    }
    public record FunctionValue(String name) {
        @Override public String toString() { return "<function:" + name + ">"; }
    }

    public static final class ModuleRuntime {
        private final Map<String, Object> globals;
        private final List<String> notes;
        private ModuleRuntime(Map<String, Object> globals, List<String> notes) {
            this.globals = Map.copyOf(globals);
            this.notes = List.copyOf(notes);
        }
        public Map<String, Object> globals() { return globals; }
        public List<String> notes() { return notes; }
        public Object get(String name) { return globals.get(name); }
    }

    private final Map<String, Object> globals = new LinkedHashMap<>();
    private final List<String> notes = new ArrayList<>();

    public ModuleRuntime evaluate(Program program) {
        globals.clear();
        notes.clear();
        globals.put("__name__", "__compiler__");
        for (Statement statement : program.statements) executeTopLevel(statement);
        return new ModuleRuntime(globals, notes);
    }

    private void executeTopLevel(Statement statement) {
        if (statement instanceof ImportStatement imported) {
            for (ImportItem item : imported.modules) {
                String name = item.alias() != null ? item.alias() : item.name().split("\\.")[0];
                globals.put(name, new UnknownValue("module " + item.name()));
            }
        } else if (statement instanceof FromImportStatement imported) {
            for (ImportItem item : imported.names) {
                String name = item.alias() != null ? item.alias() : item.name();
                globals.put(name, new UnknownValue("import " + imported.module + "." + item.name()));
            }
        } else if (statement instanceof Assignment assignment && assignment.target instanceof Name name) {
            Object value = evaluate(assignment.value, globals);
            globals.put(name.identifier, value);
            if (value instanceof UnknownValue unknown) {
                notes.add("Line " + assignment.line() + ": could not statically evaluate " + name.identifier + " = " + unknown.expression());
            }
        } else if (statement instanceof FunctionDef function) {
            globals.put(function.name, new FunctionValue(function.name));
        }
    }

    public Object evaluate(Expression expression, Map<String, Object> environment) {
        if (expression == null) return null;
        if (expression instanceof Literal literal) return literal.value;
        if (expression instanceof Name name) return environment.getOrDefault(name.identifier, new UnknownValue(name.identifier));
        if (expression instanceof ListLiteral list) {
            List<Object> values = new ArrayList<>();
            for (Expression element : list.elements) values.add(evaluate(element, environment));
            return values;
        }
        if (expression instanceof TupleLiteral tuple) {
            List<Object> values = new ArrayList<>();
            for (Expression element : tuple.elements) values.add(evaluate(element, environment));
            return values;
        }
        if (expression instanceof DictLiteral dict) {
            Map<String, Object> values = new LinkedHashMap<>();
            for (DictEntry entry : dict.entries) {
                Object key = evaluate(entry.key(), environment);
                Object value = evaluate(entry.value(), environment);
                values.put(String.valueOf(key), value);
            }
            return values;
        }
        if (expression instanceof Attribute attribute) {
            Object target = evaluate(attribute.target, environment);
            if (target instanceof Map<?, ?> map) {
                if (map.containsKey(attribute.name)) return map.get(attribute.name);
                return new UnknownValue(attribute.sourceText());
            }
            return new UnknownValue(attribute.sourceText());
        }
        if (expression instanceof Subscript subscript) {
            Object target = evaluate(subscript.target, environment);
            Object index = evaluate(subscript.index, environment);
            if (target instanceof List<?> list && index instanceof Number number) {
                int i = number.intValue();
                return i >= 0 && i < list.size() ? list.get(i) : new UnknownValue(subscript.sourceText());
            }
            if (target instanceof Map<?, ?> map) {
                return map.containsKey(String.valueOf(index)) ? map.get(String.valueOf(index)) : new UnknownValue(subscript.sourceText());
            }
            return new UnknownValue(subscript.sourceText());
        }
        if (expression instanceof Unary unary) {
            Object value = evaluate(unary.operand, environment);
            return switch (unary.operator) {
                case "not" -> !truthy(value);
                case "-" -> value instanceof Number n ? -n.doubleValue() : new UnknownValue(unary.sourceText());
                case "+" -> value instanceof Number ? value : new UnknownValue(unary.sourceText());
                default -> new UnknownValue(unary.sourceText());
            };
        }
        if (expression instanceof Binary binary) {
            Object left = evaluate(binary.left, environment);
            Object right = evaluate(binary.right, environment);
            return evaluateBinary(binary.operator, left, right, binary.sourceText());
        }
        if (expression instanceof Call call) {
            return evaluateCall(call, environment);
        }
        return new UnknownValue(expression.sourceText());
    }

    private Object evaluateCall(Call call, Map<String, Object> environment) {
        String name = call.callee.sourceText();
        List<Object> args = call.arguments.stream().map(a -> evaluate(a, environment)).toList();
        if ("len".equals(name) && args.size() == 1) {
            Object value = args.get(0);
            if (value instanceof List<?> list) return (long) list.size();
            if (value instanceof Map<?, ?> map) return (long) map.size();
            if (value instanceof String text) return (long) text.length();
        }
        if ("str".equals(name) && args.size() == 1) return String.valueOf(args.get(0));
        if ("int".equals(name) && args.size() == 1) {
            try { return Long.parseLong(String.valueOf(args.get(0))); } catch (NumberFormatException ignored) {}
        }
        if ("float".equals(name) && args.size() == 1) {
            try { return Double.parseDouble(String.valueOf(args.get(0))); } catch (NumberFormatException ignored) {}
        }
        if ("list".equals(name) && args.isEmpty()) return new ArrayList<>();
        if ("dict".equals(name) && args.isEmpty()) return new LinkedHashMap<>();
        return new UnknownValue(call.sourceText());
    }

    private Object evaluateBinary(String operator, Object left, Object right, String expression) {
        if (left instanceof UnknownValue || right instanceof UnknownValue) return new UnknownValue(expression);
        return switch (operator) {
            case "and" -> truthy(left) ? right : left;
            case "or" -> truthy(left) ? left : right;
            case "==" -> Objects.equals(left, right);
            case "!=" -> !Objects.equals(left, right);
            case "in" -> contains(right, left);
            case "+" -> plus(left, right, expression);
            case "-", "*", "/", "%", "<", "<=", ">", ">=" -> numericOperation(operator, left, right, expression);
            default -> new UnknownValue(expression);
        };
    }

    private Object plus(Object left, Object right, String expression) {
        if (left instanceof String || right instanceof String) return String.valueOf(left) + right;
        if (left instanceof Number a && right instanceof Number b) return a.doubleValue() + b.doubleValue();
        if (left instanceof List<?> a && right instanceof List<?> b) {
            List<Object> all = new ArrayList<>(a); all.addAll(b); return all;
        }
        return new UnknownValue(expression);
    }

    private Object numericOperation(String operator, Object left, Object right, String expression) {
        if (!(left instanceof Number a) || !(right instanceof Number b)) return new UnknownValue(expression);
        double x = a.doubleValue(); double y = b.doubleValue();
        return switch (operator) {
            case "-" -> x - y;
            case "*" -> x * y;
            case "/" -> y == 0 ? new UnknownValue(expression) : x / y;
            case "%" -> y == 0 ? new UnknownValue(expression) : x % y;
            case "<" -> x < y;
            case "<=" -> x <= y;
            case ">" -> x > y;
            case ">=" -> x >= y;
            default -> new UnknownValue(expression);
        };
    }

    private boolean contains(Object container, Object value) {
        if (container instanceof List<?> list) return list.contains(value);
        if (container instanceof Map<?, ?> map) return map.containsKey(value) || map.containsKey(String.valueOf(value));
        if (container instanceof String text) return text.contains(String.valueOf(value));
        return false;
    }

    public static boolean truthy(Object value) {
        if (value == null) return false;
        if (value instanceof UnknownValue) return false;
        if (value instanceof Boolean bool) return bool;
        if (value instanceof Number number) return number.doubleValue() != 0;
        if (value instanceof String text) return !text.isEmpty();
        if (value instanceof List<?> list) return !list.isEmpty();
        if (value instanceof Map<?, ?> map) return !map.isEmpty();
        return true;
    }

    public static String typeName(Object value) {
        if (value == null) return "None";
        if (value instanceof String) return "str";
        if (value instanceof Boolean) return "bool";
        if (value instanceof Number) return "number";
        if (value instanceof List<?>) return "list";
        if (value instanceof Map<?, ?>) return "dict";
        if (value instanceof FunctionValue) return "function";
        if (value instanceof UnknownValue) return "dynamic";
        return value.getClass().getSimpleName();
    }
}
