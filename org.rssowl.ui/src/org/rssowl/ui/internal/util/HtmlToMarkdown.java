/*   **********************************************************************  **
 **   Copyright notice                                                       **
 **                                                                          **
 **   (c) 2005-2011 RSSOwl Development Team                                  **
 **   http://www.rssowl.org/                                                 **
 **                                                                          **
 **   All rights reserved                                                    **
 **                                                                          **
 **   This program and the accompanying materials are made available under   **
 **   the terms of the Eclipse Public License v1.0 which accompanies this    **
 **   distribution, and is available at:                                     **
 **   http://www.rssowl.org/legal/epl-v10.html                               **
 **                                                                          **
 **   A copy is found in the file epl-v10.html and important notices to the  **
 **   license from the team is found in the textfile LICENSE.txt distributed **
 **   in this package.                                                       **
 **                                                                          **
 **   This copyright notice MUST APPEAR in all copies of the file!           **
 **                                                                          **
 **   Contributors:                                                          **
 **     RSSOwl Development Team - initial API and implementation             **
 **                                                                          **
 **  **********************************************************************  */

package org.rssowl.ui.internal.util;

import org.rssowl.core.util.StringUtils;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts the sanitized article HTML produced by {@link ArticleExtractor}
 * into Markdown. Markdown is used as the intermediate representation so that
 * the structure of the article (headings, lists, links, images, tables, code
 * blocks and quotes) survives the full-content transformation instead of being
 * flattened into plain text.
 *
 * @author RSSOwl Development Team
 */
public final class HtmlToMarkdown {

  private static final Set<String> VOID_TAGS = set("area base br col embed hr img input link meta param source track wbr"); //$NON-NLS-1$

  private static final Set<String> BLOCK_TAGS = set("address article aside blockquote caption dd div dl dt figcaption figure footer h1 h2 h3 h4 h5 h6 header hr li main nav ol p pre section summary table tbody td tfoot th thead tr ul"); //$NON-NLS-1$

  private static final Set<String> HEADING_TAGS = set("h1 h2 h3 h4 h5 h6"); //$NON-NLS-1$

  private static final Set<String> PASSTHROUGH_INLINE_TAGS = set("big cite ins mark q small sub sup u"); //$NON-NLS-1$

  private static final Set<String> CODE_TAGS = set("kbd samp var"); //$NON-NLS-1$

  private static final Set<String> CELL_TAGS = set("td th"); //$NON-NLS-1$

  private static final Pattern ATTRIBUTE_PATTERN = Pattern.compile("([A-Za-z_:][-A-Za-z0-9_:.]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"); //$NON-NLS-1$

  private static final Pattern LANGUAGE_PATTERN = Pattern.compile("(?:^|\\s)(?:language|lang)-([A-Za-z0-9_+.-]+)"); //$NON-NLS-1$

  private static final Pattern ENTITY_PATTERN = Pattern.compile("&(#[0-9]+|#[xX][0-9a-fA-F]+|[A-Za-z][A-Za-z0-9]*);"); //$NON-NLS-1$

  private static final Pattern LINE_START_PATTERN = Pattern.compile("^(#{1,6}\\s|>|[-+*]\\s|\\d+[.)]\\s)"); //$NON-NLS-1$

  private static final Map<String, String> ENTITIES = createEntities();

  private HtmlToMarkdown() {
    // Do not instantiate
  }

  /**
   * Converts the given article HTML into Markdown.
   *
   * @param html the article HTML as produced by {@link ArticleExtractor}.
   * @param base the URI of the article used to resolve relative links or
   * <code>null</code>.
   * @return the Markdown representation of the article.
   */
  public static String toMarkdown(String html, URI base) {
    if (!StringUtils.isSet(html))
      return ""; //$NON-NLS-1$

    Element root = parse(html);
    StringBuilder result = new StringBuilder(html.length() / 2);
    renderBlocks(root, result, base);

    return result.toString().trim();
  }

  private static Element parse(String html) {
    Element root = new Element("#root", Collections.<String, String>emptyMap()); //$NON-NLS-1$
    Deque<Element> stack = new ArrayDeque<>();
    stack.push(root);

    int index = 0;
    int length = html.length();
    while (index < length) {
      int open = html.indexOf('<', index);
      if (open < 0) {
        addText(stack.peek(), html.substring(index));
        break;
      }

      if (open > index)
        addText(stack.peek(), html.substring(index, open));

      if (html.startsWith("<!--", open)) { //$NON-NLS-1$
        int end = html.indexOf("-->", open + 4); //$NON-NLS-1$
        index = end < 0 ? length : end + 3;
        continue;
      }

      int close = html.indexOf('>', open);
      if (close < 0) {
        addText(stack.peek(), html.substring(open));
        break;
      }

      String token = html.substring(open + 1, close);
      index = close + 1;

      if (token.startsWith("!") || token.startsWith("?")) //$NON-NLS-1$ //$NON-NLS-2$
        continue;

      if (token.startsWith("/")) { //$NON-NLS-1$
        popUntil(stack, tagName(token, 1));
        continue;
      }

      String tag = tagName(token, 0);
      if (tag.length() == 0)
        continue;

      Element element = new Element(tag, parseAttributes(token));
      stack.peek().children.add(element);

      boolean selfClosing = token.endsWith("/") || VOID_TAGS.contains(tag); //$NON-NLS-1$
      if (!selfClosing)
        stack.push(element);
    }

    return root;
  }

  private static String tagName(String token, int offset) {
    int start = offset;
    while (start < token.length() && Character.isWhitespace(token.charAt(start)))
      start++;

    int end = start;
    while (end < token.length()) {
      char c = token.charAt(end);
      if (Character.isWhitespace(c) || c == '/' || c == '>')
        break;
      end++;
    }

    return token.substring(start, end).toLowerCase(Locale.ENGLISH);
  }

  private static void popUntil(Deque<Element> stack, String tag) {
    while (stack.size() > 1) {
      Element element = stack.pop();
      if (element.tag.equals(tag))
        return;
    }
  }

  private static void addText(Element parent, String text) {
    if (text.length() > 0)
      parent.children.add(text);
  }

  private static Map<String, String> parseAttributes(String token) {
    Map<String, String> result = new LinkedHashMap<>();
    Matcher matcher = ATTRIBUTE_PATTERN.matcher(token);
    while (matcher.find()) {
      String name = matcher.group(1).toLowerCase(Locale.ENGLISH);
      String value = matcher.group(2) != null ? matcher.group(2) : (matcher.group(3) != null ? matcher.group(3) : matcher.group(4));
      result.put(name, unescapeEntities(value != null ? value : "")); //$NON-NLS-1$
    }

    return result;
  }

  private static void renderBlocks(Element container, StringBuilder out, URI base) {
    StringBuilder inline = new StringBuilder();

    for (Object child : container.children) {
      if (child instanceof String) {
        inline.append(renderText((String) child));
      } else {
        Element element = (Element) child;
        if (isBlock(element)) {
          flushParagraph(inline, out);
          renderBlock(element, out, base);
        } else {
          inline.append(renderInline(element, base));
        }
      }
    }

    flushParagraph(inline, out);
  }

  private static boolean isBlock(Element element) {
    return BLOCK_TAGS.contains(element.tag) || isRawBlock(element);
  }

  private static boolean isRawBlock(Element element) {
    if (!"div".equals(element.tag)) //$NON-NLS-1$
      return false;

    String cssClass = lower(element.attribute("class")); //$NON-NLS-1$
    return element.attribute("data-rssowl-media") != null //$NON-NLS-1$
        || element.attribute("data-rssowl-video") != null //$NON-NLS-1$
        || cssClass.contains("rssowl-video"); //$NON-NLS-1$
  }

  private static void renderBlock(Element element, StringBuilder out, URI base) {
    String tag = element.tag;

    if (isRawBlock(element)) {
      appendBlock(out, toHtml(element, base));
      return;
    }

    if (HEADING_TAGS.contains(tag)) {
      int level = tag.charAt(1) - '0';
      String content = renderInlineChildren(element, base).trim();
      if (content.length() > 0)
        appendBlock(out, repeat('#', level) + " " + content); //$NON-NLS-1$
      return;
    }

    if ("pre".equals(tag)) { //$NON-NLS-1$
      appendBlock(out, renderCodeBlock(element));
      return;
    }

    if ("hr".equals(tag)) { //$NON-NLS-1$
      appendBlock(out, "---"); //$NON-NLS-1$
      return;
    }

    if ("ul".equals(tag) || "ol".equals(tag)) { //$NON-NLS-1$ //$NON-NLS-2$
      String list = renderList(element, base, 0);
      if (list.length() > 0)
        appendBlock(out, list);
      return;
    }

    if ("blockquote".equals(tag)) { //$NON-NLS-1$
      StringBuilder inner = new StringBuilder();
      renderBlocks(element, inner, base);
      String quote = inner.toString().trim();
      if (quote.length() > 0)
        appendBlock(out, toBlockquote(quote));
      return;
    }

    if ("table".equals(tag)) { //$NON-NLS-1$
      renderTable(element, out, base);
      return;
    }

    if ("figure".equals(tag)) { //$NON-NLS-1$
      renderFigure(element, out, base);
      return;
    }

    if ("dl".equals(tag)) { //$NON-NLS-1$
      renderDefinitionList(element, out, base);
      return;
    }

    if (hasBlockChild(element)) {
      renderBlocks(element, out, base);
      return;
    }

    String content = renderInlineChildren(element, base).trim();
    if (content.length() > 0)
      appendParagraph(out, content);
  }

  private static void renderFigure(Element figure, StringBuilder out, URI base) {
    StringBuilder inline = new StringBuilder();

    for (Object child : figure.children) {
      if (child instanceof Element && "figcaption".equals(((Element) child).tag)) { //$NON-NLS-1$
        flushParagraph(inline, out);
        String caption = renderInlineChildren((Element) child, base).trim();
        if (caption.length() > 0)
          appendParagraph(out, "*" + caption + "*"); //$NON-NLS-1$ //$NON-NLS-2$
      } else if (child instanceof String) {
        inline.append(renderText((String) child));
      } else {
        Element element = (Element) child;
        if (isBlock(element)) {
          flushParagraph(inline, out);
          renderBlock(element, out, base);
        } else {
          inline.append(renderInline(element, base));
        }
      }
    }

    flushParagraph(inline, out);
  }

  private static void renderDefinitionList(Element list, StringBuilder out, URI base) {
    StringBuilder inline = new StringBuilder();

    for (Object child : list.children) {
      if (!(child instanceof Element))
        continue;

      Element element = (Element) child;
      flushParagraph(inline, out);

      if ("dt".equals(element.tag)) { //$NON-NLS-1$
        String term = renderInlineChildren(element, base).trim();
        if (term.length() > 0)
          appendParagraph(out, "**" + term + "**"); //$NON-NLS-1$ //$NON-NLS-2$
      } else if ("dd".equals(element.tag)) { //$NON-NLS-1$
        String definition = renderInlineChildren(element, base).trim();
        if (definition.length() > 0)
          appendParagraph(out, definition);
      }
    }

    flushParagraph(inline, out);
  }

  private static String renderList(Element list, URI base, int depth) {
    boolean ordered = "ol".equals(list.tag); //$NON-NLS-1$
    int counter = parseStart(list);
    StringBuilder result = new StringBuilder();

    for (Object child : list.children) {
      if (!(child instanceof Element) || !"li".equals(((Element) child).tag)) //$NON-NLS-1$
        continue;

      Element item = (Element) child;
      StringBuilder inline = new StringBuilder();
      List<Element> nested = new ArrayList<>();

      for (Object itemChild : item.children) {
        if (itemChild instanceof Element) {
          Element element = (Element) itemChild;
          if ("ul".equals(element.tag) || "ol".equals(element.tag)) //$NON-NLS-1$ //$NON-NLS-2$
            nested.add(element);
          else if (isBlock(element))
            inline.append(renderInlineChildren(element, base)).append(' ');
          else
            inline.append(renderInline(element, base));
        } else {
          inline.append(renderText((String) itemChild));
        }
      }

      String content = inline.toString().trim().replace("  \n", "  \n" + indent(depth + 1) + "  "); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      result.append(indent(depth)).append(ordered ? counter + ". " : "- ").append(content).append('\n'); //$NON-NLS-1$ //$NON-NLS-2$
      if (ordered)
        counter++;

      for (Element nestedList : nested)
        result.append(renderList(nestedList, base, depth + 1));
    }

    return result.toString();
  }

  private static int parseStart(Element list) {
    String value = list.attribute("start"); //$NON-NLS-1$
    if (StringUtils.isSet(value)) {
      try {
        return Integer.parseInt(value.trim());
      } catch (NumberFormatException e) {
        // Fall back to the default
      }
    }

    return 1;
  }

  private static String renderCodeBlock(Element pre) {
    String language = findLanguage(pre);
    String code = rawText(pre).trim();

    int fenceLength = 3;
    while (code.contains(repeat('`', fenceLength)))
      fenceLength++;

    String fence = repeat('`', fenceLength);
    StringBuilder result = new StringBuilder();
    result.append(fence);
    if (language.length() > 0)
      result.append(language);
    result.append('\n').append(code).append('\n').append(fence);
    return result.toString();
  }

  private static String findLanguage(Element pre) {
    String language = languageFromClass(pre.attribute("class")); //$NON-NLS-1$
    if (language.length() > 0)
      return language;

    for (Object child : pre.children) {
      if (child instanceof Element && "code".equals(((Element) child).tag)) //$NON-NLS-1$
        return languageFromClass(((Element) child).attribute("class")); //$NON-NLS-1$
    }

    return ""; //$NON-NLS-1$
  }

  private static String languageFromClass(String cssClass) {
    if (!StringUtils.isSet(cssClass))
      return ""; //$NON-NLS-1$

    Matcher matcher = LANGUAGE_PATTERN.matcher(lower(cssClass));
    return matcher.find() ? matcher.group(1) : ""; //$NON-NLS-1$
  }

  private static void renderTable(Element table, StringBuilder out, URI base) {
    List<Element> rows = new ArrayList<>();
    collectRows(table, rows);

    if (rows.isEmpty() || !isSimpleTable(rows)) {
      appendBlock(out, toHtml(table, base));
      return;
    }

    List<List<String>> cellsByRow = new ArrayList<>();
    int columns = 0;
    for (Element row : rows) {
      List<String> cells = new ArrayList<>();
      for (Element cell : children(row, CELL_TAGS))
        cells.add(renderTableCell(cell, base));
      cellsByRow.add(cells);
      columns = Math.max(columns, cells.size());
    }

    if (columns == 0) {
      appendBlock(out, toHtml(table, base));
      return;
    }

    StringBuilder result = new StringBuilder();
    appendTableRow(result, cellsByRow.get(0), columns);
    result.append('|');
    for (int i = 0; i < columns; i++)
      result.append(" --- |"); //$NON-NLS-1$
    result.append('\n');

    for (int i = 1; i < cellsByRow.size(); i++)
      appendTableRow(result, cellsByRow.get(i), columns);

    appendBlock(out, result.toString().trim());
  }

  private static void collectRows(Element element, List<Element> rows) {
    for (Object child : element.children) {
      if (!(child instanceof Element))
        continue;

      Element element2 = (Element) child;
      if ("tr".equals(element2.tag)) //$NON-NLS-1$
        rows.add(element2);
      else
        collectRows(element2, rows);
    }
  }

  private static boolean isSimpleTable(List<Element> rows) {
    for (Element row : rows) {
      for (Element cell : children(row, CELL_TAGS)) {
        if (isSpan(cell.attribute("colspan")) || isSpan(cell.attribute("rowspan"))) //$NON-NLS-1$ //$NON-NLS-2$
          return false;

        for (Object child : cell.children) {
          if (child instanceof Element) {
            Element element = (Element) child;
            if (isBlock(element) && !"p".equals(element.tag)) //$NON-NLS-1$
              return false;
          }
        }
      }
    }

    return true;
  }

  private static boolean isSpan(String value) {
    if (!StringUtils.isSet(value))
      return false;

    try {
      return Integer.parseInt(value.trim()) > 1;
    } catch (NumberFormatException e) {
      return true;
    }
  }

  private static String renderTableCell(Element cell, URI base) {
    String content = renderInlineChildren(cell, base).trim();
    content = content.replace("|", "\\|"); //$NON-NLS-1$ //$NON-NLS-2$
    content = content.replace("\n", "<br>"); //$NON-NLS-1$ //$NON-NLS-2$
    return content;
  }

  private static void appendTableRow(StringBuilder result, List<String> cells, int columns) {
    result.append('|');
    for (int i = 0; i < columns; i++) {
      String cell = i < cells.size() ? cells.get(i) : ""; //$NON-NLS-1$
      result.append(' ').append(cell).append(" |"); //$NON-NLS-1$
    }
    result.append('\n');
  }

  private static List<Element> children(Element parent, Set<String> tags) {
    List<Element> result = new ArrayList<>();
    for (Object child : parent.children) {
      if (child instanceof Element && tags.contains(((Element) child).tag))
        result.add((Element) child);
    }
    return result;
  }

  private static String renderInlineChildren(Element element, URI base) {
    StringBuilder result = new StringBuilder();
    for (Object child : element.children) {
      if (child instanceof String)
        result.append(renderText((String) child));
      else
        result.append(renderInline((Element) child, base));
    }
    return result.toString();
  }

  private static String renderInline(Element element, URI base) {
    String tag = element.tag;

    if ("br".equals(tag)) //$NON-NLS-1$
      return "  \n"; //$NON-NLS-1$

    if ("img".equals(tag)) //$NON-NLS-1$
      return renderImage(element, base);

    if ("a".equals(tag)) //$NON-NLS-1$
      return renderLink(element, base);

    if ("strong".equals(tag) || "b".equals(tag)) //$NON-NLS-1$ //$NON-NLS-2$
      return wrap(element, base, "**", "**"); //$NON-NLS-1$ //$NON-NLS-2$

    if ("em".equals(tag) || "i".equals(tag)) //$NON-NLS-1$ //$NON-NLS-2$
      return wrap(element, base, "*", "*"); //$NON-NLS-1$ //$NON-NLS-2$

    if ("del".equals(tag) || "s".equals(tag) || "strike".equals(tag)) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return wrap(element, base, "~~", "~~"); //$NON-NLS-1$ //$NON-NLS-2$

    if ("code".equals(tag) || CODE_TAGS.contains(tag)) { //$NON-NLS-1$
      String code = rawText(element);
      if (code.trim().length() == 0)
        return ""; //$NON-NLS-1$
      return inlineCode(code);
    }

    if (PASSTHROUGH_INLINE_TAGS.contains(tag))
      return "<" + tag + ">" + renderInlineChildren(element, base) + "</" + tag + ">"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

    return renderInlineChildren(element, base);
  }

  private static String wrap(Element element, URI base, String open, String close) {
    String content = renderInlineChildren(element, base).trim();
    if (content.length() == 0)
      return ""; //$NON-NLS-1$

    return open + content + close;
  }

  private static String inlineCode(String code) {
    String value = code.replace('\n', ' ').trim();
    if (value.indexOf('`') < 0)
      return "`" + value + "`"; //$NON-NLS-1$ //$NON-NLS-2$

    String fence = "``"; //$NON-NLS-1$
    while (value.contains(fence))
      fence += "`"; //$NON-NLS-1$

    return fence + " " + value + " " + fence; //$NON-NLS-1$ //$NON-NLS-2$
  }

  private static String renderImage(Element image, URI base) {
    String src = resolve(base, image.attribute("src")); //$NON-NLS-1$
    if (!StringUtils.isSet(src) || src.trim().toLowerCase(Locale.ENGLISH).startsWith("data:")) //$NON-NLS-1$
      return ""; //$NON-NLS-1$

    String alt = image.attribute("alt"); //$NON-NLS-1$
    StringBuilder result = new StringBuilder();
    result.append("![").append(escapeMarkdown(alt != null ? unescapeEntities(alt) : "")) //$NON-NLS-1$ //$NON-NLS-2$
        .append("](").append(escapeUrl(src)).append(')'); //$NON-NLS-1$

    String title = image.attribute("title"); //$NON-NLS-1$
    if (StringUtils.isSet(title)) {
      int index = result.lastIndexOf(")"); //$NON-NLS-1$
      result.insert(index, " \"" + escapeMarkdown(unescapeEntities(title)) + "\""); //$NON-NLS-1$ //$NON-NLS-2$
    }

    return result.toString();
  }

  private static String renderLink(Element link, URI base) {
    String content = renderInlineChildren(link, base).trim();
    if (content.length() == 0)
      return ""; //$NON-NLS-1$

    String href = resolve(base, link.attribute("href")); //$NON-NLS-1$
    if (!StringUtils.isSet(href) || isUnsafeUrl(href))
      return content;

    return "[" + content + "](" + escapeUrl(href) + ")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
  }

  private static String renderText(String text) {
    String value = unescapeEntities(text);
    value = value.replaceAll("[\\t\\r\\n ]+", " "); //$NON-NLS-1$ //$NON-NLS-2$
    if (value.trim().length() == 0)
      return value.length() > 0 ? " " : ""; //$NON-NLS-1$ //$NON-NLS-2$

    return escapeMarkdown(value);
  }

  private static String escapeMarkdown(String value) {
    StringBuilder result = new StringBuilder(value.length() + 8);
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      if (c == '\\' || c == '`' || c == '*' || c == '_' || c == '[' || c == ']' || c == '<' || c == '>')
        result.append('\\');
      result.append(c);
    }

    return result.toString();
  }

  private static String escapeUrl(String url) {
    return url.replace(" ", "%20").replace("(", "%28").replace(")", "%29").replace("\"", "%22"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$
  }

  private static void flushParagraph(StringBuilder inline, StringBuilder out) {
    String content = inline.toString().trim();
    inline.setLength(0);
    if (content.length() > 0)
      appendParagraph(out, content);
  }

  private static void appendParagraph(StringBuilder out, String content) {
    out.append(escapeLineStarts(content)).append('\n').append('\n');
  }

  private static void appendBlock(StringBuilder out, String block) {
    if (block.length() > 0)
      out.append(block).append('\n').append('\n');
  }

  private static String escapeLineStarts(String content) {
    StringBuilder result = new StringBuilder(content.length() + 4);
    int start = 0;
    while (start <= content.length()) {
      int end = content.indexOf('\n', start);
      if (end < 0)
        end = content.length();

      String line = content.substring(start, end);
      if (LINE_START_PATTERN.matcher(line).find())
        result.append('\\');
      result.append(line);

      if (end < content.length())
        result.append('\n');
      start = end + 1;
    }

    return result.toString();
  }

  private static String toBlockquote(String content) {
    StringBuilder result = new StringBuilder(content.length() + 8);
    int start = 0;
    while (start <= content.length()) {
      int end = content.indexOf('\n', start);
      if (end < 0)
        end = content.length();

      result.append("> ").append(content, start, end).append('\n'); //$NON-NLS-1$
      start = end + 1;
    }

    return result.toString().trim();
  }

  private static boolean hasBlockChild(Element element) {
    for (Object child : element.children) {
      if (child instanceof Element && isBlock((Element) child))
        return true;
    }
    return false;
  }

  private static boolean isUnsafeUrl(String url) {
    String value = url.trim().toLowerCase(Locale.ENGLISH);
    return value.startsWith("javascript:") || value.startsWith("vbscript:") || value.startsWith("data:"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
  }

  private static String resolve(URI base, String value) {
    if (!StringUtils.isSet(value))
      return null;

    String url = value.trim();
    if (isUnsafeUrl(url))
      return url;

    if (url.startsWith("#") || url.startsWith("data:") || url.startsWith("mailto:")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return url;

    try {
      URI uri = new URI(url);
      if (uri.isAbsolute())
        return uri.toString();
      if (base != null)
        return base.resolve(uri).toString();
    } catch (URISyntaxException e) {
      // Keep the value as it is
    }

    return url;
  }

  private static String rawText(Element element) {
    StringBuilder result = new StringBuilder();
    appendRawText(element, result);
    return result.toString();
  }

  private static void appendRawText(Element element, StringBuilder result) {
    for (Object child : element.children) {
      if (child instanceof String)
        result.append(unescapeEntities((String) child));
      else
        appendRawText((Element) child, result);
    }
  }

  private static String toHtml(Element element, URI base) {
    StringBuilder result = new StringBuilder();
    appendHtml(element, result, base);
    return result.toString();
  }

  private static void appendHtml(Element element, StringBuilder result, URI base) {
    if ("#root".equals(element.tag)) { //$NON-NLS-1$
      for (Object child : element.children) {
        if (child instanceof String)
          result.append(escapeHtml(unescapeEntities((String) child)));
        else
          appendHtml((Element) child, result, base);
      }
      return;
    }

    result.append('<').append(element.tag);

    for (Map.Entry<String, String> attribute : element.attributes.entrySet()) {
      String name = attribute.getKey();
      String value = attribute.getValue();
      if (isAllowedAttribute(element.tag, name) && StringUtils.isSet(value)) {
        if (("href".equals(name) || "src".equals(name)) && base != null) //$NON-NLS-1$ //$NON-NLS-2$
          value = resolve(base, value);
        result.append(' ').append(name).append("=\"").append(escapeHtml(value)).append('"'); //$NON-NLS-1$
      }
    }

    if (VOID_TAGS.contains(element.tag)) {
      result.append(" />"); //$NON-NLS-1$
      return;
    }

    result.append('>');
    for (Object child : element.children) {
      if (child instanceof String)
        result.append(escapeHtml(unescapeEntities((String) child)));
      else
        appendHtml((Element) child, result, base);
    }
    result.append("</").append(element.tag).append('>'); //$NON-NLS-1$
  }

  private static boolean isAllowedAttribute(String tag, String name) {
    if ("a".equals(tag)) //$NON-NLS-1$
      return "href".equals(name); //$NON-NLS-1$
    if ("img".equals(tag)) //$NON-NLS-1$
      return "src".equals(name) || "alt".equals(name) || "title".equals(name); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    if (CELL_TAGS.contains(tag))
      return "colspan".equals(name) || "rowspan".equals(name); //$NON-NLS-1$ //$NON-NLS-2$
    if ("ol".equals(tag)) //$NON-NLS-1$
      return "start".equals(name); //$NON-NLS-1$
    if ("div".equals(tag)) //$NON-NLS-1$
      return "class".equals(name) || name.startsWith("data-"); //$NON-NLS-1$ //$NON-NLS-2$
    if ("video".equals(tag) || "audio".equals(tag)) //$NON-NLS-1$ //$NON-NLS-2$
      return "controls".equals(name) || "playsinline".equals(name) || "preload".equals(name) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
          || "poster".equals(name) || "style".equals(name); //$NON-NLS-1$ //$NON-NLS-2$
    if ("source".equals(tag)) //$NON-NLS-1$
      return "src".equals(name) || "type".equals(name); //$NON-NLS-1$ //$NON-NLS-2$
    if ("iframe".equals(tag)) //$NON-NLS-1$
      return "src".equals(name) || "allowfullscreen".equals(name) || "frameborder".equals(name) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
          || "scrolling".equals(name) || "style".equals(name); //$NON-NLS-1$ //$NON-NLS-2$

    return false;
  }

  private static String escapeHtml(String value) {
    return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$
  }

  private static String unescapeEntities(String value) {
    if (value.indexOf('&') < 0)
      return value;

    Matcher matcher = ENTITY_PATTERN.matcher(value);
    StringBuffer result = new StringBuffer(value.length());
    while (matcher.find()) {
      String entity = matcher.group(1);
      String replacement = resolveEntity(entity);
      matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
    }
    matcher.appendTail(result);

    return result.toString();
  }

  private static String resolveEntity(String entity) {
    if (entity.startsWith("#")) { //$NON-NLS-1$
      try {
        int codePoint = entity.charAt(1) == 'x' || entity.charAt(1) == 'X'
            ? Integer.parseInt(entity.substring(2), 16)
            : Integer.parseInt(entity.substring(1));
        if (codePoint > 0 && codePoint <= Character.MAX_CODE_POINT)
          return new String(Character.toChars(codePoint));
      } catch (NumberFormatException e) {
        return "&" + entity + ";"; //$NON-NLS-1$ //$NON-NLS-2$
      }
      return "&" + entity + ";"; //$NON-NLS-1$ //$NON-NLS-2$
    }

    String replacement = ENTITIES.get(entity.toLowerCase(Locale.ENGLISH));
    return replacement != null ? replacement : "&" + entity + ";"; //$NON-NLS-1$ //$NON-NLS-2$
  }

  private static String repeat(char c, int count) {
    char[] chars = new char[count];
    java.util.Arrays.fill(chars, c);
    return new String(chars);
  }

  private static String indent(int depth) {
    return repeat(' ', depth * 2);
  }

  private static String lower(String value) {
    return value != null ? value.toLowerCase(Locale.ENGLISH) : ""; //$NON-NLS-1$
  }

  private static Set<String> set(String values) {
    Set<String> result = new HashSet<>();
    for (String value : values.split(" ")) //$NON-NLS-1$
      result.add(value);
    return result;
  }

  private static Map<String, String> createEntities() {
    Map<String, String> result = new HashMap<>();
    result.put("amp", "&"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("lt", "<"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("gt", ">"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("quot", "\""); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("apos", "'"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("nbsp", " "); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("ensp", " "); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("emsp", " "); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("thinsp", " "); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("shy", ""); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("copy", "\u00a9"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("reg", "\u00ae"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("trade", "\u2122"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("hellip", "\u2026"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("mdash", "\u2014"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("ndash", "\u2013"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("lsquo", "\u2018"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("rsquo", "\u2019"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("ldquo", "\u201c"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("rdquo", "\u201d"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("laquo", "\u00ab"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("raquo", "\u00bb"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("lsaquo", "\u2039"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("rsaquo", "\u203a"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("middot", "\u00b7"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("bull", "\u2022"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("dagger", "\u2020"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("Dagger", "\u2021"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("permil", "\u2030"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("prime", "\u2032"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("Prime", "\u2033"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("euro", "\u20ac"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("pound", "\u00a3"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("yen", "\u00a5"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("cent", "\u00a2"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("sect", "\u00a7"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("para", "\u00b6"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("deg", "\u00b0"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("plusmn", "\u00b1"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("times", "\u00d7"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("divide", "\u00f7"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("micro", "\u00b5"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("frac12", "\u00bd"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("frac14", "\u00bc"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("frac34", "\u00be"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("sup2", "\u00b2"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("sup3", "\u00b3"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("larr", "\u2190"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("uarr", "\u2191"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("rarr", "\u2192"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("darr", "\u2193"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("harr", "\u2194"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("le", "\u2264"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("ge", "\u2265"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("ne", "\u2260"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("asymp", "\u2248"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("equiv", "\u2261"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("infin", "\u221e"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("minus", "\u2212"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("sum", "\u2211"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("prod", "\u220f"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("radic", "\u221a"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("int", "\u222b"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("part", "\u2202"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("nabla", "\u2207"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("isin", "\u2208"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("notin", "\u2209"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("ni", "\u220b"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("forall", "\u2200"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("exist", "\u2203"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("empty", "\u2205"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("and", "\u2227"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("or", "\u2228"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("cap", "\u2229"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("cup", "\u222a"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("sub", "\u2282"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("sup", "\u2283"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("hearts", "\u2665"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("spades", "\u2660"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("clubs", "\u2663"); //$NON-NLS-1$ //$NON-NLS-2$
    result.put("diams", "\u2666"); //$NON-NLS-1$ //$NON-NLS-2$
    return result;
  }

  private static final class Element {
    private final String tag;
    private final Map<String, String> attributes;
    private final List<Object> children = new ArrayList<>();

    Element(String tag, Map<String, String> attributes) {
      this.tag = tag;
      this.attributes = attributes;
    }

    String attribute(String name) {
      return attributes.get(name);
    }
  }
}