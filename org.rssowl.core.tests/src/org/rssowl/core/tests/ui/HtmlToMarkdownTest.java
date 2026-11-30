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

package org.rssowl.core.tests.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.rssowl.ui.internal.util.HtmlToMarkdown;
import org.rssowl.ui.internal.util.MarkdownRenderer;

import java.net.URI;

/**
 * Tests the conversion of extracted article HTML to Markdown and the rendering
 * of that Markdown back to HTML.
 *
 * @author RSSOwl Development Team
 */
public class HtmlToMarkdownTest {

  /**
   * Tests headings, paragraphs and emphasis.
   */
  @Test
  public void testHeadingsAndParagraphs() {
    String html = "<div class=\"rssowl-article\"><h2>Title</h2><p>Hello <strong>World</strong> and <em>friends</em>.</p></div>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertTrue(markdown.contains("## Title")); //$NON-NLS-1$
    assertTrue(markdown.contains("Hello **World** and *friends*.")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("<h2>Title</h2>")); //$NON-NLS-1$
    assertTrue(rendered.contains("<strong>World</strong>")); //$NON-NLS-1$
    assertTrue(rendered.contains("<em>friends</em>")); //$NON-NLS-1$
  }

  /**
   * Tests links, images and lists.
   */
  @Test
  public void testLinksImagesAndLists() {
    String html = "<p>See <a href=\"https://example.com/page\">the site</a></p>" //$NON-NLS-1$
        + "<p><img src=\"https://example.com/image.png\" alt=\"Picture\" /></p>" //$NON-NLS-1$
        + "<ul><li>One</li><li>Two</li></ul>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertTrue(markdown.contains("[the site](https://example.com/page)")); //$NON-NLS-1$
    assertTrue(markdown.contains("![Picture](https://example.com/image.png)")); //$NON-NLS-1$
    assertTrue(markdown.contains("- One")); //$NON-NLS-1$
    assertTrue(markdown.contains("- Two")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("<a href=\"https://example.com/page\">the site</a>")); //$NON-NLS-1$
    assertTrue(rendered.contains("<img src=\"https://example.com/image.png\" alt=\"Picture\" />")); //$NON-NLS-1$
    assertTrue(rendered.contains("<ul>")); //$NON-NLS-1$
    assertTrue(rendered.contains("<li>One</li>")); //$NON-NLS-1$
  }

  /**
   * Tests nested ordered lists and their start value.
   */
  @Test
  public void testNestedLists() {
    String html = "<ol start=\"3\"><li>First<ul><li>Nested</li></ul></li></ol>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertTrue(markdown.contains("3. First")); //$NON-NLS-1$
    assertTrue(markdown.contains("  - Nested")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("<ol start=\"3\">")); //$NON-NLS-1$
    assertTrue(rendered.contains("<ul>")); //$NON-NLS-1$
    assertTrue(rendered.contains("<li>Nested</li>")); //$NON-NLS-1$
  }

  /**
   * Tests fenced code blocks with a language.
   */
  @Test
  public void testCodeBlock() {
    String html = "<pre><code class=\"language-java\">int a = 1;\nif (a &lt; 2) {}</code></pre>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertTrue(markdown.contains("```java")); //$NON-NLS-1$
    assertTrue(markdown.contains("int a = 1;")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("<pre><code class=\"language-java\">")); //$NON-NLS-1$
    assertTrue(rendered.contains("if (a &lt; 2) {}")); //$NON-NLS-1$
  }

  /**
   * Tests the conversion of simple tables into GFM tables.
   */
  @Test
  public void testTable() {
    String html = "<table><tr><th>A</th><th>B</th></tr>" //$NON-NLS-1$
        + "<tr><td>1</td><td>2</td></tr></table>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertTrue(markdown.contains("| A | B |")); //$NON-NLS-1$
    assertTrue(markdown.contains("| --- | --- |")); //$NON-NLS-1$
    assertTrue(markdown.contains("| 1 | 2 |")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("<table>")); //$NON-NLS-1$
    assertTrue(rendered.contains("<th>A</th>")); //$NON-NLS-1$
    assertTrue(rendered.contains("<td>1</td>")); //$NON-NLS-1$
  }

  /**
   * Tests that tables with merged cells are kept as HTML to avoid data loss.
   */
  @Test
  public void testComplexTable() {
    String html = "<table><tr><td colspan=\"2\">Merged</td></tr><tr><td>1</td><td>2</td></tr></table>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertTrue(markdown.contains("<table>")); //$NON-NLS-1$
    assertTrue(markdown.contains("colspan=\"2\"")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("<table>")); //$NON-NLS-1$
    assertTrue(rendered.contains("colspan=\"2\"")); //$NON-NLS-1$
    assertTrue(rendered.contains("Merged")); //$NON-NLS-1$
  }

  /**
   * Tests that media placeholders survive the Markdown round trip.
   */
  @Test
  public void testMediaPlaceholder() {
    String html = "<div class=\"rssowl-video\" data-rssowl-video=\"tencent\" data-app-id=\"1\" data-file-id=\"2\"></div>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertTrue(markdown.contains("data-rssowl-video=\"tencent\"")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("data-rssowl-video=\"tencent\"")); //$NON-NLS-1$
    assertTrue(rendered.contains("data-file-id=\"2\"")); //$NON-NLS-1$
  }

  /**
   * Tests blockquotes and horizontal rules.
   */
  @Test
  public void testBlockquoteAndRule() {
    String html = "<blockquote><p>Quoted</p></blockquote><hr/>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertTrue(markdown.contains("> Quoted")); //$NON-NLS-1$
    assertTrue(markdown.contains("---")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("<blockquote>")); //$NON-NLS-1$
    assertTrue(rendered.contains("<p>Quoted</p>")); //$NON-NLS-1$
    assertTrue(rendered.contains("<hr/>")); //$NON-NLS-1$
  }

  /**
   * Tests that HTML and Markdown syntax in the article text stays literal.
   */
  @Test
  public void testEscaping() {
    String html = "<p>&lt;script&gt; and *stars*</p>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertTrue(markdown.contains("\\<script\\>")); //$NON-NLS-1$
    assertTrue(markdown.contains("\\*stars\\*")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("&lt;script&gt;")); //$NON-NLS-1$
    assertTrue(rendered.contains("*stars*")); //$NON-NLS-1$
    assertFalse(rendered.contains("<script>")); //$NON-NLS-1$
  }

  /**
   * Tests that text resembling a heading or list marker stays a paragraph.
   */
  @Test
  public void testLineStartEscaping() {
    String html = "<p># not a heading</p><p>- not a list</p>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertTrue(markdown.contains("\\# not a heading")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("<p># not a heading</p>")); //$NON-NLS-1$
    assertTrue(rendered.contains("<p>- not a list</p>")); //$NON-NLS-1$
    assertFalse(rendered.contains("<h1>")); //$NON-NLS-1$
  }

  /**
   * Tests that inline code and unsafe links are handled properly.
   */
  @Test
  public void testInlineCodeAndUnsafeLinks() {
    String html = "<p>Use <code>a|b</code> and <a href=\"javascript:alert(1)\">this</a></p>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    assertFalse(markdown.contains("javascript:")); //$NON-NLS-1$
    assertTrue(markdown.contains("`a|b`")); //$NON-NLS-1$

    String rendered = MarkdownRenderer.toHtml(markdown);
    assertTrue(rendered.contains("<code>a|b</code>")); //$NON-NLS-1$
    assertTrue(rendered.contains("this")); //$NON-NLS-1$
    assertFalse(rendered.contains("<a href=\"javascript:")); //$NON-NLS-1$
  }

  /**
   * Tests that relative links are resolved against the article URI.
   */
  @Test
  public void testRelativeLinkResolution() {
    URI base = URI.create("https://example.com/posts/1"); //$NON-NLS-1$
    String html = "<p><a href=\"/home\">Home</a></p>"; //$NON-NLS-1$

    String markdown = HtmlToMarkdown.toMarkdown(html, base);
    assertEquals("[Home](https://example.com/home)", markdown); //$NON-NLS-1$
  }
}