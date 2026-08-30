package compiler.jinja;

import compiler.antlr.AntlrSyntaxErrorListener;
import compiler.antlr.generated.JinjaLexer;
import compiler.antlr.generated.JinjaParser;
import compiler.python.PythonEvaluator;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Safe Jinja expression evaluator backed by the same ANTLR grammar used for
 * template parsing. No handwritten expression parser is used here.
 */
public final class JinjaExpressionEngine {
    public record Reference(String root, List<String> path) {
        public String display() { return path.isEmpty() ? root : root + "." + String.join(".", path); }
    }

    public record Compiled(Expression root, List<Reference> references) {
        public Object evaluate(Map<String, Object> context) { return root.evaluate(context); }
    }

    private interface Expression { Object evaluate(Map<String, Object> context); }

    private record LiteralExpr(Object value) implements Expression {
        public Object evaluate(Map<String, Object> context) { return value; }
    }

    private record PathExpr(String root, List<Object> parts) implements Expression {
        public Object evaluate(Map<String, Object> context) {
            Object value = context.get(root);
            for (Object part : parts) {
                if (value == null) return null;
                if (part instanceof String name) {
                    if (value instanceof Map<?, ?> map) value = map.get(name);
                    else return null;
                } else if (part instanceof Long index) {
                    if (value instanceof List<?> list && index >= 0 && index < list.size()) value = list.get(index.intValue());
                    else return null;
                }
            }
            return value;
        }
    }

    private record UnaryExpr(String op, Expression value) implements Expression {
        public Object evaluate(Map<String, Object> context) {
            Object result = value.evaluate(context);
            return "not".equals(op) ? !PythonEvaluator.truthy(result) : result;
        }
    }

    private record BinaryExpr(Expression left, String op, Expression right) implements Expression {
        public Object evaluate(Map<String, Object> context) {
            Object a = left.evaluate(context);
            Object b = right.evaluate(context);
            return switch (op) {
                case "and" -> PythonEvaluator.truthy(a) ? b : a;
                case "or" -> PythonEvaluator.truthy(a) ? a : b;
                case "==" -> Objects.equals(a, b);
                case "!=" -> !Objects.equals(a, b);
                case "in" -> contains(b, a);
                case "<", "<=", ">", ">=" -> compare(a, b, op);
                default -> null;
            };
        }

        private static boolean contains(Object container, Object value) {
            if (container instanceof List<?> list) return list.contains(value);
            if (container instanceof Map<?, ?> map) return map.containsKey(value) || map.containsKey(String.valueOf(value));
            if (container instanceof String text) return text.contains(String.valueOf(value));
            return false;
        }

        private static boolean compare(Object a, Object b, String op) {
            if (a instanceof Number x && b instanceof Number y) {
                double left = x.doubleValue();
                double right = y.doubleValue();
                return switch (op) {
                    case "<" -> left < right;
                    case "<=" -> left <= right;
                    case ">" -> left > right;
                    default -> left >= right;
                };
            }
            int comparison = String.valueOf(a).compareTo(String.valueOf(b));
            return switch (op) {
                case "<" -> comparison < 0;
                case "<=" -> comparison <= 0;
                case ">" -> comparison > 0;
                default -> comparison >= 0;
            };
        }
    }

    public Compiled compile(String sourceName, int line, String source) {
        String expressionSource = source == null ? "" : source;
        JinjaLexer lexer = new JinjaLexer(CharStreams.fromString(expressionSource, sourceName));
        lexer.pushMode(JinjaLexer.VARIABLE);
        lexer.removeErrorListeners();
        lexer.addErrorListener(new AntlrSyntaxErrorListener(sourceName, Math.max(0, line - 1)));

        CommonTokenStream tokens = new CommonTokenStream(lexer);
        JinjaParser parser = new JinjaParser(tokens);
        parser.removeErrorListeners();
        parser.addErrorListener(new AntlrSyntaxErrorListener(sourceName, Math.max(0, line - 1)));

        JinjaParser.ExpressionOnlyContext tree = parser.expressionOnly();
        List<Reference> references = new ArrayList<>();
        Expression root = build(tree.expression(), references);
        return new Compiled(root, List.copyOf(references));
    }

    private Expression build(JinjaParser.ExpressionContext context, List<Reference> references) {
        return buildOr(context.orExpression(), references);
    }

    private Expression buildOr(JinjaParser.OrExpressionContext context, List<Reference> references) {
        Expression value = buildAnd(context.andExpression(0), references);
        for (int i = 1; i < context.andExpression().size(); i++) {
            value = new BinaryExpr(value, "or", buildAnd(context.andExpression(i), references));
        }
        return value;
    }

    private Expression buildAnd(JinjaParser.AndExpressionContext context, List<Reference> references) {
        Expression value = buildComparison(context.comparison(0), references);
        for (int i = 1; i < context.comparison().size(); i++) {
            value = new BinaryExpr(value, "and", buildComparison(context.comparison(i), references));
        }
        return value;
    }

    private Expression buildComparison(JinjaParser.ComparisonContext context, List<Reference> references) {
        Expression value = buildUnary(context.unary(0), references);
        for (int i = 1; i < context.unary().size(); i++) {
            Token operator = terminalToken(context.getChild(2 * i - 1));
            value = new BinaryExpr(value, operator.getText(), buildUnary(context.unary(i), references));
        }
        return value;
    }

    private Expression buildUnary(JinjaParser.UnaryContext context, List<Reference> references) {
        if (context.NOT() != null) return new UnaryExpr("not", buildUnary(context.unary(), references));
        return buildPrimary(context.primary(), references);
    }

    private Expression buildPrimary(JinjaParser.PrimaryContext context, List<Reference> references) {
        if (context.path() != null) return buildPath(context.path(), references);
        if (context.STRING() != null) return new LiteralExpr(decodeString(context.STRING().getText()));
        if (context.NUMBER() != null) {
            String text = context.NUMBER().getText();
            return new LiteralExpr(text.contains(".") ? Double.parseDouble(text) : Long.parseLong(text));
        }
        if (context.TRUE() != null) return new LiteralExpr(true);
        if (context.FALSE() != null) return new LiteralExpr(false);
        if (context.NONE() != null) return new LiteralExpr(null);
        if (context.expression() != null) return build(context.expression(), references);
        throw new IllegalStateException("Unsupported Jinja expression primary");
    }

    private Expression buildPath(JinjaParser.PathContext context, List<Reference> references) {
        String root = context.NAME().getText();
        List<Object> parts = new ArrayList<>();
        List<String> semanticPath = new ArrayList<>();
        for (JinjaParser.PathPartContext part : context.pathPart()) {
            if (part.DOT() != null) {
                String name = part.NAME().getText();
                parts.add(name);
                semanticPath.add(name);
            } else if (part.STRING() != null) {
                String key = decodeString(part.STRING().getText());
                parts.add(key);
                semanticPath.add(key);
            } else if (part.NUMBER() != null) {
                String text = part.NUMBER().getText();
                long index = Long.parseLong(text);
                parts.add(index);
                semanticPath.add("[" + text + "]");
            }
        }
        references.add(new Reference(root, List.copyOf(semanticPath)));
        return new PathExpr(root, parts);
    }

    private Token terminalToken(Object child) {
        if (child instanceof TerminalNode terminal) return terminal.getSymbol();
        throw new IllegalStateException("Expected Jinja operator terminal");
    }

    private String decodeString(String raw) {
        if (raw == null || raw.length() < 2) return raw == null ? "" : raw;
        String body = raw.substring(1, raw.length() - 1);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '\\' && i + 1 < body.length()) out.append(body.charAt(++i));
            else out.append(c);
        }
        return out.toString();
    }
}
