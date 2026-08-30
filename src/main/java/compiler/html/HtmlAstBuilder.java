package compiler.html;

import compiler.antlr.generated.HtmlParser;
import compiler.antlr.generated.HtmlParserBaseVisitor;
import compiler.common.SourceException;
import compiler.html.HtmlAst.Comment;
import compiler.html.HtmlAst.Doctype;
import compiler.html.HtmlAst.Document;
import compiler.html.HtmlAst.Element;
import compiler.html.HtmlAst.Node;
import compiler.html.HtmlAst.Text;
import org.antlr.v4.runtime.Token;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Converts ANTLR HTML parse trees to the compiler's HTML AST and validates matching tags. */
public final class HtmlAstBuilder extends HtmlParserBaseVisitor<Node> {
    private final String sourceName;

    public HtmlAstBuilder(String sourceName) {
        this.sourceName = sourceName;
    }

    public Document build(HtmlParser.DocumentContext context) {
        return (Document) visitDocument(context);
    }

    @Override
    public Node visitDocument(HtmlParser.DocumentContext context) {
        List<Node> nodes = new ArrayList<>();
        for (HtmlParser.NodeContext node : context.node()) nodes.add(visit(node));
        return new Document(sourceName, nodes);
    }

    @Override
    public Node visitNode(HtmlParser.NodeContext context) {
        if (context.DOCTYPE() != null) {
            Token token = context.DOCTYPE().getSymbol();
            return new Doctype(token.getText(), token.getLine(), column(token));
        }
        if (context.COMMENT() != null) {
            Token token = context.COMMENT().getSymbol();
            String text = token.getText();
            if (text.startsWith("<!--") && text.endsWith("-->") && text.length() >= 7) {
                text = text.substring(4, text.length() - 3);
            }
            return new Comment(text, token.getLine(), column(token));
        }
        if (context.TEXT() != null) {
            Token token = context.TEXT().getSymbol();
            return new Text(token.getText(), token.getLine(), column(token));
        }
        if (context.element() != null) return visit(context.element());
        throw new IllegalStateException("Unsupported HTML parse-tree node");
    }

    @Override
    public Node visitElement(HtmlParser.ElementContext context) {
        if (context.voidElement() != null) return visit(context.voidElement());
        return visit(context.normalElement());
    }

    @Override
    public Node visitVoidElement(HtmlParser.VoidElementContext context) {
        Token nameToken = context.VOID_TAG_NAME().getSymbol();
        return new Element(
                nameToken.getText().toLowerCase(Locale.ROOT),
                attributes(context.attribute()),
                List.of(),
                true,
                nameToken.getLine(),
                column(nameToken)
        );
    }

    @Override
    public Node visitNormalElement(HtmlParser.NormalElementContext context) {
        Token openName = context.TAG_NAME(0).getSymbol();
        String tagName = openName.getText().toLowerCase(Locale.ROOT);
        Map<String, String> attributes = attributes(context.attribute());

        if (context.SELF_CLOSE() != null) {
            return new Element(tagName, attributes, List.of(), true, openName.getLine(), column(openName));
        }

        Token closeName = context.TAG_NAME(1).getSymbol();
        if (!tagName.equals(closeName.getText().toLowerCase(Locale.ROOT))) {
            throw new SourceException(
                    sourceName,
                    closeName.getLine(),
                    column(closeName),
                    "Expected </" + tagName + "> but found </" + closeName.getText() + ">"
            );
        }

        List<Node> children = new ArrayList<>();
        for (HtmlParser.NodeContext node : context.node()) children.add(visit(node));
        return new Element(tagName, attributes, children, false, openName.getLine(), column(openName));
    }

    private Map<String, String> attributes(List<HtmlParser.AttributeContext> contexts) {
        Map<String, String> attributes = new LinkedHashMap<>();
        for (HtmlParser.AttributeContext context : contexts) {
            String name = context.attributeName().getText().toLowerCase(Locale.ROOT);
            String value = "";
            if (context.attributeValue() != null) value = unquote(context.attributeValue().getText());
            attributes.put(name, value);
        }
        return attributes;
    }

    private String unquote(String value) {
        if (value != null && value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value == null ? "" : value;
    }

    private int column(Token token) {
        return token.getCharPositionInLine() + 1;
    }
}
