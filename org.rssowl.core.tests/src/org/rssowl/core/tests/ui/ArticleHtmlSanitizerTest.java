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
import org.rssowl.ui.internal.util.ArticleHtmlSanitizer;

/**
 * Tests that article content cannot run code or open windows on its own.
 *
 * @author RSSOwl Development Team
 */
public class ArticleHtmlSanitizerTest {

  /**
   * Tests that scripts are removed together with their content.
   */
  @Test
  public void testRemovesScripts() {
    String html = "<p>Text</p><script>window.open('https://example.com');</script><p>More</p>"; //$NON-NLS-1$
    String result = ArticleHtmlSanitizer.sanitize(html);

    assertFalse(result.contains("<script")); //$NON-NLS-1$
    assertFalse(result.contains("window.open")); //$NON-NLS-1$
    assertTrue(result.contains("Text")); //$NON-NLS-1$
    assertTrue(result.contains("More")); //$NON-NLS-1$
  }

  /**
   * Tests that an unclosed script tag is removed as well.
   */
  @Test
  public void testRemovesOrphanScriptTag() {
    String result = ArticleHtmlSanitizer.sanitize("<p>Text</p><script src=\"x.js\">"); //$NON-NLS-1$

    assertEquals(false, result.contains("script")); //$NON-NLS-1$
  }

  /**
   * Tests that meta refresh, base and link elements are removed.
   */
  @Test
  public void testRemovesRedirectElements() {
    String html = "<head><meta http-equiv=\"refresh\" content=\"0;url=https://example.com\"><base href=\"https://example.com/\"></head><p>Text</p>"; //$NON-NLS-1$
    String result = ArticleHtmlSanitizer.sanitize(html);

    assertFalse(result.contains("<meta")); //$NON-NLS-1$
    assertFalse(result.contains("<base")); //$NON-NLS-1$
    assertTrue(result.contains("Text")); //$NON-NLS-1$
  }

  /**
   * Tests that inline event handlers and script URLs are removed.
   */
  @Test
  public void testRemovesInlineHandlers() {
    String html = "<p onclick=\"location.href='https://example.com'\">Text</p><a href=\"javascript:alert(1)\">Link</a>"; //$NON-NLS-1$
    String result = ArticleHtmlSanitizer.sanitize(html);

    assertFalse(result.contains("onclick")); //$NON-NLS-1$
    assertFalse(result.contains("javascript:")); //$NON-NLS-1$
    assertTrue(result.contains("Text")); //$NON-NLS-1$
    assertTrue(result.contains("Link")); //$NON-NLS-1$
  }

  /**
   * Tests that embedded documents are removed. Their scripts run in the same
   * window as the article and can open popups on their own.
   */
  @Test
  public void testRemovesEmbeddedDocuments() {
    String html = "<p>Text</p><iframe src=\"https://example.com/frame\">Your browser does not support frames</iframe>" //$NON-NLS-1$
        + "<object data=\"movie.swf\"></object><embed src=\"sound.swf\">"; //$NON-NLS-1$
    String result = ArticleHtmlSanitizer.sanitize(html);

    assertFalse(result.contains("<iframe")); //$NON-NLS-1$
    assertFalse(result.contains("does not support")); //$NON-NLS-1$
    assertFalse(result.contains("<object")); //$NON-NLS-1$
    assertFalse(result.contains("<embed")); //$NON-NLS-1$
    assertTrue(result.contains("Text")); //$NON-NLS-1$
  }

  /**
   * Tests that an event handler after a slash is removed. HTML uses the slash
   * as attribute separator, so it must not hide an inline handler.
   */
  @Test
  public void testRemovesSlashSeparatedHandler() {
    String html = "<svg/onload=\"location.href='https://example.com'\"></svg><img src=\"a.png\"/onerror=\"alert(1)\">"; //$NON-NLS-1$
    String result = ArticleHtmlSanitizer.sanitize(html);

    assertFalse(result.contains("onload")); //$NON-NLS-1$
    assertFalse(result.contains("onerror")); //$NON-NLS-1$
    assertTrue(result.contains("a.png")); //$NON-NLS-1$
  }

  /**
   * Tests that ordinary markup is left untouched.
   */
  @Test
  public void testKeepsRegularContent() {
    String html = "<div class=\"content\"><p style=\"color: red;\">Text <a href=\"https://example.com\">Link</a></p><img src=\"a.png\"/></div>"; //$NON-NLS-1$
    String result = ArticleHtmlSanitizer.sanitize(html);

    assertEquals(html, result);
  }
}
