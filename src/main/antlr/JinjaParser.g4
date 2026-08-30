parser grammar JinjaParser;

options { tokenVocab=JinjaLexer; }

@header {
package compiler.antlr.generated;
}

template: templateNode* EOF;
templateNode: TEXT | variable | forBlock | ifBlock;
templateBody: templateNode*;

variable: VAR_OPEN expression VAR_CLOSE;
forBlock
    : BLOCK_OPEN FOR NAME IN expression BLOCK_CLOSE body=templateBody
      elseClause?
      BLOCK_OPEN ENDFOR BLOCK_CLOSE
    ;
ifBlock
    : BLOCK_OPEN IF expression BLOCK_CLOSE body=templateBody
      elifClause*
      elseClause?
      BLOCK_OPEN ENDIF BLOCK_CLOSE
    ;
elifClause: BLOCK_OPEN ELIF expression BLOCK_CLOSE body=templateBody;
elseClause: BLOCK_OPEN ELSE BLOCK_CLOSE body=templateBody;

expressionOnly: expression EOF;
expression: orExpression;
orExpression: andExpression (OR andExpression)*;
andExpression: comparison (AND comparison)*;
comparison: unary ((EQ|NE|LT|LE|GT|GE|IN) unary)*;
unary: NOT unary | primary;
primary
    : path
    | STRING
    | NUMBER
    | TRUE
    | FALSE
    | NONE
    | LPAREN expression RPAREN
    ;
path: NAME pathPart*;
pathPart: DOT NAME | LBRACKET (STRING|NUMBER) RBRACKET;
