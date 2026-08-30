package compiler.jinja;

import compiler.antlr.generated.JinjaParser;
import compiler.antlr.generated.JinjaParserBaseVisitor;
import compiler.jinja.JinjaAst.ForBlock;
import compiler.jinja.JinjaAst.IfBlock;
import compiler.jinja.JinjaAst.Node;
import compiler.jinja.JinjaAst.Template;
import compiler.jinja.JinjaAst.Text;
import compiler.jinja.JinjaAst.Variable;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.misc.Interval;

import java.util.ArrayList;
import java.util.List;

/** Converts the ANTLR Jinja parse tree into the existing nested Jinja AST. */
public final class JinjaAstBuilder extends JinjaParserBaseVisitor<Node> {
    private final String sourceName;
    private final CommonTokenStream tokens;

    public JinjaAstBuilder(String sourceName, CommonTokenStream tokens) {
        this.sourceName = sourceName;
        this.tokens = tokens;
    }

    public Template build(JinjaParser.TemplateContext context) {
        return (Template) visitTemplate(context);
    }

    @Override
    public Node visitTemplate(JinjaParser.TemplateContext context) {
        return new Template(sourceName, buildNodes(context.templateNode()));
    }

    @Override
    public Node visitTemplateNode(JinjaParser.TemplateNodeContext context) {
        if (context.TEXT() != null) {
            Token token = context.TEXT().getSymbol();
            return new Text(token.getText(), token.getLine(), column(token));
        }
        if (context.variable() != null) return visit(context.variable());
        if (context.forBlock() != null) return visit(context.forBlock());
        if (context.ifBlock() != null) return visit(context.ifBlock());
        throw new IllegalStateException("Unsupported Jinja parse-tree node");
    }

    @Override
    public Node visitVariable(JinjaParser.VariableContext context) {
        Token start = context.VAR_OPEN().getSymbol();
        return new Variable(source(context.expression()), start.getLine(), column(start));
    }

    @Override
    public Node visitForBlock(JinjaParser.ForBlockContext context) {
        Token start = context.FOR().getSymbol();
        List<Node> body = buildNodes(context.body.templateNode());
        List<Node> elseBody = context.elseClause() == null
                ? List.of()
                : buildNodes(context.elseClause().body.templateNode());
        return new ForBlock(
                context.NAME().getText(),
                source(context.expression()),
                body,
                elseBody,
                start.getLine(),
                column(start)
        );
    }

    @Override
    public Node visitIfBlock(JinjaParser.IfBlockContext context) {
        Token start = context.IF().getSymbol();
        List<Node> elseBody = context.elseClause() == null
                ? List.of()
                : buildNodes(context.elseClause().body.templateNode());

        List<JinjaParser.ElifClauseContext> elifs = context.elifClause();
        for (int i = elifs.size() - 1; i >= 0; i--) {
            JinjaParser.ElifClauseContext elif = elifs.get(i);
            Token elifToken = elif.ELIF().getSymbol();
            IfBlock nested = new IfBlock(
                    source(elif.expression()),
                    buildNodes(elif.body.templateNode()),
                    elseBody,
                    elifToken.getLine(),
                    column(elifToken)
            );
            elseBody = List.of(nested);
        }

        return new IfBlock(
                source(context.expression()),
                buildNodes(context.body.templateNode()),
                elseBody,
                start.getLine(),
                column(start)
        );
    }

    private List<Node> buildNodes(List<JinjaParser.TemplateNodeContext> contexts) {
        List<Node> nodes = new ArrayList<>();
        for (JinjaParser.TemplateNodeContext context : contexts) {
            Node node = visit(context);
            if (node instanceof Text text && !nodes.isEmpty() && nodes.get(nodes.size() - 1) instanceof Text previous) {
                nodes.set(nodes.size() - 1, new Text(previous.value + text.value, previous.line(), previous.column()));
            } else {
                nodes.add(node);
            }
        }
        return List.copyOf(nodes);
    }

    private String source(JinjaParser.ExpressionContext context) {
        int start = context.getStart().getTokenIndex();
        int stop = context.getStop().getTokenIndex();
        return tokens.getText(Interval.of(start, stop)).trim();
    }

    private int column(Token token) {
        return token.getCharPositionInLine() + 1;
    }
}
