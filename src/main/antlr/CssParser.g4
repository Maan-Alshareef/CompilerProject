parser grammar CssParser;

options { tokenVocab=CssLexer; }

@header {
package compiler.antlr.generated;
}

stylesheet: cssRule* EOF;
cssRule: selector LBRACE declaration* RBRACE;
selector: selectorPart+ (COMMA selectorPart+)*;
selectorPart: IDENTIFIER | OTHER | COLON | LPAREN | RPAREN | NUMBER | STRING;
declaration: IDENTIFIER COLON value SEMICOLON?;
value: valuePart+;
valuePart: IDENTIFIER | OTHER | NUMBER | STRING | LPAREN valuePart* RPAREN | COMMA | COLON;
