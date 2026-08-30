lexer grammar PythonLexer;

@header {
package compiler.antlr.generated;
}

tokens { INDENT, DEDENT }

@members {
    private final java.util.LinkedList<Token> pendingTokens = new java.util.LinkedList<>();
    private final java.util.ArrayDeque<Integer> indents = new java.util.ArrayDeque<>();
    private int opened = 0;
    private Token lastDefaultToken = null;
    private boolean eofHandled = false;

    @Override
    public void emit(Token token) {
        super.setToken(token);
        pendingTokens.offer(token);
    }

    @Override
    public Token nextToken() {
        if (!pendingTokens.isEmpty()) return record(pendingTokens.poll());

        if (_input.LA(1) == IntStream.EOF && !eofHandled) {
            eofHandled = true;
            if (lastDefaultToken != null
                    && lastDefaultToken.getType() != NEWLINE
                    && lastDefaultToken.getType() != DEDENT) {
                emit(commonToken(NEWLINE, "\n", getLine(), getCharPositionInLine()));
            }
            while (!indents.isEmpty()) {
                indents.pop();
                emit(commonToken(DEDENT, "", getLine(), getCharPositionInLine()));
            }
            emit(commonToken(Token.EOF, "<EOF>", getLine(), getCharPositionInLine()));
            return record(pendingTokens.poll());
        }

        Token next = super.nextToken();
        if (!pendingTokens.isEmpty()) return record(pendingTokens.poll());
        return record(next);
    }

    private Token record(Token token) {
        if (token != null && token.getChannel() == Token.DEFAULT_CHANNEL && token.getType() != Token.EOF) {
            lastDefaultToken = token;
        }
        return token;
    }

    private CommonToken commonToken(int type, String text, int line, int column) {
        int start = getCharIndex();
        CommonToken token = new CommonToken(_tokenFactorySourcePair, type, Token.DEFAULT_CHANNEL, start, start - 1);
        token.setText(text);
        token.setLine(Math.max(1, line));
        token.setCharPositionInLine(Math.max(0, column));
        return token;
    }

    private int indentationCount(String spaces) {
        int count = 0;
        for (int i = 0; i < spaces.length(); i++) {
            count += spaces.charAt(i) == '\t' ? 4 : 1;
        }
        return count;
    }

    private void handleNewLine() {
        String text = getText();
        int split = 0;
        while (split < text.length() && (text.charAt(split) == '\r' || text.charAt(split) == '\n' || text.charAt(split) == '\f')) {
            split++;
        }
        String newline = text.substring(0, split);
        String spaces = text.substring(split);
        int next = _input.LA(1);

        if (opened > 0 || next == '\r' || next == '\n' || next == '\f' || next == '#') {
            skip();
            return;
        }

        int currentLine = Math.max(1, getLine());
        emit(commonToken(NEWLINE, newline.isEmpty() ? "\n" : newline, Math.max(1, currentLine - 1), 0));

        int indent = indentationCount(spaces);
        int previous = indents.isEmpty() ? 0 : indents.peek();
        if (indent > previous) {
            indents.push(indent);
            emit(commonToken(INDENT, spaces, currentLine, 0));
            return;
        }

        while (!indents.isEmpty() && indents.peek() > indent) {
            indents.pop();
            emit(commonToken(DEDENT, "", currentLine, 0));
        }
        int expected = indents.isEmpty() ? 0 : indents.peek();
        if (indent != expected) {
            throw new compiler.common.SourceException(
                    getInputStream().getSourceName(), currentLine, 1,
                    "Inconsistent indentation (found " + indent + " spaces; expected one of the previous indentation levels)"
            );
        }
    }
}

DEF: 'def';
RETURN: 'return';
IF: 'if';
ELIF: 'elif';
ELSE: 'else';
FOR: 'for';
IN: 'in';
WHILE: 'while';
FROM: 'from';
IMPORT: 'import';
AS: 'as';
PASS: 'pass';
TRUE: 'True';
FALSE: 'False';
NONE: 'None';
AND: 'and';
OR: 'or';
NOT: 'not';

AT: '@';
EQ: '==';
NE: '!=';
LE: '<=';
GE: '>=';
ASSIGN: '=';
LT: '<';
GT: '>';
PLUS: '+';
MINUS: '-';
STAR: '*';
SLASH: '/';
PERCENT: '%';
LPAREN: '(' { opened++; };
RPAREN: ')' { if (opened > 0) opened--; };
LBRACKET: '[' { opened++; };
RBRACKET: ']' { if (opened > 0) opened--; };
LBRACE: '{' { opened++; };
RBRACE: '}' { if (opened > 0) opened--; };
COLON: ':';
COMMA: ',';
DOT: '.';

NUMBER: [0-9]+ ('.' [0-9]+)?;
STRING
    : '\'' ( '\\' . | ~['\\\r\n] )* '\''
    | '"'  ( '\\' . | ~["\\\r\n] )* '"'
    ;
NAME: [a-zA-Z_\u0600-\u06ff] [a-zA-Z0-9_\u0600-\u06ff]*;

NEWLINE: ('\r'? '\n' | '\r' | '\f') [ \t]* { handleNewLine(); };
COMMENT: '#' ~[\r\n]* -> skip;
WS: [ \t]+ -> skip;
