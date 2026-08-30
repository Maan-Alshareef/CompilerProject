package compiler.antlr;

import compiler.common.SourceException;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;

/** Converts ANTLR lexer/parser diagnostics into the compiler's source-aware exception type. */
public final class AntlrSyntaxErrorListener extends BaseErrorListener {
    private final String sourceName;
    private final int lineOffset;

    public AntlrSyntaxErrorListener(String sourceName) {
        this(sourceName, 0);
    }

    public AntlrSyntaxErrorListener(String sourceName, int lineOffset) {
        this.sourceName = sourceName;
        this.lineOffset = Math.max(0, lineOffset);
    }

    @Override
    public void syntaxError(
            Recognizer<?, ?> recognizer,
            Object offendingSymbol,
            int line,
            int charPositionInLine,
            String message,
            RecognitionException exception
    ) {
        throw new SourceException(
                sourceName,
                Math.max(1, line + lineOffset),
                Math.max(1, charPositionInLine + 1),
                message
        );
    }
}
