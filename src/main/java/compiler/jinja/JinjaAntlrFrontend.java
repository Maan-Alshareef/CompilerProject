package compiler.jinja;

import compiler.antlr.AntlrSyntaxErrorListener;
import compiler.antlr.generated.JinjaLexer;
import compiler.antlr.generated.JinjaParser;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** ANTLR4 entry point for parsing Jinja templates and building the Jinja AST. */
public final class JinjaAntlrFrontend {
    public JinjaAst.Template parse(String sourceName, String source) {
        CharStream input = CharStreams.fromString(source == null ? "" : source, sourceName);
        JinjaLexer lexer = new JinjaLexer(input);
        lexer.removeErrorListeners();
        lexer.addErrorListener(new AntlrSyntaxErrorListener(sourceName));

        CommonTokenStream tokens = new CommonTokenStream(lexer);
        JinjaParser parser = new JinjaParser(tokens);
        parser.removeErrorListeners();
        parser.addErrorListener(new AntlrSyntaxErrorListener(sourceName));

        JinjaParser.TemplateContext tree = parser.template();
        tokens.fill();
        return new JinjaAstBuilder(sourceName, tokens).build(tree);
    }
}
