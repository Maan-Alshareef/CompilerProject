package compiler.css;

import compiler.antlr.generated.CssParser;
import compiler.antlr.generated.CssParserBaseVisitor;
import compiler.css.CssAst.Declaration;
import compiler.css.CssAst.Node;
import compiler.css.CssAst.Rule;
import compiler.css.CssAst.Stylesheet;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.misc.Interval;

import java.util.ArrayList;
import java.util.List;

/** Converts ANTLR CSS parse trees into the existing CSS AST. */
public final class CssAstBuilder extends CssParserBaseVisitor<Node> {
    private final String sourceName;
    private final CommonTokenStream tokens;

    public CssAstBuilder(String sourceName, CommonTokenStream tokens) {
        this.sourceName = sourceName;
        this.tokens = tokens;
    }

    public Stylesheet build(CssParser.StylesheetContext context) {
        return (Stylesheet) visitStylesheet(context);
    }

    @Override
    public Node visitStylesheet(CssParser.StylesheetContext context) {
        List<Rule> rules = new ArrayList<>();
        for (CssParser.CssRuleContext rule : context.cssRule()) rules.add((Rule) visit(rule));
        return new Stylesheet(sourceName, rules);
    }

    @Override
    public Node visitCssRule(CssParser.CssRuleContext context) {
        List<Declaration> declarations = new ArrayList<>();
        for (CssParser.DeclarationContext declaration : context.declaration()) {
            declarations.add((Declaration) visit(declaration));
        }
        Token start = context.selector().getStart();
        return new Rule(source(context.selector()).trim(), declarations, start.getLine(), column(start));
    }

    @Override
    public Node visitDeclaration(CssParser.DeclarationContext context) {
        Token property = context.IDENTIFIER().getSymbol();
        return new Declaration(
                property.getText(),
                source(context.value()).trim(),
                property.getLine(),
                column(property)
        );
    }

    private String source(org.antlr.v4.runtime.ParserRuleContext context) {
        return tokens.getText(Interval.of(context.getStart().getTokenIndex(), context.getStop().getTokenIndex()));
    }

    private int column(Token token) {
        return token.getCharPositionInLine() + 1;
    }
}
