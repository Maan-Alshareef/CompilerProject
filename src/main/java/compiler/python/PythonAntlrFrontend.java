package compiler.python;

import compiler.antlr.AntlrSyntaxErrorListener;
import compiler.antlr.generated.PythonLexer;
import compiler.antlr.generated.PythonParser;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.Vocabulary;

import java.util.ArrayList;
import java.util.List;

/** ANTLR4 entry point for lexical analysis, parsing and Python AST construction. */
public final class PythonAntlrFrontend {
    public record Result(PythonAst.Program ast, List<String> tokenDump) {}

    public Result parse(String sourceName, String source) {
        CharStream input = CharStreams.fromString(source == null ? "" : source, sourceName);
        PythonLexer lexer = new PythonLexer(input);
        lexer.removeErrorListeners();
        lexer.addErrorListener(new AntlrSyntaxErrorListener(sourceName));

        CommonTokenStream tokens = new CommonTokenStream(lexer);
        PythonParser parser = new PythonParser(tokens);
        parser.removeErrorListeners();
        parser.addErrorListener(new AntlrSyntaxErrorListener(sourceName));

        PythonParser.ProgramContext tree = parser.program();
        tokens.fill();
        PythonAst.Program ast = new PythonAstBuilder(sourceName).build(tree);
        return new Result(ast, dumpTokens(tokens.getTokens(), lexer.getVocabulary()));
    }

    private List<String> dumpTokens(List<Token> tokens, Vocabulary vocabulary) {
        List<String> lines = new ArrayList<>();
        for (Token token : tokens) {
            String type = token.getType() == Token.EOF ? "EOF" : vocabulary.getSymbolicName(token.getType());
            if (type == null) type = String.valueOf(token.getType());
            String text = token.getText() == null ? "" : token.getText();
            text = text.replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t");
            lines.add(token.getLine() + ":" + (token.getCharPositionInLine() + 1) + " " + type + " '" + text + "'");
        }
        return List.copyOf(lines);
    }
}
