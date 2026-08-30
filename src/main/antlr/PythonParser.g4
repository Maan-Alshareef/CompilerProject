parser grammar PythonParser;

options { tokenVocab=PythonLexer; }

@header {
package compiler.antlr.generated;
}

program: NEWLINE* statement* EOF;

statement
    : decorator* functionDef
    | importStatement
    | fromImportStatement
    | ifStatement
    | forStatement
    | whileStatement
    | returnStatement NEWLINE
    | passStatement NEWLINE
    | simpleStatement NEWLINE
    ;

decorator: AT expression NEWLINE;
importStatement: IMPORT importItem (COMMA importItem)* NEWLINE;
fromImportStatement: FROM dottedName IMPORT importItem (COMMA importItem)* NEWLINE;
importItem: dottedName (AS NAME)?;
dottedName: NAME (DOT NAME)*;

functionDef: DEF NAME LPAREN parameterList? RPAREN COLON suite;
parameterList: parameter (COMMA parameter)* COMMA?;
parameter: NAME (ASSIGN expression)?;
ifStatement: IF expression COLON suite (ELIF expression COLON suite)* (ELSE COLON suite)?;
forStatement: FOR NAME IN expression COLON suite;
whileStatement: WHILE expression COLON suite;
returnStatement: RETURN expressionList?;
passStatement: PASS;
suite: NEWLINE INDENT statement+ DEDENT;
simpleStatement: expression (ASSIGN expression)?;
expressionList: expression (COMMA expression)* COMMA?;

expression: orExpression;
orExpression: andExpression (OR andExpression)*;
andExpression: comparison (AND comparison)*;
comparison: additive ((EQ|NE|LT|LE|GT|GE|IN) additive)*;
additive: multiplicative ((PLUS|MINUS) multiplicative)*;
multiplicative: unary ((STAR|SLASH|PERCENT) unary)*;
unary: (NOT|PLUS|MINUS) unary | postfixExpression;
postfixExpression: primary postfix*;
postfix
    : LPAREN argumentList? RPAREN
    | DOT NAME
    | LBRACKET expression RBRACKET
    ;
argumentList: argument (COMMA argument)* COMMA?;
argument: NAME ASSIGN expression | expression;
primary
    : NAME
    | NUMBER
    | STRING
    | TRUE
    | FALSE
    | NONE
    | listLiteral
    | dictLiteral
    | tupleOrGrouped
    ;
listLiteral: LBRACKET (expression (COMMA expression)* COMMA?)? RBRACKET;
dictLiteral: LBRACE (dictEntry (COMMA dictEntry)* COMMA?)? RBRACE;
dictEntry: expression COLON expression;
tupleOrGrouped: LPAREN (expression (COMMA expression)* COMMA?)? RPAREN;
