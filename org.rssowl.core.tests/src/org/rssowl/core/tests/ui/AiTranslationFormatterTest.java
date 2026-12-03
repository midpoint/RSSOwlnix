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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.rssowl.ui.internal.ai.AiTranslationFormatter;

/**
 * Tests the rendering of AI generated translations.
 *
 * @author RSSOwl Development Team
 */
public class AiTranslationFormatterTest {

  /**
   * Tests that the translation box is rendered with markdown and all actions.
   */
  @Test
  public void testRenderTranslation() {
    String translation = "First **paragraph**.\n\n- One\n- Two";
    String html = AiTranslationFormatter.toHtml(translation, 42, true);

    assertTrue(html.startsWith("<div id=\"aiTranslation42\" class=\"aiTranslation\">"));
    assertTrue(html.contains("<strong>paragraph</strong>"));
    assertTrue(html.contains("<li>One</li>"));
    assertTrue(html.contains("rssowl://org.rssowl.ui.AiTranslationRefresh?42"));
    assertTrue(html.contains("rssowl://org.rssowl.ui.AiTranslationCopy?42"));
    assertTrue(html.contains("rssowl://org.rssowl.ui.AiTranslationOriginal?42"));
  }

  /**
   * Tests that action links are omitted for standalone rendering.
   */
  @Test
  public void testRenderWithoutActions() {
    String html = AiTranslationFormatter.toHtml("Only translated text.", 7, false);

    assertFalse(html.contains("aiTranslationActions"));
    assertTrue(html.contains("<p>Only translated text.</p>"));
  }
}
