package compiler.html;

import compiler.antlr.AntlrSyntaxErrorListener;
import compiler.antlr.generated.HtmlLexer;
import compiler.antlr.generated.HtmlParser;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** ANTLR4 entry point for HTML lexical/syntax analysis and AST construction. */
public final class HtmlAntlrFrontend {
    public HtmlAst.Document parse(String sourceName, String source) {
        HtmlLexer lexer = new HtmlLexer(CharStreams.fromString(source == null ? "" : source, sourceName));
        lexer.removeErrorListeners();
        lexer.addErrorListener(new AntlrSyntaxErrorListener(sourceName));

        CommonTokenStream tokens = new CommonTokenStream(lexer);
        HtmlParser parser = new HtmlParser(tokens);
        parser.removeErrorListeners();
        parser.addErrorListener(new AntlrSyntaxErrorListener(sourceName));

        return new HtmlAstBuilder(sourceName).build(parser.document());
    }
}
