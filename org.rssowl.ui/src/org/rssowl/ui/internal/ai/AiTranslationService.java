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
import org.rssowl.core.internal.interpreter.json.JSONArray;
import org.rssowl.core.internal.interpreter.json.JSONException;
import org.rssowl.core.internal.interpreter.json.JSONObject;
import org.rssowl.core.internal.persist.pref.DefaultPreferences;
import org.rssowl.core.persist.INews;
import org.rssowl.core.persist.dao.OwlDAO;
import org.rssowl.core.persist.pref.IPreferenceScope;
import org.rssowl.core.util.StringUtils;
import org.rssowl.ui.internal.ai.AiSummaryService.AiSummaryException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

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

  /** Show each translated paragraph below its original paragraph */
  public static final int DISPLAY_BELOW_ORIGINAL = 0;

  /** Show only the translation */
  public static final int DISPLAY_TRANSLATION_ONLY = 1;

  /** Translate with an OpenAI compatible chat completions API */
  public static final int ENGINE_AI = 0;

  /** Translate with a DeepLX compatible API */
  public static final int ENGINE_DEEPLX = 1;

  /* Path of the translate endpoint of a DeepLX compatible service */
  private static final String DEEPLX_TRANSLATE_PATH = "/translate"; //$NON-NLS-1$

  /* Maximum number of article characters sent to the model */
  private static final int MAX_CHARS = 12000;

  /**
   * The settings for translating an article.
   */
  public static final class Config {
    /** Whether the feature is enabled */
    public boolean enabled;

    /** The engine used for translating, see {@link AiTranslationService#ENGINE_AI} */
    public int engine;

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
    config.engine = preferences.getInteger(DefaultPreferences.AI_TRANSLATE_ENGINE);

    /* DeepLX has its own URL and key */
    if (config.engine == ENGINE_DEEPLX) {
      config.baseUrl = preferences.getString(DefaultPreferences.AI_TRANSLATE_DEEPLX_URL);
      config.apiKey = preferences.getString(DefaultPreferences.AI_TRANSLATE_DEEPLX_KEY);
    }

    return config;
  }

  /**
   * @return how translations are displayed in the article view, either
   * {@link #DISPLAY_BELOW_ORIGINAL} or {@link #DISPLAY_TRANSLATION_ONLY}.
   */
  public static int getDisplayMode() {
    return Owl.getPreferenceService().getGlobalScope().getInteger(DefaultPreferences.AI_TRANSLATE_DISPLAY);
  }

  /**
   * @param config the settings to check.
   * @return <code>true</code> if the feature is enabled and all mandatory
   * settings are present.
   */
  public static boolean isConfigured(Config config) {
    if (config == null || !config.enabled || !StringUtils.isSet(config.language))
      return false;

    if (config.engine == ENGINE_DEEPLX)
      return StringUtils.isSet(config.baseUrl);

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
   * Translates the content of the given news, paragraph by paragraph. The
   * translation keeps the paragraph layout of the original so that each
   * translated paragraph can be shown below its original.
   *
   * @param news the news to translate.
   * @param config the translation settings.
   * @param monitor the monitor to report progress and check cancellation.
   * @return the generated translation.
   * @throws AiSummaryException in case of an error.
   */
  public static String translate(INews news, Config config, IProgressMonitor monitor) throws AiSummaryException {
    if (!StringUtils.isSet(AiSummaryService.toPlainText(news.getDescription()).trim()))
      throw new AiSummaryException(Messages.AiTranslationService_NO_CONTENT);

    List<String> blocks = AiTranslationFormatter.splitIntoBlocks(news.getDescription());
    if (blocks.isEmpty())
      throw new AiSummaryException(Messages.AiTranslationService_NO_CONTENT);

    String text = AiTranslationFormatter.joinBlocks(blocks);
    if (text.length() > MAX_CHARS)
      text = text.substring(0, MAX_CHARS).trim();

    if (config.engine == ENGINE_DEEPLX)
      return translateWithDeepLX(config, text, monitor).trim();

    List<JSONObject> messages = new ArrayList<>();
    messages.add(AiSummaryService.createMessage("system", createSystemPrompt(config))); //$NON-NLS-1$
    messages.add(AiSummaryService.createMessage("user", text)); //$NON-NLS-1$

    return AiSummaryService.complete(toAiConfig(config), messages, monitor).trim();
  }

  /**
   * Translates the text with a DeepLX compatible API. DeepLX takes the text
   * of a request, so each paragraph is sent separately to keep the paragraph
   * layout of the article.
   *
   * @param config the translation settings.
   * @param text the text with paragraphs separated by {@link AiTranslationFormatter#BLOCK_SEPARATOR}.
   * @param monitor the monitor to check for cancellation.
   * @return the translated text with the same separators.
   * @throws AiSummaryException in case of an error.
   */
  private static String translateWithDeepLX(Config config, String text, IProgressMonitor monitor) throws AiSummaryException {
    String endpoint = createDeepLXEndpoint(config.baseUrl);
    StringBuilder translation = new StringBuilder(text.length());

    for (String block : text.split(Pattern.quote(AiTranslationFormatter.BLOCK_SEPARATOR))) {
      if (monitor.isCanceled())
        throw new AiSummaryException(Messages.AiSummaryService_CANCELED);

      if (block.trim().length() == 0)
        continue;

      if (translation.length() > 0)
        translation.append("\n\n").append(AiTranslationFormatter.BLOCK_SEPARATOR).append("\n\n"); //$NON-NLS-1$ //$NON-NLS-2$

      /* Image only paragraphs are kept so that the layout stays intact */
      if (isImageOnly(block.trim()))
        translation.append(block.trim());
      else
        translation.append(translateBlockWithDeepLX(endpoint, block.trim(), config.language, config.apiKey, config.timeoutSeconds, monitor));
    }

    return translation.toString();
  }

  private static boolean isImageOnly(String block) {
    return block.startsWith("![") && block.endsWith(")"); //$NON-NLS-1$ //$NON-NLS-2$
  }

  private static String createDeepLXEndpoint(String baseUrl) throws AiSummaryException {
    if (!StringUtils.isSet(baseUrl))
      throw new AiSummaryException(Messages.AiSummaryService_INVALID_URL);

    String base = baseUrl.trim();
    while (base.endsWith("/")) //$NON-NLS-1$
      base = base.substring(0, base.length() - 1);

    /* Accept both the root URL and the full translate endpoint of DeepLX */
    if (base.toLowerCase(Locale.ENGLISH).endsWith(DEEPLX_TRANSLATE_PATH))
      return base;

    return base + DEEPLX_TRANSLATE_PATH;
  }

  private static String translateBlockWithDeepLX(String endpoint, String block, String language, String apiKey, int timeoutSeconds, IProgressMonitor monitor) throws AiSummaryException {
    try {
      JSONObject body = new JSONObject();
      body.put("text", block); //$NON-NLS-1$
      body.put("target_lang", normalizeDeepLXLanguage(language)); //$NON-NLS-1$

      String response = AiSummaryService.postJson(endpoint, body.toString(), apiKey, timeoutSeconds, monitor);
      JSONObject json = new JSONObject(response);

      String data = json.optString("data", null); //$NON-NLS-1$
      if (StringUtils.isSet(data))
        return data.trim();

      /* Some compatible services return the DeepL document layout instead */
      JSONArray translations = json.getJSONArray("translations"); //$NON-NLS-1$
      if (translations != null && translations.length() > 0) {
        JSONObject first = translations.getJSONObject(0);
        String text = first != null ? first.optString("text", null) : null; //$NON-NLS-1$
        if (StringUtils.isSet(text))
          return text.trim();
      }

      throw new AiSummaryException(Messages.AiSummaryService_INVALID_RESPONSE);
    } catch (JSONException e) {
      throw new AiSummaryException(Messages.AiSummaryService_INVALID_RESPONSE, e);
    }
  }

  /**
   * Checks if the configured service can be reached by translating a short
   * text.
   *
   * @param config the translation settings.
   * @param monitor the monitor to report progress and check cancellation.
   * @throws AiSummaryException in case of an error.
   */
  public static void test(Config config, IProgressMonitor monitor) throws AiSummaryException {
    if (config.engine == ENGINE_DEEPLX) {
      String endpoint = createDeepLXEndpoint(config.baseUrl);
      translateBlockWithDeepLX(endpoint, "Hello", config.language, config.apiKey, config.timeoutSeconds, monitor); //$NON-NLS-1$
      return;
    }

    AiSummaryService.test(toAiConfig(config), monitor);
  }

  /**
   * DeepLX expects upper case language codes. Values of the target language
   * preference are used as they are when they already look like a code and
   * mapped for the most common languages otherwise.
   *
   * @param language the configured target language.
   * @return the language code understood by DeepLX.
   */
  public static String normalizeDeepLXLanguage(String language) {
    String value = language != null ? language.trim() : ""; //$NON-NLS-1$
    String lower = value.toLowerCase(Locale.ENGLISH);

    if ("zh".equals(lower) || "chinese".equals(lower) || value.startsWith("\u4e2d")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return "ZH"; //$NON-NLS-1$
    if ("ja".equals(lower) || "japanese".equals(lower) || value.startsWith("\u65e5")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return "JA"; //$NON-NLS-1$
    if ("ko".equals(lower) || "korean".equals(lower) || value.startsWith("\ud55c")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return "KO"; //$NON-NLS-1$
    if ("en".equals(lower) || "english".equals(lower) || value.startsWith("\u82f1")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return "EN"; //$NON-NLS-1$
    if ("fr".equals(lower) || "french".equals(lower) || value.startsWith("\u6cd5")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return "FR"; //$NON-NLS-1$
    if ("de".equals(lower) || "german".equals(lower) || value.startsWith("\u5fb7")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return "DE"; //$NON-NLS-1$
    if ("es".equals(lower) || "spanish".equals(lower) || value.startsWith("\u897f")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return "ES"; //$NON-NLS-1$
    if ("ru".equals(lower) || "russian".equals(lower) || value.startsWith("\u4fc4")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      return "RU"; //$NON-NLS-1$

    return value.toUpperCase(Locale.ENGLISH);
  }

  private static String createSystemPrompt(Config config) {
    StringBuilder prompt = new StringBuilder();
    prompt.append("You translate news articles into ").append(config.language.trim()).append(".\n\n"); //$NON-NLS-1$ //$NON-NLS-2$
    prompt.append("The text is split into paragraphs separated by a line containing only ").append(AiTranslationFormatter.BLOCK_SEPARATOR).append(".\n"); //$NON-NLS-1$ //$NON-NLS-2$
    prompt.append("Translate each paragraph separately and keep the separator lines exactly as they are, so the number of paragraphs does not change.\n"); //$NON-NLS-1$
    prompt.append("Keep list items as list items, keep markdown formatting and inline links, and leave image-only paragraphs unchanged.\n"); //$NON-NLS-1$
    prompt.append("Do not add explanations, notes, or a heading. Return the translated paragraphs only.\n"); //$NON-NLS-1$
    return prompt.toString();
  }
}
