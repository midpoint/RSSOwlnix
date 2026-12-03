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

package org.rssowl.ui.internal.ai;

import org.rssowl.core.util.StringUtils;
import org.rssowl.ui.internal.util.MarkdownRenderer;

/**
 * Renders the plain text translation of an AI service as an HTML box that is
 * embedded at the top of a news article.
 *
 * @author RSSOwl Development Team
 */
public final class AiTranslationFormatter {

  /** Handler ID to retranslate the news */
  public static final String REFRESH_HANDLER_ID = "org.rssowl.ui.AiTranslationRefresh"; //$NON-NLS-1$

  /** Handler ID to copy the translation of a news */
  public static final String COPY_HANDLER_ID = "org.rssowl.ui.AiTranslationCopy"; //$NON-NLS-1$

  /** Handler ID to hide the translation and show the original again */
  public static final String ORIGINAL_HANDLER_ID = "org.rssowl.ui.AiTranslationOriginal"; //$NON-NLS-1$

  private AiTranslationFormatter() {
    // Do not instantiate
  }

  /**
   * @param translation the plain text or markdown translation.
   * @param newsId the ID of the news the translation belongs to.
   * @param withActions if <code>true</code>, links to retranslate and copy
   * the translation are added.
   * @return the HTML of the translation box.
   */
  public static String toHtml(String translation, long newsId, boolean withActions) {
    StringBuilder builder = new StringBuilder(512);

    builder.append("<div id=\"aiTranslation").append(newsId).append("\" class=\"aiTranslation\">\n"); //$NON-NLS-1$ //$NON-NLS-2$
    builder.append("<div class=\"aiTranslationTitle\">").append(Messages.AiTranslationFormatter_TITLE).append("</div>\n"); //$NON-NLS-1$ //$NON-NLS-2$
    builder.append("<div class=\"aiTranslationBody\">\n"); //$NON-NLS-1$
    builder.append(MarkdownRenderer.toHtml(translation));
    builder.append("</div>\n"); //$NON-NLS-1$

    if (withActions) {
      builder.append("<div class=\"aiTranslationActions\">"); //$NON-NLS-1$
      builder.append(actionLink(REFRESH_HANDLER_ID, newsId, Messages.AiTranslationFormatter_REGENERATE));
      builder.append("<span class=\"aiTranslationSeparator\">&#183;</span>"); //$NON-NLS-1$
      builder.append(actionLink(COPY_HANDLER_ID, newsId, Messages.AiTranslationFormatter_COPY));
      builder.append("<span class=\"aiTranslationSeparator\">&#183;</span>"); //$NON-NLS-1$
      builder.append(actionLink(ORIGINAL_HANDLER_ID, newsId, Messages.AiTranslationFormatter_VIEW_ORIGINAL));
      builder.append("</div>\n"); //$NON-NLS-1$
    }

    builder.append("</div>\n"); //$NON-NLS-1$
    return builder.toString();
  }

  private static String actionLink(String handlerId, long newsId, String label) {
    StringBuilder link = new StringBuilder();
    link.append("<a class=\"aiTranslationAction\" href=\"rssowl://").append(handlerId).append('?').append(newsId).append("\">"); //$NON-NLS-1$ //$NON-NLS-2$
    link.append(escape(label));
    link.append("</a>"); //$NON-NLS-1$
    return link.toString();
  }

  private static String escape(String text) {
    if (!StringUtils.isSet(text))
      return ""; //$NON-NLS-1$

    return text.replace("&", "&amp;") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("<", "&lt;") //$NON-NLS-1$ //$NON-NLS-2$
        .replace(">", "&gt;") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("\"", "&quot;"); //$NON-NLS-1$ //$NON-NLS-2$
  }
}
