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

package org.rssowl.ui.internal.util;

import java.util.regex.Pattern;

/**
 * Removes the parts of an article that can run code or open windows on their
 * own. Feed content is arbitrary HTML, so it may contain scripts, event
 * attributes or meta refresh tags that automatically send the reader to an
 * external site as soon as the article is displayed.
 *
 * @author RSSOwl Development Team
 */
public final class ArticleHtmlSanitizer {

  /* Scripts are removed together with their content */
  private static final Pattern SCRIPT_ELEMENT_PATTERN = Pattern.compile("(?is)<\\s*script\\b[^>]*>.*?<\\s*/\\s*script\\s*>"); //$NON-NLS-1$

  /* Orphan script tags that are not closed properly */
  private static final Pattern ORPHAN_SCRIPT_TAG_PATTERN = Pattern.compile("(?is)<\\s*/?\\s*script\\b[^>]*>"); //$NON-NLS-1$

  /* Elements that can redirect the page or change how relative links resolve */
  private static final Pattern REDIRECT_ELEMENT_PATTERN = Pattern.compile("(?is)<\\s*(?:meta|base|link)\\b[^>]*>"); //$NON-NLS-1$

  /* Inline event handlers run script as soon as the reader interacts. HTML
   * allows a slash as attribute separator and, after a quoted value, even no
   * separator at all, so "/onerror=" and ""onerror=" must be caught too. */
  private static final Pattern EVENT_ATTRIBUTE_PATTERN = Pattern.compile("(?i)[\\s/\"']on[a-z]{2,}\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)"); //$NON-NLS-1$

  /* Embedded documents load third-party pages, whose scripts can open windows */
  private static final Pattern IFRAME_ELEMENT_PATTERN = Pattern.compile("(?is)<\\s*iframe\\b[^>]*>.*?<\\s*/\\s*iframe\\s*>"); //$NON-NLS-1$
  private static final Pattern EMBEDDED_DOCUMENT_PATTERN = Pattern.compile("(?is)<\\s*/?\\s*(?:iframe|frame|frameset|object|embed|applet|portal)\\b[^>]*>"); //$NON-NLS-1$

  /* Script URLs load or navigate when the element is rendered */
  private static final Pattern SCRIPT_URL_PATTERN = Pattern.compile("(?i)\\s+(?:href|src|action|formaction|poster|background|data)\\s*=\\s*" //$NON-NLS-1$
      + "(?:\"\\s*(?:javascript|vbscript)\\s*:[^\"]*\"|'\\s*(?:javascript|vbscript)\\s*:[^']*'|(?:javascript|vbscript)\\s*:[^\\s>]+)"); //$NON-NLS-1$

  /* srcdoc embeds a complete document into an attribute */
  private static final Pattern SRCDOC_ATTRIBUTE_PATTERN = Pattern.compile("(?i)\\ssrcdoc\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)"); //$NON-NLS-1$

  private ArticleHtmlSanitizer() {
    // Do not instantiate
  }

  /**
   * @param html the content of an article.
   * @return the content without elements and attributes that run code or open
   * windows automatically.
   */
  public static String sanitize(String html) {
    if (html == null || html.length() == 0)
      return html;

    /* Cheap checks first, most articles contain none of these */
    String result = html;
    if (containsIgnoreCase(result, "<script")) //$NON-NLS-1$
      result = removeScripts(result);
    if (containsIgnoreCase(result, "<meta") || containsIgnoreCase(result, "<base") || containsIgnoreCase(result, "<link")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      result = REDIRECT_ELEMENT_PATTERN.matcher(result).replaceAll(""); //$NON-NLS-1$
    if (containsIgnoreCase(result, "srcdoc")) //$NON-NLS-1$
      result = SRCDOC_ATTRIBUTE_PATTERN.matcher(result).replaceAll(""); //$NON-NLS-1$
    /* Embedded documents load third-party pages that can open windows */
    result = IFRAME_ELEMENT_PATTERN.matcher(result).replaceAll(""); //$NON-NLS-1$
    result = EMBEDDED_DOCUMENT_PATTERN.matcher(result).replaceAll(""); //$NON-NLS-1$
    if (containsIgnoreCase(result, "javascript:") || containsIgnoreCase(result, "vbscript:")) //$NON-NLS-1$ //$NON-NLS-2$
      result = SCRIPT_URL_PATTERN.matcher(result).replaceAll(""); //$NON-NLS-1$

    /* Attributes may be separated by any whitespace or a slash */
    result = EVENT_ATTRIBUTE_PATTERN.matcher(result).replaceAll(""); //$NON-NLS-1$

    return result;
  }

  /* Scripts are removed as a whole, stray tags are removed afterwards */
  private static String removeScripts(String html) {
    String result = SCRIPT_ELEMENT_PATTERN.matcher(html).replaceAll(""); //$NON-NLS-1$
    return ORPHAN_SCRIPT_TAG_PATTERN.matcher(result).replaceAll(""); //$NON-NLS-1$
  }

  private static boolean containsIgnoreCase(String text, String search) {
    int length = search.length();
    for (int i = 0; i <= text.length() - length; i++) {
      if (text.regionMatches(true, i, search, 0, length))
        return true;
    }

    return false;
  }
}
