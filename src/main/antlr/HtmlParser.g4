parser grammar HtmlParser;

options { tokenVocab=HtmlLexer; }

@header {
package compiler.antlr.generated;
}

document: node* EOF;
node: DOCTYPE | COMMENT | TEXT | element;
element: voidElement | normalElement;
voidElement: OPEN_TAG_OPEN VOID_TAG_NAME attribute* (SELF_CLOSE | TAG_CLOSE);
normalElement
    : OPEN_TAG_OPEN TAG_NAME attribute* SELF_CLOSE
    | OPEN_TAG_OPEN TAG_NAME attribute* TAG_CLOSE node* CLOSE_TAG_OPEN TAG_NAME TAG_CLOSE
    ;
attribute: attributeName (EQUALS attributeValue)?;
attributeName: TAG_NAME | VOID_TAG_NAME;
attributeValue: ATTRIBUTE_VALUE | TAG_NAME | VOID_TAG_NAME;
