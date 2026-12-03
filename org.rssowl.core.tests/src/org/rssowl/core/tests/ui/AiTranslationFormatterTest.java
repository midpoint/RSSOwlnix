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
import org.rssowl.ui.internal.ai.AiTranslationFormatter;

import java.util.List;

/**
 * Tests the rendering of AI generated translations.
 *
 * @author RSSOwl Development Team
 */
public class AiTranslationFormatterTest {

  /**
   * Tests that the article is split into its natural paragraphs.
   */
  @Test
  public void testSplitIntoBlocks() {
    String html = "<p>First paragraph.</p><p>Second <b>paragraph</b>.</p><img src=\"x.png\"/>";

    List<String> blocks = AiTranslationFormatter.splitIntoBlocks(html);

    assertEquals(3, blocks.size());
    assertEquals("First paragraph.", blocks.get(0));
    assertEquals("Second **paragraph**.", blocks.get(1));
  }

  /**
   * Tests that paragraphs separated by double line breaks survive the hard
   * line breaks of the markdown conversion.
   */
  @Test
  public void testSplitByLineBreaks() {
    String html = "<div>One<br>continues.<br><br>Two.<br><br>Three.</div>"; //$NON-NLS-1$

    List<String> blocks = AiTranslationFormatter.splitIntoBlocks(html);

    assertEquals(3, blocks.size());
    assertEquals("Two.", blocks.get(1)); //$NON-NLS-1$
    assertEquals("Three.", blocks.get(2)); //$NON-NLS-1$
  }

  /**
   * Tests that a translation without separators is split by blank lines.
   */
  @Test
  public void testSplitTranslationFallback() {
    List<String> blocks = AiTranslationFormatter.splitTranslation("One.\n\nTwo.", 2); //$NON-NLS-1$

    assertEquals(2, blocks.size());
  }

  /**
   * Tests that paired paragraphs are rendered one below the other.
   */
  @Test
  public void testRenderBelowOriginal() {
    String translation = AiTranslationFormatter.joinBlocks(List.of("第一段。", "第二段。")); //$NON-NLS-1$ //$NON-NLS-2$
    String html = AiTranslationFormatter.render("<p>First.</p><p>Second.</p>", translation, 42, true, false); //$NON-NLS-1$ //$NON-NLS-2$

    assertTrue(html.contains("<div id=\"aiTranslation42\" class=\"aiTranslation\">")); //$NON-NLS-1$
    assertTrue(html.contains("div class=\"aiOriginalParagraph\"")); //$NON-NLS-1$
    assertTrue(html.contains("div class=\"aiTranslatedParagraph\"")); //$NON-NLS-1$
    assertEquals(html.indexOf("First.") < html.indexOf("第一段。"), true); //$NON-NLS-1$ //$NON-NLS-2$
    assertEquals(html.indexOf("第一段。") < html.indexOf("Second."), true); //$NON-NLS-1$ //$NON-NLS-2$
    assertTrue(html.contains("rssowl://org.rssowl.ui.AiTranslationRefresh?42")); //$NON-NLS-1$
    assertTrue(html.contains("rssowl://org.rssowl.ui.AiTranslationCopy?42")); //$NON-NLS-1$
  }

  /**
  * Tests that an image paragraph is rendered only once, and not below itself
  * as an untranslated paragraph.
  */
  @Test
  public void testRenderImageOnce() {
    String translation = AiTranslationFormatter.joinBlocks(List.of("Text.", "![A picture](a.png)", "More.")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    String html = AiTranslationFormatter.render("<p>Text.</p><p><img src=\"a.png\" alt=\"A picture\"/></p><p>More.</p>", translation, 9, false, false); //$NON-NLS-1$

    assertEquals(1, html.split("a.png", -1).length - 1); //$NON-NLS-1$
    assertEquals(2, html.split("aiTranslatedParagraph", -1).length - 1); //$NON-NLS-1$

    /* A service that rewrites the image parentheses must not duplicate it */
    String rewritten = AiTranslationFormatter.render("<p><img src=\"b.png\" alt=\"B\"/></p>", "![B]（b.png）", 10, false, false); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    assertEquals(1, rewritten.split("b.png", -1).length - 1); //$NON-NLS-1$

    /* Embedded media is raw html without text and must not be duplicated */
    String media = "<div class=\"rssowl-video\" data-rssowl-video=\"1\"><video controls poster=\"v.jpg\"><source src=\"v.mp4\" type=\"video/mp4\"/></video></div>"; //$NON-NLS-1$
    String mediaHtml = AiTranslationFormatter.render(media, media, 11, false, false); //$NON-NLS-1$
    assertEquals(1, mediaHtml.split("v\\.mp4", -1).length - 1); //$NON-NLS-1$
  }

  /**
   * Tests that the original is omitted when only the translation is shown.
   */
  @Test
  public void testRenderTranslationOnly() {
    String translation = AiTranslationFormatter.joinBlocks(List.of("第一段。", "第二段。")); //$NON-NLS-1$ //$NON-NLS-2$
    String html = AiTranslationFormatter.render("<p>First.</p><p>Second.</p>", translation, 7, false, true); //$NON-NLS-1$ //$NON-NLS-2$

    assertFalse(html.contains("First.")); //$NON-NLS-1$
    assertFalse(html.contains("aiTranslationActions")); //$NON-NLS-1$
    assertTrue(html.contains("第一段。")); //$NON-NLS-1$
    assertEquals(2, html.split("aiTranslatedParagraph", -1).length - 1); //$NON-NLS-1$
  }

  /**
   * Tests the fallback when the number of paragraphs does not match.
   */
  @Test
  public void testRenderUnpaired() {
    String html = AiTranslationFormatter.render("<p>First.</p><p>Second.</p>", "Merged translation.", 3, false, false); //$NON-NLS-1$ //$NON-NLS-2$

    assertTrue(html.contains("First.")); //$NON-NLS-1$
    assertTrue(html.contains("<p>Merged translation.</p>")); //$NON-NLS-1$
    assertFalse(html.contains("aiOriginalParagraph")); //$NON-NLS-1$
  }

  /**
   * Tests the language mapping of the DeepLX engine.
   */
  @Test
  public void testDeepLXLanguage() {
    assertEquals("ZH", org.rssowl.ui.internal.ai.AiTranslationService.normalizeDeepLXLanguage("Chinese")); //$NON-NLS-1$ //$NON-NLS-2$
    assertEquals("ZH", org.rssowl.ui.internal.ai.AiTranslationService.normalizeDeepLXLanguage("中文")); //$NON-NLS-1$ //$NON-NLS-2$
    assertEquals("JA", org.rssowl.ui.internal.ai.AiTranslationService.normalizeDeepLXLanguage("ja")); //$NON-NLS-1$ //$NON-NLS-2$
    assertEquals("FR", org.rssowl.ui.internal.ai.AiTranslationService.normalizeDeepLXLanguage("fr")); //$NON-NLS-1$ //$NON-NLS-2$
  }
}
