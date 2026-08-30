package compiler.common;

public class SourceException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final String sourceName;
    private final int line;
    private final int column;

    public SourceException(String sourceName, int line, int column, String message) {
        super(sourceName + ":" + line + ":" + column + ": " + message);
        this.sourceName = sourceName;
        this.line = line;
        this.column = column;
    }

    public String sourceName() { return sourceName; }
    public int line() { return line; }
    public int column() { return column; }
}
