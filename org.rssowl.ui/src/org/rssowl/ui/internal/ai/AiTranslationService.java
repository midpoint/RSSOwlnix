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

import org.eclipse.core.runtime.IProgressMonitor;
import org.rssowl.core.Owl;
import org.rssowl.core.internal.interpreter.json.JSONObject;
import org.rssowl.core.internal.persist.pref.DefaultPreferences;
import org.rssowl.core.persist.INews;
import org.rssowl.core.persist.dao.OwlDAO;
import org.rssowl.core.persist.pref.IPreferenceScope;
import org.rssowl.core.util.CoreUtils;
import org.rssowl.core.util.StringUtils;
import org.rssowl.ui.internal.ai.AiSummaryService.AiSummaryException;

import java.util.ArrayList;
import java.util.List;

/**
 * Translates a news article with the same OpenAI compatible chat completions
 * API that is used for the AI summaries. The translation is cached as a
 * property of the news so that it is only paid for once per article.
 *
 * @author RSSOwl Development Team
 */
public final class AiTranslationService {

  /** Property of a news that stores the cached translation */
  public static final String TRANSLATION_PROPERTY = "org.rssowl.ai.translation"; //$NON-NLS-1$

  /* Maximum number of article characters sent to the model */
  private static final int MAX_CHARS = 12000;

  /**
   * The settings for translating an article.
   */
  public static final class Config {
    /** Whether the feature is enabled */
    public boolean enabled;

    /** The target language, e.g. Chinese */
    public String language;

    /** Reuse the AI summary API settings, e.g. OpenAI compatible */
    public boolean useSummaryApi;

    /** API base URL of a custom translation API */
    public String baseUrl;

    /** API key of a custom translation API */
    public String apiKey;

    /** Model name of a custom translation API */
    public String model;

    /** Request timeout in seconds */
    public int timeoutSeconds;
  }

  private AiTranslationService() {
    // Do not instantiate
  }

  /**
   * @return the currently configured translation settings.
   */
  public static Config getConfig() {
    IPreferenceScope preferences = Owl.getPreferenceService().getGlobalScope();

    Config config = new Config();
    config.enabled = preferences.getBoolean(DefaultPreferences.AI_TRANSLATE_ENABLED);
    config.language = preferences.getString(DefaultPreferences.AI_TRANSLATE_LANGUAGE);
    config.useSummaryApi = preferences.getBoolean(DefaultPreferences.AI_TRANSLATE_USE_SUMMARY_API);
    config.baseUrl = preferences.getString(DefaultPreferences.AI_TRANSLATE_BASE_URL);
    config.apiKey = preferences.getString(DefaultPreferences.AI_TRANSLATE_API_KEY);
    config.model = preferences.getString(DefaultPreferences.AI_TRANSLATE_MODEL);
    config.timeoutSeconds = preferences.getInteger(DefaultPreferences.AI_TRANSLATE_TIMEOUT);

    return config;
  }

  /**
   * @param config the settings to check.
   * @return <code>true</code> if the feature is enabled and all mandatory
   * settings are present.
   */
  public static boolean isConfigured(Config config) {
    if (config == null || !config.enabled || !StringUtils.isSet(config.language))
      return false;

    if (config.useSummaryApi) {
      AiSummaryService.Config summaryConfig = AiSummaryService.getConfig();
      return StringUtils.isSet(summaryConfig.baseUrl) && StringUtils.isSet(summaryConfig.model);
    }

    return StringUtils.isSet(config.baseUrl) && StringUtils.isSet(config.model);
  }

  /**
   * @param config the configured translation settings.
   * @return the AI service settings to use for the requests.
   */
  public static AiSummaryService.Config toAiConfig(Config config) {
    if (config.useSummaryApi)
      return AiSummaryService.getConfig();

    AiSummaryService.Config aiConfig = new AiSummaryService.Config();
    aiConfig.enabled = true;
    aiConfig.baseUrl = config.baseUrl;
    aiConfig.apiKey = config.apiKey;
    aiConfig.model = config.model;
    aiConfig.language = config.language;
    aiConfig.maxChars = MAX_CHARS;
    aiConfig.timeoutSeconds = config.timeoutSeconds;
    aiConfig.temperature = 0.2;
    return aiConfig;
  }

  /**
   * @param news the news to get the cached translation of.
   * @return the cached translation or <code>null</code> if none is available.
   */
  public static String getCachedTranslation(INews news) {
    Object value = news.getProperty(TRANSLATION_PROPERTY);
    if (value instanceof String) {
      String translation = ((String) value).trim();
      if (translation.length() > 0)
        return translation;
    }

    return null;
  }

  /**
   * Stores a translation on the news and persists it.
   *
   * @param news the news to attach the translation to.
   * @param translation the generated translation.
   */
  public static void saveTranslation(INews news, String translation) {
    news.setProperty(TRANSLATION_PROPERTY, translation);
    OwlDAO.save(news);
  }

  /**
   * Translates the title and content of the given news.
   *
   * @param news the news to translate.
   * @param config the translation settings.
   * @param monitor the monitor to report progress and check cancellation.
   * @return the generated translation.
   * @throws AiSummaryException in case of an error.
   */
  public static String translate(INews news, Config config, IProgressMonitor monitor) throws AiSummaryException {
    String text = AiSummaryService.toPlainText(news.getDescription());
    if (!StringUtils.isSet(text.trim()))
      throw new AiSummaryException(Messages.AiTranslationService_NO_CONTENT);

    if (text.length() > MAX_CHARS)
      text = text.substring(0, MAX_CHARS).trim();

    List<JSONObject> messages = new ArrayList<>();
    messages.add(AiSummaryService.createMessage("system", createSystemPrompt(config))); //$NON-NLS-1$
    messages.add(AiSummaryService.createMessage("user", createUserContent(news, text.trim()))); //$NON-NLS-1$

    return AiSummaryService.complete(toAiConfig(config), messages, monitor).trim();
  }

  private static String createSystemPrompt(Config config) {
    StringBuilder prompt = new StringBuilder();
    prompt.append("You translate news articles. Translate the title and the content into ").append(config.language.trim()).append(".\n\n"); //$NON-NLS-1$ //$NON-NLS-2$
    prompt.append("Keep the structure: translate each paragraph separately and in the same order, keep list items as list items and keep inline links as markdown links.\n"); //$NON-NLS-1$
    prompt.append("Do not add explanations, notes, or a heading. Return the paragraphs separated by an empty line.\n"); //$NON-NLS-1$
    prompt.append("Return the translated text only.\n"); //$NON-NLS-1$
    return prompt.toString();
  }

  private static String createUserContent(INews news, String articleText) {
    StringBuilder content = new StringBuilder();

    String title = CoreUtils.getHeadline(news, true);
    if (StringUtils.isSet(title))
      content.append("Title: ").append(title).append('\n'); //$NON-NLS-1$

    content.append("Content:\n").append(articleText); //$NON-NLS-1$
    return content.toString();
  }
}
