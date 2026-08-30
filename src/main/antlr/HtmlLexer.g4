lexer grammar HtmlLexer;

@header {
package compiler.antlr.generated;
}

DOCTYPE: '<!' [dD][oO][cC][tT][yY][pP][eE] .*? '>';
COMMENT: '<!--' .*? '-->';
CLOSE_TAG_OPEN: '</' -> pushMode(TAG);
OPEN_TAG_OPEN: '<' -> pushMode(TAG);
TEXT: ~[<]+;

mode TAG;
TAG_CLOSE: '>' -> popMode;
SELF_CLOSE: '/>' -> popMode;
EQUALS: '=';
VOID_TAG_NAME
    : [aA][rR][eE][aA]
    | [bB][aA][sS][eE]
    | [bB][rR]
    | [cC][oO][lL]
    | [eE][mM][bB][eE][dD]
    | [hH][rR]
    | [iI][mM][gG]
    | [iI][nN][pP][uU][tT]
    | [lL][iI][nN][kK]
    | [mM][eE][tT][aA]
    | [pP][aA][rR][aA][mM]
    | [sS][oO][uU][rR][cC][eE]
    | [tT][rR][aA][cC][kK]
    | [wW][bB][rR]
    ;
TAG_NAME: [a-zA-Z] [a-zA-Z0-9:_-]*;
ATTRIBUTE_VALUE
    : '"' (~["\r\n])* '"'
    | '\'' (~['\r\n])* '\''
    | ~[ \t\r\n>="']+;
TAG_WS: [ \t\r\n]+ -> channel(HIDDEN);
