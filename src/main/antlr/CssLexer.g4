lexer grammar CssLexer;

@header {
package compiler.antlr.generated;
}

LBRACE: '{';
RBRACE: '}';
COLON: ':';
SEMICOLON: ';';
LPAREN: '(';
RPAREN: ')';
COMMA: ',';
STRING: '"' (~["\\] | '\\' .)* '"' | '\'' (~['\\] | '\\' .)* '\'';
NUMBER: [0-9]+ ('.' [0-9]+)?;
IDENTIFIER: [a-zA-Z_@#.*-] [a-zA-Z0-9_@#.*%-]*;
OTHER: ~[{}:;(), \t\r\n]+;
WS: [ \t\r\n]+ -> channel(HIDDEN);
COMMENT: '/*' .*? '*/' -> channel(HIDDEN);
