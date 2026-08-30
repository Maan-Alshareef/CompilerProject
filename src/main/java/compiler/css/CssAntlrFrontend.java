package compiler.css;

import compiler.antlr.AntlrSyntaxErrorListener;
import compiler.antlr.generated.CssLexer;
import compiler.antlr.generated.CssParser;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** ANTLR4 entry point for CSS lexical/syntax analysis and AST construction. */
public final class CssAntlrFrontend {
    public CssAst.Stylesheet parse(String sourceName, String source) {
        CssLexer lexer = new CssLexer(CharStreams.fromString(source == null ? "" : source, sourceName));
        lexer.removeErrorListeners();
        lexer.addErrorListener(new AntlrSyntaxErrorListener(sourceName));

        CommonTokenStream tokens = new CommonTokenStream(lexer);
        CssParser parser = new CssParser(tokens);
        parser.removeErrorListeners();
        parser.addErrorListener(new AntlrSyntaxErrorListener(sourceName));

        CssParser.StylesheetContext tree = parser.stylesheet();
        tokens.fill();
        return new CssAstBuilder(sourceName, tokens).build(tree);
    }
}
