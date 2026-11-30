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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders the Markdown produced by {@link HtmlToMarkdown} back into safe HTML
 * for the article view. The supported subset covers headings, paragraphs,
 * emphasis, links, images, lists, blockquotes, fenced code blocks, GFM tables
 * and horizontal rules. Raw HTML blocks are only passed through for the media
 * placeholders and complex tables created by {@link HtmlToMarkdown}.
 *
 * @author RSSOwl Development Team
 */
public final class MarkdownRenderer {

  private static final Pattern HEADING_PATTERN = Pattern.compile("^\\s{0,3}(#{1,6})\\s+(.*)$"); //$NON-NLS-1$

  private static final Pattern FENCE_PATTERN = Pattern.compile("^\\s{0,3}(`{3,})(.*)$"); //$NON-NLS-1$

  private static final Pattern HR_PATTERN = Pattern.compile("^\\s{0,3}(?:(?:-\\s*){3,}|(?:\\*\\s*){3,})$"); //$NON-NLS-1$

  private static final Pattern LIST_PATTERN = Pattern.compile("^(\\s*)(?:([0-9]+)[.)]|([-*+]))\\s+(.*)$"); //$NON-NLS-1$

  private static final Pattern QUOTE_PATTERN = Pattern.compile("^\\s{0,3}>\\s?(.*)$"); //$NON-NLS-1$

  private static final Pattern TABLE_SEPARATOR_PATTERN = Pattern.compile("^\\s*\\|?\\s*:?-{2,}:?\\s*(?:\\|\\s*:?-{2,}:?\\s*)*\\|?\\s*$"); //$NON-NLS-1$

  private static final Pattern RAW_HTML_PATTERN = Pattern.compile("^\\s*<(table|div|figure)\\b", Pattern.CASE_INSENSITIVE); //$NON-NLS-1$

  private static final Pattern INLINE_HTML_PATTERN = Pattern.compile("^</?(?:sub|sup|u|mark|ins|q|cite|small|big|br)\\s*/?>"); //$NON-NLS-1$

  private static final Pattern SCRIPT_PATTERN = Pattern.compile("(?is)<(script|style)[^>]*>.*?</\\1>"); //$NON-NLS-1$

  private static final Pattern EVENT_ATTRIBUTE_PATTERN = Pattern.compile("(?i)\\son[a-z]+\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)"); //$NON-NLS-1$

  private static final Pattern UNSAFE_ATTRIBUTE_PATTERN = Pattern.compile("(?i)\\s(href|src)\\s*=\\s*([\"'])\\s*(?:javascript|vbscript|data):[^\"']*\\2"); //$NON-NLS-1$

  private MarkdownRenderer() {
    // Do not instantiate
  }

  /**
   * Renders the given Markdown into safe HTML.
   *
   * @param markdown the Markdown to render.
   * @return the rendered HTML.
   */
  public static String toHtml(String markdown) {
    if (markdown == null || markdown.length() == 0)
      return ""; //$NON-NLS-1$

    String normalized = markdown.replace("\r\n", "\n").replace('\r', '\n'); //$NON-NLS-1$ //$NON-NLS-2$
    String[] lines = normalized.split("\n", -1); //$NON-NLS-1$

    StringBuilder result = new StringBuilder(markdown.length() * 2);
    renderBlocks(lines, 0, lines.length, result);

    return result.toString();
  }

  private static int renderBlocks(String[] lines, int index, int end, StringBuilder out) {
    while (index < end) {
      String line = lines[index];

      if (isBlank(line)) {
        index++;
        continue;
      }

      Matcher fence = FENCE_PATTERN.matcher(line);
      if (fence.find()) {
        index = renderCodeBlock(lines, index, end, out);
        continue;
      }

      if (RAW_HTML_PATTERN.matcher(line).find()) {
        index = renderRawHtml(lines, index, end, out);
        continue;
      }

      Matcher heading = HEADING_PATTERN.matcher(line);
      if (heading.find()) {
        int level = heading.group(1).length();
        out.append("<h").append(level).append('>') //$NON-NLS-1$
            .append(inline(heading.group(2))).append("</h").append(level).append(">\n"); //$NON-NLS-1$ //$NON-NLS-2$
        index++;
        continue;
      }

      if (HR_PATTERN.matcher(line).matches()) {
        out.append("<hr/>\n"); //$NON-NLS-1$
        index++;
        continue;
      }

      if (QUOTE_PATTERN.matcher(line).find()) {
        index = renderBlockquote(lines, index, end, out);
        continue;
      }

      if (isTableStart(lines, index, end)) {
        index = renderTable(lines, index, end, out);
        continue;
      }

      if (LIST_PATTERN.matcher(line).find()) {
        index = renderList(lines, index, end, out);
        continue;
      }

      index = renderParagraph(lines, index, end, out);
    }

    return index;
  }

  private static int renderParagraph(String[] lines, int index, int end, StringBuilder out) {
    StringBuilder paragraph = new StringBuilder();
    while (index < end) {
      String line = lines[index];
      if (isBlank(line) || isBlockStart(lines, index, end))
        break;

      if (paragraph.length() > 0)
        paragraph.append('\n');
      paragraph.append(line.replaceAll("^\\s+", "")); //$NON-NLS-1$ //$NON-NLS-2$
      index++;
    }

    if (paragraph.length() > 0)
      out.append("<p>").append(inline(paragraph.toString())).append("</p>\n"); //$NON-NLS-1$ //$NON-NLS-2$

    return index;
  }

  private static boolean isBlockStart(String[] lines, int index, int end) {
    String line = lines[index];
    if (FENCE_PATTERN.matcher(line).find() || RAW_HTML_PATTERN.matcher(line).find())
      return true;
    if (HEADING_PATTERN.matcher(line).find() || HR_PATTERN.matcher(line).matches())
      return true;
    if (QUOTE_PATTERN.matcher(line).find() || LIST_PATTERN.matcher(line).find())
      return true;
    return isTableStart(lines, index, end);
  }

  private static int renderCodeBlock(String[] lines, int index, int end, StringBuilder out) {
    Matcher fence = FENCE_PATTERN.matcher(lines[index]);
    fence.find();
    int fenceLength = fence.group(1).length();
    String info = fence.group(2).trim();
    int languageEnd = 0;
    while (languageEnd < info.length() && !Character.isWhitespace(info.charAt(languageEnd)))
      languageEnd++;
    String language = sanitizeLanguage(info.substring(0, languageEnd));

    StringBuilder code = new StringBuilder();
    index++;
    while (index < end) {
      String line = lines[index];
      Matcher closing = FENCE_PATTERN.matcher(line);
      if (closing.find() && closing.group(1).length() >= fenceLength && closing.group(2).trim().length() == 0)
        break;

      code.append(line).append('\n');
      index++;
    }

    if (index < end)
      index++;

    out.append("<pre><code"); //$NON-NLS-1$
    if (language.length() > 0)
      out.append(" class=\"language-").append(language).append('"'); //$NON-NLS-1$
    out.append('>').append(escapeHtml(code.toString())).append("</code></pre>\n"); //$NON-NLS-1$

    return index;
  }

  private static String sanitizeLanguage(String language) {
    StringBuilder result = new StringBuilder(language.length());
    for (int i = 0; i < language.length(); i++) {
      char c = language.charAt(i);
      if (Character.isLetterOrDigit(c) || c == '_' || c == '+' || c == '-' || c == '.')
        result.append(c);
    }
    return result.toString();
  }

  private static int renderRawHtml(String[] lines, int index, int end, StringBuilder out) {
    Matcher matcher = RAW_HTML_PATTERN.matcher(lines[index]);
    matcher.find();
    String tag = matcher.group(1).toLowerCase(Locale.ENGLISH);

    StringBuilder html = new StringBuilder();
    int depth = 0;
    while (index < end) {
      String line = lines[index];
      if (isBlank(line) && depth == 0)
        break;

      html.append(line).append('\n');
      depth += countTag(line, tag, false);
      depth -= countTag(line, tag, true);
      index++;

      if (depth <= 0)
        break;
    }

    out.append(sanitizeRawHtml(html.toString())).append('\n');
    return index;
  }

  private static int countTag(String line, String tag, boolean closing) {
    int count = 0;
    int index = 0;
    String marker = (closing ? "</" : "<") + tag; //$NON-NLS-1$ //$NON-NLS-2$
    String lower = line.toLowerCase(Locale.ENGLISH);
    while ((index = lower.indexOf(marker, index)) >= 0) {
      int next = index + marker.length();
      char following = next < lower.length() ? lower.charAt(next) : ' ';
      if (!Character.isLetterOrDigit(following) && following != '-' && following != '_')
        count++;
      index = next;
    }
    return count;
  }

  private static String sanitizeRawHtml(String html) {
    String result = SCRIPT_PATTERN.matcher(html).replaceAll(""); //$NON-NLS-1$
    result = EVENT_ATTRIBUTE_PATTERN.matcher(result).replaceAll(""); //$NON-NLS-1$
    result = UNSAFE_ATTRIBUTE_PATTERN.matcher(result).replaceAll(""); //$NON-NLS-1$
    return result;
  }

  private static int renderBlockquote(String[] lines, int index, int end, StringBuilder out) {
    List<String> quoteLines = new ArrayList<>();
    while (index < end) {
      Matcher matcher = QUOTE_PATTERN.matcher(lines[index]);
      if (!matcher.find())
        break;

      quoteLines.add(matcher.group(1));
      index++;
    }

    StringBuilder inner = new StringBuilder();
    renderBlocks(quoteLines.toArray(new String[0]), 0, quoteLines.size(), inner);
    out.append("<blockquote>\n").append(inner).append("</blockquote>\n"); //$NON-NLS-1$ //$NON-NLS-2$

    return index;
  }

  private static boolean isTableStart(String[] lines, int index, int end) {
    if (index + 1 >= end)
      return false;

    String line = lines[index];
    if (line.indexOf('|') < 0 || !isTableSeparator(lines[index + 1]))
      return false;

    return true;
  }

  private static boolean isTableSeparator(String line) {
    return line.indexOf('-') >= 0 && TABLE_SEPARATOR_PATTERN.matcher(line).matches();
  }

  private static int renderTable(String[] lines, int index, int end, StringBuilder out) {
    List<String> headers = splitTableRow(lines[index]);
    List<String> alignments = parseAlignments(lines[index + 1]);
    index += 2;

    List<List<String>> rows = new ArrayList<>();
    while (index < end && !isBlank(lines[index]) && lines[index].indexOf('|') >= 0) {
      rows.add(splitTableRow(lines[index]));
      index++;
    }

    out.append("<table>\n<thead>\n<tr>\n"); //$NON-NLS-1$
    for (int i = 0; i < headers.size(); i++) {
      out.append("<th"); //$NON-NLS-1$
      appendAlignment(out, alignments, i);
      out.append('>').append(inline(headers.get(i).trim())).append("</th>\n"); //$NON-NLS-1$
    }
    out.append("</tr>\n</thead>\n"); //$NON-NLS-1$

    if (!rows.isEmpty()) {
      out.append("<tbody>\n"); //$NON-NLS-1$
      for (List<String> row : rows) {
        out.append("<tr>\n"); //$NON-NLS-1$
        for (int i = 0; i < row.size(); i++) {
          out.append("<td"); //$NON-NLS-1$
          appendAlignment(out, alignments, i);
          out.append('>').append(inline(row.get(i).trim())).append("</td>\n"); //$NON-NLS-1$
        }
        out.append("</tr>\n"); //$NON-NLS-1$
      }
      out.append("</tbody>\n"); //$NON-NLS-1$
    }

    out.append("</table>\n"); //$NON-NLS-1$
    return index;
  }

  private static void appendAlignment(StringBuilder out, List<String> alignments, int index) {
    if (index < alignments.size() && alignments.get(index).length() > 0)
      out.append(" style=\"text-align: ").append(alignments.get(index)).append('"'); //$NON-NLS-1$
  }

  private static List<String> parseAlignments(String line) {
    List<String> result = new ArrayList<>();
    for (String cell : splitTableRow(line)) {
      String value = cell.trim();
      boolean left = value.startsWith(":"); //$NON-NLS-1$
      boolean right = value.endsWith(":"); //$NON-NLS-1$
      if (left && right)
        result.add("center"); //$NON-NLS-1$
      else if (right)
        result.add("right"); //$NON-NLS-1$
      else if (left)
        result.add("left"); //$NON-NLS-1$
      else
        result.add(""); //$NON-NLS-1$
    }
    return result;
  }

  private static List<String> splitTableRow(String line) {
    List<String> cells = new ArrayList<>();
    StringBuilder cell = new StringBuilder();
    for (int i = 0; i < line.length(); i++) {
      char c = line.charAt(i);
      if (c == '\\' && i + 1 < line.length() && line.charAt(i + 1) == '|') {
        cell.append('|');
        i++;
      } else if (c == '|') {
        cells.add(cell.toString());
        cell.setLength(0);
      } else {
        cell.append(c);
      }
    }
    cells.add(cell.toString());

    if (!cells.isEmpty() && cells.get(0).trim().length() == 0)
      cells.remove(0);
    if (!cells.isEmpty() && cells.get(cells.size() - 1).trim().length() == 0)
      cells.remove(cells.size() - 1);

    return cells;
  }

  private static int renderList(String[] lines, int index, int end, StringBuilder out) {
    int baseIndent = indentOf(lines[index]);
    boolean ordered = isOrdered(lines[index]);

    Matcher first = LIST_PATTERN.matcher(lines[index]);
    first.find();
    int start = ordered ? Integer.parseInt(first.group(2)) : 1;

    if (ordered && start != 1)
      out.append("<ol start=\"").append(start).append("\">\n"); //$NON-NLS-1$ //$NON-NLS-2$
    else
      out.append(ordered ? "<ol>\n" : "<ul>\n"); //$NON-NLS-1$ //$NON-NLS-2$

    while (index < end) {
      String line = lines[index];
      if (isBlank(line))
        break;

      int indent = indentOf(line);
      if (indent != baseIndent || isOrdered(line) != ordered || !LIST_PATTERN.matcher(line).find())
        break;

      Matcher item = LIST_PATTERN.matcher(line);
      item.find();
      StringBuilder content = new StringBuilder(item.group(4));
      index++;

      while (index < end) {
        String next = lines[index];
        if (isBlank(next) || indentOf(next) <= baseIndent)
          break;
        if (LIST_PATTERN.matcher(next).find())
          break;
        content.append(' ').append(next.trim());
        index++;
      }

      out.append("<li>").append(inline(content.toString())); //$NON-NLS-1$

      while (index < end && !isBlank(lines[index]) && indentOf(lines[index]) > baseIndent && LIST_PATTERN.matcher(lines[index]).find())
        index = renderList(lines, index, end, out);

      out.append("</li>\n"); //$NON-NLS-1$
    }

    out.append(ordered ? "</ol>\n" : "</ul>\n"); //$NON-NLS-1$ //$NON-NLS-2$
    return index;
  }

  private static boolean isOrdered(String line) {
    Matcher matcher = LIST_PATTERN.matcher(line);
    return matcher.find() && matcher.group(2) != null;
  }

  private static int indentOf(String line) {
    int index = 0;
    while (index < line.length() && (line.charAt(index) == ' ' || line.charAt(index) == '\t'))
      index++;
    return index;
  }

  private static boolean isBlank(String line) {
    return line == null || line.trim().length() == 0;
  }

  private static String inline(String text) {
    StringBuilder out = new StringBuilder(text.length() + 16);
    int index = 0;
    int length = text.length();

    while (index < length) {
      char c = text.charAt(index);

      if (c == '\\' && index + 1 < length) {
        appendEscaped(out, text.charAt(index + 1));
        index += 2;
        continue;
      }

      if (c == '`') {
        int run = countRun(text, index, '`');
        int closing = findRun(text, index + run, run, '`');
        if (closing >= 0) {
          String code = text.substring(index + run, closing);
          if (code.length() > 2 && code.startsWith(" ") && code.endsWith(" ")) //$NON-NLS-1$ //$NON-NLS-2$
            code = code.substring(1, code.length() - 1);
          out.append("<code>").append(escapeHtml(code)).append("</code>"); //$NON-NLS-1$ //$NON-NLS-2$
          index = closing + run;
          continue;
        }
      }

      if (c == '!' && index + 1 < length && text.charAt(index + 1) == '[') {
        int consumed = appendImage(text, index, out);
        if (consumed > 0) {
          index = consumed;
          continue;
        }
      }

      if (c == '[') {
        int consumed = appendLink(text, index, out);
        if (consumed > 0) {
          index = consumed;
          continue;
        }
      }

      if (c == '*') {
        int run = Math.min(countRun(text, index, '*'), 2);
        int closing = findRun(text, index + run, run, '*');
        if (run > 0 && closing >= 0) {
          String inner = inline(text.substring(index + run, closing));
          String tag = run == 2 ? "strong" : "em"; //$NON-NLS-1$ //$NON-NLS-2$
          out.append('<').append(tag).append('>').append(inner).append("</").append(tag).append('>'); //$NON-NLS-1$
          index = closing + run;
          continue;
        }
      }

      if (c == '~' && index + 1 < length && text.charAt(index + 1) == '~') {
        int closing = text.indexOf("~~", index + 2); //$NON-NLS-1$
        if (closing >= 0) {
          out.append("<del>").append(inline(text.substring(index + 2, closing))).append("</del>"); //$NON-NLS-1$ //$NON-NLS-2$
          index = closing + 2;
          continue;
        }
      }

      if (c == '<') {
        Matcher matcher = INLINE_HTML_PATTERN.matcher(text);
        matcher.region(index, length);
        if (matcher.lookingAt()) {
          out.append(matcher.group());
          index = matcher.end();
          continue;
        }
      }

      if (c == '\n') {
        if (endsWithHardBreak(out)) {
          out.setLength(out.length() - 2);
          out.append("<br/>\n"); //$NON-NLS-1$
        } else {
          out.append(' ');
        }
        index++;
        continue;
      }

      if (c == '\r') {
        index++;
        continue;
      }

      if (c == '\t') {
        out.append(' ');
        index++;
        continue;
      }

      appendEscaped(out, c);
      index++;
    }

    return out.toString();
  }

  private static boolean endsWithHardBreak(StringBuilder out) {
    int length = out.length();
    return length >= 2 && out.charAt(length - 1) == ' ' && out.charAt(length - 2) == ' ';
  }

  private static int appendImage(String text, int index, StringBuilder out) {
    int closing = findClosingBracket(text, index + 2);
    if (closing < 0 || closing + 1 >= text.length() || text.charAt(closing + 1) != '(')
      return 0;

    Destination destination = parseDestination(text, closing + 2);
    if (destination == null)
      return 0;

    String alt = text.substring(index + 2, closing);
    String url = sanitizeUrl(destination.url);
    if (url == null) {
      out.append(inline(alt));
      return destination.end;
    }

    out.append("<img src=\"").append(escapeAttribute(url)).append("\" alt=\"") //$NON-NLS-1$ //$NON-NLS-2$
        .append(escapeAttribute(stripMarkdown(alt))).append('"');
    if (destination.title.length() > 0)
      out.append(" title=\"").append(escapeAttribute(destination.title)).append('"'); //$NON-NLS-1$
    out.append(" />"); //$NON-NLS-1$

    return destination.end;
  }

  private static int appendLink(String text, int index, StringBuilder out) {
    int closing = findClosingBracket(text, index + 1);
    if (closing < 0 || closing + 1 >= text.length() || text.charAt(closing + 1) != '(')
      return 0;

    Destination destination = parseDestination(text, closing + 2);
    if (destination == null)
      return 0;

    String label = text.substring(index + 1, closing);
    String url = sanitizeUrl(destination.url);
    if (url == null) {
      out.append(inline(label));
      return destination.end;
    }

    out.append("<a href=\"").append(escapeAttribute(url)).append('"'); //$NON-NLS-1$
    if (destination.title.length() > 0)
      out.append(" title=\"").append(escapeAttribute(destination.title)).append('"'); //$NON-NLS-1$
    out.append('>').append(inline(label)).append("</a>"); //$NON-NLS-1$

    return destination.end;
  }

  private static int findClosingBracket(String text, int start) {
    int depth = 0;
    for (int i = start; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '\\') {
        i++;
        continue;
      }
      if (c == '[')
        depth++;
      else if (c == ']') {
        if (depth == 0)
          return i;
        depth--;
      }
    }
    return -1;
  }

  private static Destination parseDestination(String text, int start) {
    int index = start;
    int length = text.length();
    while (index < length && Character.isWhitespace(text.charAt(index)))
      index++;

    String url;
    if (index < length && text.charAt(index) == '<') {
      int end = text.indexOf('>', index + 1);
      if (end < 0)
        return null;
      url = text.substring(index + 1, end);
      index = end + 1;
    } else {
      int end = index;
      while (end < length) {
        char c = text.charAt(end);
        if (Character.isWhitespace(c) || c == ')')
          break;
        end++;
      }
      url = text.substring(index, end);
      index = end;
    }

    while (index < length && Character.isWhitespace(text.charAt(index)))
      index++;

    String title = ""; //$NON-NLS-1$
    if (index < length && (text.charAt(index) == '"' || text.charAt(index) == '\'')) {
      char quote = text.charAt(index);
      int end = text.indexOf(quote, index + 1);
      if (end < 0)
        return null;
      title = text.substring(index + 1, end);
      index = end + 1;
      while (index < length && Character.isWhitespace(text.charAt(index)))
        index++;
    }

    if (index >= length || text.charAt(index) != ')')
      return null;

    return new Destination(url, title, index + 1);
  }

  private static String sanitizeUrl(String url) {
    if (url == null)
      return null;

    String value = url.trim();
    if (value.length() == 0)
      return null;

    String lower = value.toLowerCase(Locale.ENGLISH);
    if (lower.startsWith("javascript:") || lower.startsWith("vbscript:") || lower.startsWith("data:")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return null;

    return value;
  }

  private static String stripMarkdown(String value) {
    return value.replace("**", "").replace("*", "").replace("`", ""); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$
  }

  private static int countRun(String text, int start, char c) {
    int index = start;
    while (index < text.length() && text.charAt(index) == c)
      index++;
    return index - start;
  }

  private static int findRun(String text, int start, int length, char c) {
    if (length <= 0)
      return -1;

    int index = start;
    while (index < text.length()) {
      int run = countRun(text, index, c);
      if (run >= length)
        return index;
      if (run == 0)
        index++;
      else
        index += run;
    }

    return -1;
  }

  private static void appendEscaped(StringBuilder out, char c) {
    switch (c) {
      case '&':
        out.append("&amp;"); //$NON-NLS-1$
        break;
      case '<':
        out.append("&lt;"); //$NON-NLS-1$
        break;
      case '>':
        out.append("&gt;"); //$NON-NLS-1$
        break;
      case '"':
        out.append("&quot;"); //$NON-NLS-1$
        break;
      default:
        out.append(c);
    }
  }

  private static String escapeHtml(String value) {
    StringBuilder result = new StringBuilder(value.length() + 16);
    for (int i = 0; i < value.length(); i++)
      appendEscaped(result, value.charAt(i));
    return result.toString();
  }

  private static String escapeAttribute(String value) {
    return escapeHtml(value).replace("'", "&#39;"); //$NON-NLS-1$ //$NON-NLS-2$
  }

  private static final class Destination {
    private final String url;
    private final String title;
    private final int end;

    Destination(String url, String title, int end) {
      this.url = url;
      this.title = title;
      this.end = end;
    }
  }
}