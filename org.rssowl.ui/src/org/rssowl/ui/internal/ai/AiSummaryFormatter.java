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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders the plain text answer of the AI service as an HTML box that is
 * embedded at the top of a news article.
 *
 * @author RSSOwl Development Team
 */
public final class AiSummaryFormatter {

  /** Handler ID to regenerate the summary of a news */
  public static final String REFRESH_HANDLER_ID = "org.rssowl.ui.AiSummaryRefresh"; //$NON-NLS-1$

  /** Handler ID to copy the summary of a news */
  public static final String COPY_HANDLER_ID = "org.rssowl.ui.AiSummaryCopy"; //$NON-NLS-1$

  private static final Pattern BULLET_PATTERN = Pattern.compile("^[-*\\u2022]\\s+(.*)$"); //$NON-NLS-1$
  private static final Pattern BOLD_PATTERN = Pattern.compile("\\*\\*(.+?)\\*\\*"); //$NON-NLS-1$

  private AiSummaryFormatter() {
    // Do not instantiate
  }

  /**
   * @param summary the plain text summary.
   * @param newsId the ID of the news the summary belongs to.
   * @param withActions if <code>true</code>, links to regenerate and copy the
   * summary are added.
   * @return the HTML of the summary box.
   */
  public static String toHtml(String summary, long newsId, boolean withActions) {
    StringBuilder builder = new StringBuilder(512);

    builder.append("<div id=\"aiSummary").append(newsId).append("\" class=\"aiSummary\">\n"); //$NON-NLS-1$ //$NON-NLS-2$
    builder.append("<div class=\"aiSummaryTitle\">").append(Messages.AiSummaryFormatter_TITLE).append("</div>\n"); //$NON-NLS-1$ //$NON-NLS-2$
    builder.append("<div class=\"aiSummaryBody\">\n"); //$NON-NLS-1$
    builder.append(renderBody(summary));
    builder.append("</div>\n"); //$NON-NLS-1$

    if (withActions) {
      builder.append("<div class=\"aiSummaryActions\">"); //$NON-NLS-1$
      builder.append(actionLink(REFRESH_HANDLER_ID, newsId, Messages.AiSummaryFormatter_REGENERATE));
      builder.append("<span class=\"aiSummarySeparator\">&#183;</span>"); //$NON-NLS-1$
      builder.append(actionLink(COPY_HANDLER_ID, newsId, Messages.AiSummaryFormatter_COPY));
      builder.append("</div>\n"); //$NON-NLS-1$
    }

    builder.append("</div>\n"); //$NON-NLS-1$
    return builder.toString();
  }

  private static String renderBody(String summary) {
    StringBuilder builder = new StringBuilder(summary.length() * 2);
    StringBuilder paragraph = new StringBuilder();
    boolean inList = false;

    String[] lines = summary.replace('\r', '\n').split("\n", -1); //$NON-NLS-1$
    for (String line : lines) {
      String value = line.trim();

      if (value.length() == 0) {
        if (paragraph.length() > 0) {
          appendParagraph(builder, paragraph);
          paragraph.setLength(0);
        }

        if (inList) {
          builder.append("</ul>\n"); //$NON-NLS-1$
          inList = false;
        }

        continue;
      }

      Matcher bullet = BULLET_PATTERN.matcher(value);
      if (bullet.matches()) {
        if (paragraph.length() > 0) {
          appendParagraph(builder, paragraph);
          paragraph.setLength(0);
        }

        if (!inList) {
          builder.append("<ul>\n"); //$NON-NLS-1$
          inList = true;
        }

        builder.append("<li>").append(formatInline(bullet.group(1))).append("</li>\n"); //$NON-NLS-1$ //$NON-NLS-2$
      } else {
        if (inList) {
          builder.append("</ul>\n"); //$NON-NLS-1$
          inList = false;
        }

        if (paragraph.length() > 0)
          paragraph.append(' ');
        paragraph.append(value);
      }
    }

    if (paragraph.length() > 0)
      appendParagraph(builder, paragraph);

    if (inList)
      builder.append("</ul>\n"); //$NON-NLS-1$

    return builder.toString();
  }

  private static void appendParagraph(StringBuilder builder, StringBuilder paragraph) {
    builder.append("<p>").append(formatInline(paragraph.toString())).append("</p>\n"); //$NON-NLS-1$ //$NON-NLS-2$
  }

  private static String formatInline(String text) {
    String escaped = escape(text);
    Matcher matcher = BOLD_PATTERN.matcher(escaped);
    StringBuffer result = new StringBuffer(escaped.length());
    while (matcher.find())
      matcher.appendReplacement(result, "<b>" + Matcher.quoteReplacement(matcher.group(1)) + "</b>"); //$NON-NLS-1$ //$NON-NLS-2$

    matcher.appendTail(result);
    return result.toString();
  }

  private static String actionLink(String handlerId, long newsId, String label) {
    StringBuilder link = new StringBuilder();
    link.append("<a class=\"aiSummaryAction\" href=\"rssowl://").append(handlerId).append('?').append(newsId).append("\">"); //$NON-NLS-1$ //$NON-NLS-2$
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