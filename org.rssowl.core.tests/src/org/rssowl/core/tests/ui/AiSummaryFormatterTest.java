/*   **********************************************************************  **
 **   Copyright notice                                                       **
 **                                                                          **
 **   (c) 2005-2009 RSSOwl Development Team                                  **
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
import org.rssowl.ui.internal.ai.AiSummaryFormatter;
import org.rssowl.ui.internal.ai.AiSummaryService;
import org.rssowl.ui.internal.ai.Messages;

/**
 * Tests the rendering of AI generated summaries.
 *
 * @author RSSOwl Development Team
 */
public class AiSummaryFormatterTest {

  /**
   * Tests that paragraphs and bullets are rendered and markup is escaped.
   */
  @Test
  public void testRenderSummary() {
    String summary = "A <b>short</b> abstract.\n\n- First **point**\n- Second point";
    String html = AiSummaryFormatter.toHtml(summary, 42, true);

    assertTrue(html.startsWith("<div id=\"aiSummary42\" class=\"aiSummary\">"));
    assertTrue(html.contains("<p>A &lt;b&gt;short&lt;/b&gt; abstract.</p>"));
    assertTrue(html.contains("<li>First <b>point</b></li>"));
    assertTrue(html.contains("<li>Second point</li>"));
    assertTrue(html.contains("rssowl://org.rssowl.ui.AiSummaryRefresh?42"));
    assertTrue(html.contains("rssowl://org.rssowl.ui.AiSummaryCopy?42"));
  }

  /**
   * Tests that action links are omitted for standalone rendering.
   */
  @Test
  public void testRenderWithoutActions() {
    String html = AiSummaryFormatter.toHtml("Only text.", 7, false);

    assertFalse(html.contains("aiSummaryActions"));
    assertTrue(html.contains("<p>Only text.</p>"));
  }

  /**
   * Tests the conversion of HTML article content to plain text.
   */
  @Test
  public void testPlainText() {
    String html = "<p>Hello&nbsp;World &amp; more</p><br><p>Second <b>line</b></p>";
    String text = AiSummaryService.toPlainText(html);

    assertEquals("Hello World & more\n\nSecond line", text);
  }

  /**
   * Tests that every message of the AI summary bundle is available.
   *
   * @throws Exception in case reflection fails.
   */
  @Test
  public void testMessagesLoaded() throws Exception {
    for (java.lang.reflect.Field field : Messages.class.getFields()) {
      if (java.lang.reflect.Modifier.isStatic(field.getModifiers()) && field.getType() == String.class)
        assertTrue("Missing message: " + field.getName(), field.get(null) != null);
    }
  }

  /**
   * Tests that leading bullets without any paragraph are still rendered.
   */
  @Test
  public void testBulletsOnly() {
    String html = AiSummaryFormatter.toHtml("- One\n- Two", 1, false);

    assertTrue(html.contains("<ul>"));
    assertTrue(html.contains("<li>One</li>"));
    assertTrue(html.contains("<li>Two</li>"));
    assertFalse(html.contains("<p>"));
  }
}