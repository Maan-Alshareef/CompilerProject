package compiler.python;

import compiler.antlr.generated.PythonParser;
import compiler.antlr.generated.PythonParserBaseVisitor;
import compiler.common.SourceException;
import compiler.python.PythonAst.Assignment;
import compiler.python.PythonAst.Attribute;
import compiler.python.PythonAst.Binary;
import compiler.python.PythonAst.Call;
import compiler.python.PythonAst.DictEntry;
import compiler.python.PythonAst.DictLiteral;
import compiler.python.PythonAst.Expression;
import compiler.python.PythonAst.ExpressionStatement;
import compiler.python.PythonAst.ForStatement;
import compiler.python.PythonAst.FromImportStatement;
import compiler.python.PythonAst.FunctionDef;
import compiler.python.PythonAst.IfBranch;
import compiler.python.PythonAst.IfStatement;
import compiler.python.PythonAst.ImportItem;
import compiler.python.PythonAst.ImportStatement;
import compiler.python.PythonAst.KeywordArgument;
import compiler.python.PythonAst.ListLiteral;
import compiler.python.PythonAst.Literal;
import compiler.python.PythonAst.Name;
import compiler.python.PythonAst.PassStatement;
import compiler.python.PythonAst.Program;
import compiler.python.PythonAst.PyNode;
import compiler.python.PythonAst.ReturnStatement;
import compiler.python.PythonAst.Statement;
import compiler.python.PythonAst.Subscript;
import compiler.python.PythonAst.TupleLiteral;
import compiler.python.PythonAst.Unary;
import compiler.python.PythonAst.WhileStatement;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.ArrayList;
import java.util.List;

/** Converts the ANTLR Python parse tree into the project's existing Python AST. */
public final class PythonAstBuilder extends PythonParserBaseVisitor<PyNode> {
    private final String sourceName;

    public PythonAstBuilder(String sourceName) {
        this.sourceName = sourceName;
    }

    public Program build(PythonParser.ProgramContext context) {
        return (Program) visitProgram(context);
    }

    @Override
    public PyNode visitProgram(PythonParser.ProgramContext context) {
        List<Statement> statements = new ArrayList<>();
        for (PythonParser.StatementContext statement : context.statement()) {
            statements.add(asStatement(visit(statement)));
        }
        return new Program(statements);
    }

    @Override
    public PyNode visitStatement(PythonParser.StatementContext context) {
        if (context.functionDef() != null) {
            List<Expression> decorators = new ArrayList<>();
            for (PythonParser.DecoratorContext decorator : context.decorator()) {
                decorators.add(asExpression(visit(decorator.expression())));
            }
            return buildFunction(context.functionDef(), decorators);
        }
        if (context.importStatement() != null) return buildImport(context.importStatement());
        if (context.fromImportStatement() != null) return buildFromImport(context.fromImportStatement());
        if (context.ifStatement() != null) return buildIf(context.ifStatement());
        if (context.forStatement() != null) return buildFor(context.forStatement());
        if (context.whileStatement() != null) return buildWhile(context.whileStatement());
        if (context.returnStatement() != null) return buildReturn(context.returnStatement());
        if (context.passStatement() != null) {
            Token token = context.passStatement().PASS().getSymbol();
            return new PassStatement(token.getLine(), column(token));
        }
        if (context.simpleStatement() != null) return buildSimpleStatement(context.simpleStatement());
        throw error(context.getStart(), "Unsupported Python statement");
    }

    private ImportStatement buildImport(PythonParser.ImportStatementContext context) {
        List<ImportItem> items = new ArrayList<>();
        for (PythonParser.ImportItemContext item : context.importItem()) items.add(buildImportItem(item));
        Token start = context.IMPORT().getSymbol();
        return new ImportStatement(items, start.getLine(), column(start));
    }

    private FromImportStatement buildFromImport(PythonParser.FromImportStatementContext context) {
        List<ImportItem> items = new ArrayList<>();
        for (PythonParser.ImportItemContext item : context.importItem()) items.add(buildImportItem(item));
        Token start = context.FROM().getSymbol();
        return new FromImportStatement(context.dottedName().getText(), items, start.getLine(), column(start));
    }

    private ImportItem buildImportItem(PythonParser.ImportItemContext context) {
        String alias = context.AS() == null ? null : context.NAME().getText();
        return new ImportItem(context.dottedName().getText(), alias);
    }

    private FunctionDef buildFunction(PythonParser.FunctionDefContext context, List<Expression> decorators) {
        List<String> parameters = new ArrayList<>();
        if (context.parameterList() != null) {
            for (PythonParser.ParameterContext parameter : context.parameterList().parameter()) {
                parameters.add(parameter.NAME().getText());
            }
        }
        Token start = context.DEF().getSymbol();
        return new FunctionDef(
                context.NAME().getText(),
                parameters,
                decorators,
                statements(context.suite()),
                start.getLine(),
                column(start)
        );
    }

    private IfStatement buildIf(PythonParser.IfStatementContext context) {
        List<PythonParser.ExpressionContext> conditions = context.expression();
        List<PythonParser.SuiteContext> suites = context.suite();
        Token start = context.IF().getSymbol();

        IfBranch primary = new IfBranch(
                asExpression(visit(conditions.get(0))),
                statements(suites.get(0)),
                start.getLine(),
                column(start)
        );

        List<IfBranch> elifBranches = new ArrayList<>();
        for (int i = 0; i < context.ELIF().size(); i++) {
            Token token = context.ELIF(i).getSymbol();
            elifBranches.add(new IfBranch(
                    asExpression(visit(conditions.get(i + 1))),
                    statements(suites.get(i + 1)),
                    token.getLine(),
                    column(token)
            ));
        }

        List<Statement> elseBody = List.of();
        if (context.ELSE() != null) {
            elseBody = statements(suites.get(suites.size() - 1));
        }
        return new IfStatement(primary, elifBranches, elseBody, start.getLine(), column(start));
    }

    private ForStatement buildFor(PythonParser.ForStatementContext context) {
        Token start = context.FOR().getSymbol();
        return new ForStatement(
                context.NAME().getText(),
                asExpression(visit(context.expression())),
                statements(context.suite()),
                start.getLine(),
                column(start)
        );
    }

    private WhileStatement buildWhile(PythonParser.WhileStatementContext context) {
        Token start = context.WHILE().getSymbol();
        return new WhileStatement(
                asExpression(visit(context.expression())),
                statements(context.suite()),
                start.getLine(),
                column(start)
        );
    }

    private ReturnStatement buildReturn(PythonParser.ReturnStatementContext context) {
        Token start = context.RETURN().getSymbol();
        Expression value = null;
        if (context.expressionList() != null) {
            List<PythonParser.ExpressionContext> expressions = context.expressionList().expression();
            if (expressions.size() == 1 && context.expressionList().COMMA().isEmpty()) {
                value = asExpression(visit(expressions.get(0)));
            } else {
                List<Expression> values = new ArrayList<>();
                for (PythonParser.ExpressionContext expression : expressions) values.add(asExpression(visit(expression)));
                value = new TupleLiteral(values, start.getLine(), column(start));
            }
        }
        return new ReturnStatement(value, start.getLine(), column(start));
    }

    private Statement buildSimpleStatement(PythonParser.SimpleStatementContext context) {
        Expression first = asExpression(visit(context.expression(0)));
        Token start = context.getStart();
        if (context.ASSIGN() == null) {
            return new ExpressionStatement(first, start.getLine(), column(start));
        }
        if (!(first instanceof Name || first instanceof Attribute || first instanceof Subscript)) {
            throw error(start, "Invalid assignment target");
        }
        Expression value = asExpression(visit(context.expression(1)));
        return new Assignment(first, value, start.getLine(), column(start));
    }

    private List<Statement> statements(PythonParser.SuiteContext context) {
        List<Statement> result = new ArrayList<>();
        for (PythonParser.StatementContext statement : context.statement()) result.add(asStatement(visit(statement)));
        return result;
    }

    @Override
    public PyNode visitExpression(PythonParser.ExpressionContext context) {
        return visit(context.orExpression());
    }

    @Override
    public PyNode visitOrExpression(PythonParser.OrExpressionContext context) {
        Expression value = asExpression(visit(context.andExpression(0)));
        for (int i = 1; i < context.andExpression().size(); i++) {
            Token operator = context.OR(i - 1).getSymbol();
            value = new Binary(value, operator.getText(), asExpression(visit(context.andExpression(i))), operator.getLine(), column(operator));
        }
        return value;
    }

    @Override
    public PyNode visitAndExpression(PythonParser.AndExpressionContext context) {
        Expression value = asExpression(visit(context.comparison(0)));
        for (int i = 1; i < context.comparison().size(); i++) {
            Token operator = context.AND(i - 1).getSymbol();
            value = new Binary(value, operator.getText(), asExpression(visit(context.comparison(i))), operator.getLine(), column(operator));
        }
        return value;
    }

    @Override
    public PyNode visitComparison(PythonParser.ComparisonContext context) {
        Expression value = asExpression(visit(context.additive(0)));
        for (int i = 1; i < context.additive().size(); i++) {
            Token operator = terminalToken(context.getChild(2 * i - 1));
            value = new Binary(value, operator.getText(), asExpression(visit(context.additive(i))), operator.getLine(), column(operator));
        }
        return value;
    }

    @Override
    public PyNode visitAdditive(PythonParser.AdditiveContext context) {
        Expression value = asExpression(visit(context.multiplicative(0)));
        for (int i = 1; i < context.multiplicative().size(); i++) {
            Token operator = terminalToken(context.getChild(2 * i - 1));
            value = new Binary(value, operator.getText(), asExpression(visit(context.multiplicative(i))), operator.getLine(), column(operator));
        }
        return value;
    }

    @Override
    public PyNode visitMultiplicative(PythonParser.MultiplicativeContext context) {
        Expression value = asExpression(visit(context.unary(0)));
        for (int i = 1; i < context.unary().size(); i++) {
            Token operator = terminalToken(context.getChild(2 * i - 1));
            value = new Binary(value, operator.getText(), asExpression(visit(context.unary(i))), operator.getLine(), column(operator));
        }
        return value;
    }

    @Override
    public PyNode visitUnary(PythonParser.UnaryContext context) {
        if (context.unary() != null) {
            Token operator = context.getStart();
            return new Unary(operator.getText(), asExpression(visit(context.unary())), operator.getLine(), column(operator));
        }
        return visit(context.postfixExpression());
    }

    @Override
    public PyNode visitPostfixExpression(PythonParser.PostfixExpressionContext context) {
        Expression value = asExpression(visit(context.primary()));
        for (PythonParser.PostfixContext postfix : context.postfix()) {
            if (postfix.LPAREN() != null) {
                List<Expression> arguments = new ArrayList<>();
                List<KeywordArgument> keywordArguments = new ArrayList<>();
                if (postfix.argumentList() != null) {
                    for (PythonParser.ArgumentContext argument : postfix.argumentList().argument()) {
                        if (argument.ASSIGN() != null) {
                            keywordArguments.add(new KeywordArgument(argument.NAME().getText(), asExpression(visit(argument.expression()))));
                        } else {
                            arguments.add(asExpression(visit(argument.expression())));
                        }
                    }
                }
                Token open = postfix.LPAREN().getSymbol();
                value = new Call(value, arguments, keywordArguments, open.getLine(), column(open));
            } else if (postfix.DOT() != null) {
                Token dot = postfix.DOT().getSymbol();
                value = new Attribute(value, postfix.NAME().getText(), dot.getLine(), column(dot));
            } else if (postfix.LBRACKET() != null) {
                Token open = postfix.LBRACKET().getSymbol();
                value = new Subscript(value, asExpression(visit(postfix.expression())), open.getLine(), column(open));
            }
        }
        return value;
    }

    @Override
    public PyNode visitPrimary(PythonParser.PrimaryContext context) {
        Token token = context.getStart();
        if (context.NAME() != null) return new Name(context.NAME().getText(), token.getLine(), column(token));
        if (context.STRING() != null) return new Literal(decodeString(context.STRING().getText()), token.getLine(), column(token));
        if (context.NUMBER() != null) {
            String text = context.NUMBER().getText();
            Object value = text.contains(".") ? Double.valueOf(text) : Long.valueOf(text);
            return new Literal(value, token.getLine(), column(token));
        }
        if (context.TRUE() != null) return new Literal(true, token.getLine(), column(token));
        if (context.FALSE() != null) return new Literal(false, token.getLine(), column(token));
        if (context.NONE() != null) return new Literal(null, token.getLine(), column(token));
        if (context.listLiteral() != null) return visit(context.listLiteral());
        if (context.dictLiteral() != null) return visit(context.dictLiteral());
        if (context.tupleOrGrouped() != null) return visit(context.tupleOrGrouped());
        throw error(token, "Unsupported Python primary expression");
    }

    @Override
    public PyNode visitListLiteral(PythonParser.ListLiteralContext context) {
        List<Expression> elements = new ArrayList<>();
        for (PythonParser.ExpressionContext expression : context.expression()) elements.add(asExpression(visit(expression)));
        Token open = context.LBRACKET().getSymbol();
        return new ListLiteral(elements, open.getLine(), column(open));
    }

    @Override
    public PyNode visitDictLiteral(PythonParser.DictLiteralContext context) {
        List<DictEntry> entries = new ArrayList<>();
        for (PythonParser.DictEntryContext entry : context.dictEntry()) {
            entries.add(new DictEntry(asExpression(visit(entry.expression(0))), asExpression(visit(entry.expression(1)))));
        }
        Token open = context.LBRACE().getSymbol();
        return new DictLiteral(entries, open.getLine(), column(open));
    }

    @Override
    public PyNode visitTupleOrGrouped(PythonParser.TupleOrGroupedContext context) {
        Token open = context.LPAREN().getSymbol();
        if (context.expression().isEmpty()) return new TupleLiteral(List.of(), open.getLine(), column(open));
        if (context.expression().size() == 1 && context.COMMA().isEmpty()) return visit(context.expression(0));
        List<Expression> values = new ArrayList<>();
        for (PythonParser.ExpressionContext expression : context.expression()) values.add(asExpression(visit(expression)));
        return new TupleLiteral(values, open.getLine(), column(open));
    }

    private Statement asStatement(PyNode node) {
        if (node instanceof Statement statement) return statement;
        throw new IllegalStateException("ANTLR AST builder expected a statement but received " + node);
    }

    private Expression asExpression(PyNode node) {
        if (node instanceof Expression expression) return expression;
        throw new IllegalStateException("ANTLR AST builder expected an expression but received " + node);
    }

    private Token terminalToken(Object child) {
        if (child instanceof TerminalNode terminal) return terminal.getSymbol();
        throw new IllegalStateException("Expected operator terminal in ANTLR parse tree");
    }

    private int column(Token token) {
        return token.getCharPositionInLine() + 1;
    }

    private SourceException error(Token token, String message) {
        return new SourceException(sourceName, token.getLine(), column(token), message);
    }

    private String decodeString(String raw) {
        if (raw == null || raw.length() < 2) return raw == null ? "" : raw;
        String body = raw.substring(1, raw.length() - 1);
        StringBuilder value = new StringBuilder();
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c != '\\' || i + 1 >= body.length()) {
                value.append(c);
                continue;
            }
            char escaped = body.charAt(++i);
            switch (escaped) {
                case 'n' -> value.append('\n');
                case 'r' -> value.append('\r');
                case 't' -> value.append('\t');
                case '\\' -> value.append('\\');
                case '\'' -> value.append('\'');
                case '"' -> value.append('"');
                default -> value.append(escaped);
            }
        }
        return value.toString();
    }
}
