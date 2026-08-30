lexer grammar JinjaLexer;

@header {
package compiler.antlr.generated;
}

tokens {
    FOR, ENDFOR, IF, ELIF, ELSE, ENDIF,
    IN, AND, OR, NOT, TRUE, FALSE, NONE,
    EQ, NE, LE, GE, LT, GT, DOT,
    LBRACKET, RBRACKET, LPAREN, RPAREN,
    NUMBER, STRING, NAME
}

VAR_OPEN: '{{' -> pushMode(VARIABLE);
BLOCK_OPEN: '{%' -> pushMode(BLOCK);
COMMENT: '{#' .*? '#}' -> skip;
TEXT: .;

mode VARIABLE;
VAR_CLOSE: '}}' -> popMode;
V_AND: 'and' -> type(AND);
V_OR: 'or' -> type(OR);
V_NOT: 'not' -> type(NOT);
V_IN: 'in' -> type(IN);
V_TRUE: ('True' | 'true') -> type(TRUE);
V_FALSE: ('False' | 'false') -> type(FALSE);
V_NONE: ('None' | 'none') -> type(NONE);
V_EQ: '==' -> type(EQ);
V_NE: '!=' -> type(NE);
V_LE: '<=' -> type(LE);
V_GE: '>=' -> type(GE);
V_LT: '<' -> type(LT);
V_GT: '>' -> type(GT);
V_DOT: '.' -> type(DOT);
V_LBRACKET: '[' -> type(LBRACKET);
V_RBRACKET: ']' -> type(RBRACKET);
V_LPAREN: '(' -> type(LPAREN);
V_RPAREN: ')' -> type(RPAREN);
V_NUMBER: [0-9]+ ('.' [0-9]+)? -> type(NUMBER);
V_STRING: ('\'' (~['\\] | '\\' .)* '\'' | '"' (~["\\] | '\\' .)* '"') -> type(STRING);
V_NAME: [a-zA-Z_] [a-zA-Z0-9_]* -> type(NAME);
V_WS: [ \t\r\n]+ -> channel(HIDDEN);

mode BLOCK;
BLOCK_CLOSE: '%}' -> popMode;
B_FOR: 'for' -> type(FOR);
B_ENDFOR: 'endfor' -> type(ENDFOR);
B_IF: 'if' -> type(IF);
B_ELIF: 'elif' -> type(ELIF);
B_ELSE: 'else' -> type(ELSE);
B_ENDIF: 'endif' -> type(ENDIF);
B_IN: 'in' -> type(IN);
B_AND: 'and' -> type(AND);
B_OR: 'or' -> type(OR);
B_NOT: 'not' -> type(NOT);
B_TRUE: ('True' | 'true') -> type(TRUE);
B_FALSE: ('False' | 'false') -> type(FALSE);
B_NONE: ('None' | 'none') -> type(NONE);
B_EQ: '==' -> type(EQ);
B_NE: '!=' -> type(NE);
B_LE: '<=' -> type(LE);
B_GE: '>=' -> type(GE);
B_LT: '<' -> type(LT);
B_GT: '>' -> type(GT);
B_DOT: '.' -> type(DOT);
B_LBRACKET: '[' -> type(LBRACKET);
B_RBRACKET: ']' -> type(RBRACKET);
B_LPAREN: '(' -> type(LPAREN);
B_RPAREN: ')' -> type(RPAREN);
B_NUMBER: [0-9]+ ('.' [0-9]+)? -> type(NUMBER);
B_STRING: ('\'' (~['\\] | '\\' .)* '\'' | '"' (~["\\] | '\\' .)* '"') -> type(STRING);
B_NAME: [a-zA-Z_] [a-zA-Z0-9_]* -> type(NAME);
B_WS: [ \t\r\n]+ -> channel(HIDDEN);
