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

import org.rssowl.ui.internal.util.HtmlToMarkdown;
import org.rssowl.ui.internal.util.MarkdownRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Splits an article into natural paragraphs and renders the translation
 * paragraph by paragraph, either below the original or as the only content.
 *
 * @author RSSOwl Development Team
 */
public final class AiTranslationFormatter {

  /** Handler ID to retranslate the news */
  public static final String REFRESH_HANDLER_ID = "org.rssowl.ui.AiTranslationRefresh"; //$NON-NLS-1$

  /** Handler ID to copy the translation of a news */
  public static final String COPY_HANDLER_ID = "org.rssowl.ui.AiTranslationCopy"; //$NON-NLS-1$

  /** Separator between the translatable paragraphs */
  public static final String BLOCK_SEPARATOR = "<<<PARA>>>"; //$NON-NLS-1$

  /* Separates paragraphs; tolerates the spaces of markdown hard line breaks */
  private static final String BLANK_LINE = "\\n(?:[ \\t\\u00A0]*\\n)+"; //$NON-NLS-1$

  /* Width of the column used to cut long blocks into translatable pieces */
  private static final int MAX_BLOCK_CHARS = 1500;

  private AiTranslationFormatter() {
    // Do not instantiate
  }

  /**
   * Splits the content of an article into markdown blocks, one per natural
   * paragraph. Blocks that only contain an image are kept as they are so that
   * the layout of the article is not lost.
   *
   * @param html the article content as HTML.
   * @return the paragraphs of the article in markdown.
   */
  public static List<String> splitIntoBlocks(String html) {
    List<String> blocks = new ArrayList<>();
    if (html == null || html.length() == 0)
      return blocks;

    String markdown = HtmlToMarkdown.toMarkdown(html, null);
    if (markdown.length() == 0)
      return blocks;

    /* Blank lines may contain trailing spaces of hard line breaks */
    for (String block : markdown.split(BLANK_LINE)) {
      String value = block.trim();
      while (value.length() > MAX_BLOCK_CHARS) {
        int end = value.lastIndexOf(' ', MAX_BLOCK_CHARS);
        if (end <= 0)
          end = MAX_BLOCK_CHARS;
        blocks.add(value.substring(0, end).trim());
        value = value.substring(end).trim();
      }

      if (value.length() > 0)
        blocks.add(value);
    }

    return blocks;
  }

  /**
   * @param blocks the blocks to join.
   * @return the blocks separated by {@link #BLOCK_SEPARATOR}.
   */
  public static String joinBlocks(List<String> blocks) {
    return String.join("\n\n" + BLOCK_SEPARATOR + "\n\n", blocks); //$NON-NLS-1$ //$NON-NLS-2$
  }

  /**
   * Splits a cached translation into paragraphs. Services may drop the
   * separator, so blank lines are used as a fallback when the separators do
   * not produce the expected number of paragraphs.
   *
   * @param translation the cached translation.
   * @param expectedBlocks the number of paragraphs of the original article.
   * @return the translated blocks.
   */
  public static List<String> splitTranslation(String translation, int expectedBlocks) {
    List<String> blocks = split(translation, Pattern.quote(BLOCK_SEPARATOR));
    if (blocks.size() != expectedBlocks || blocks.size() == 1)
      blocks = split(translation, BLANK_LINE);

    return blocks;
  }

  private static List<String> split(String text, String regex) {
    List<String> blocks = new ArrayList<>();
    if (text == null)
      return blocks;

    String normalized = text.replace("\r\n", "\n").replace('\r', '\n'); //$NON-NLS-1$ //$NON-NLS-2$
    for (String block : normalized.split(regex)) {
      String value = block.trim();
      if (value.length() > 0)
        blocks.add(value);
    }

    return blocks;
  }

  /**
   * Renders the original article and its translation. When both are split into
   * the same number of paragraphs, each translated paragraph is shown directly
   * below its original. Otherwise the original is shown as a whole followed by
   * the translation.
   *
   * @param originalHtml the original content of the news.
   * @param translation the markdown translation.
   * @param newsId the ID of the news the translation belongs to.
   * @param withActions if <code>true</code>, links to retranslate and copy the
   * translation are added.
   * @param translationOnly if <code>true</code>, only the translation is shown.
   * @return the HTML of the article and the translation.
   */
  public static String render(String originalHtml, String translation, long newsId, boolean withActions, boolean translationOnly) {
    List<String> blocks = splitIntoBlocks(originalHtml);
    List<String> translated = splitTranslation(translation, blocks.size());
    boolean paired = blocks.size() == translated.size() && blocks.size() > 0;

    StringBuilder builder = new StringBuilder(1024);

    /* Keep the original above the translation box when paragraphs cannot be paired */
    if (!paired && !translationOnly && originalHtml != null)
      builder.append(originalHtml).append("\n"); //$NON-NLS-1$

    builder.append("<div id=\"aiTranslation").append(newsId).append("\" class=\"aiTranslation\">\n"); //$NON-NLS-1$ //$NON-NLS-2$
    builder.append("<div class=\"aiTranslationTitle\">").append(Messages.AiTranslationFormatter_TITLE).append("</div>\n"); //$NON-NLS-1$ //$NON-NLS-2$
    builder.append("<div class=\"aiTranslationBody\">\n"); //$NON-NLS-1$

    if (paired) {
      for (int i = 0; i < blocks.size(); i++) {
        String block = blocks.get(i);

        /* Images and other non-text blocks are shown once, they are not translated */
        if (!isText(block)) {
          builder.append("<div class=\"aiOriginalParagraph\">"); //$NON-NLS-1$
          builder.append(MarkdownRenderer.toHtml(block));
          builder.append("</div>\n"); //$NON-NLS-1$
          continue;
        }

        if (!translationOnly) {
          builder.append("<div class=\"aiOriginalParagraph\">"); //$NON-NLS-1$
          builder.append(MarkdownRenderer.toHtml(block));
          builder.append("</div>\n"); //$NON-NLS-1$
        }

        builder.append("<div class=\"aiTranslatedParagraph\">"); //$NON-NLS-1$
        builder.append(MarkdownRenderer.toHtml(translated.get(i)));
        builder.append("</div>\n"); //$NON-NLS-1$
      }
    } else {
      /* The original already shows the images, only text is added below it */
      List<String> text = new ArrayList<>();
      for (String block : translated) {
        if (isText(block))
          text.add(block);
      }

      /* Without the original, its images are still shown once */
      if (translationOnly) {
        for (String block : blocks) {
          if (!isText(block))
            builder.append(MarkdownRenderer.toHtml(block));
        }
      }

      builder.append(MarkdownRenderer.toHtml(String.join("\n\n", text))); //$NON-NLS-1$
    }

    builder.append("</div>\n"); //$NON-NLS-1$

    if (withActions) {
      builder.append("<div class=\"aiTranslationActions\">"); //$NON-NLS-1$
      builder.append(actionLink(REFRESH_HANDLER_ID, newsId, Messages.AiTranslationFormatter_REGENERATE));
      builder.append("<span class=\"aiTranslationSeparator\">&#183;</span>"); //$NON-NLS-1$
      builder.append(actionLink(COPY_HANDLER_ID, newsId, Messages.AiTranslationFormatter_COPY));
      builder.append("</div>\n"); //$NON-NLS-1$
    }

    builder.append("</div>\n"); //$NON-NLS-1$
    return builder.toString();
  }

  /**
   * @param block a markdown block of the article.
   * @return <code>true</code> if the block contains text that can be translated,
   * <code>false</code> for images and other non-text blocks.
   */
  static boolean isText(String block) {
    /* Services sometimes rewrite the parentheses of images to full width */
    String text = block.replaceAll("!\\[[^\\]]*\\][(（][^)）]*[)）]", " "); //$NON-NLS-1$ //$NON-NLS-2$

    /* Embedded media and images are raw HTML without any text */
    text = text.replaceAll("(?s)<[^>]+>", " ").trim(); //$NON-NLS-1$ //$NON-NLS-2$
    return text.length() > 0;
  }

  private static String actionLink(String handlerId, long newsId, String label) {
    StringBuilder link = new StringBuilder();
    link.append("<a class=\"aiTranslationAction\" href=\"rssowl://").append(handlerId).append('?').append(newsId).append("\">"); //$NON-NLS-1$ //$NON-NLS-2$
    link.append(escape(label));
    link.append("</a>"); //$NON-NLS-1$
    return link.toString();
  }

  private static String escape(String text) {
    if (text == null || text.length() == 0)
      return ""; //$NON-NLS-1$

    return text.replace("&", "&amp;") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("<", "&lt;") //$NON-NLS-1$ //$NON-NLS-2$
        .replace(">", "&gt;") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("\"", "&quot;"); //$NON-NLS-1$ //$NON-NLS-2$
  }
}
