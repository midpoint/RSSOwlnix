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

import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.NTCredentials;
import org.apache.hc.client5.http.auth.UsernamePasswordCredentials;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.BasicHttpClientConnectionManager;
import org.apache.hc.client5.http.socket.ConnectionSocketFactory;
import org.apache.hc.client5.http.socket.PlainConnectionSocketFactory;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpHeaders;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.ParseException;
import org.apache.hc.core5.http.config.Registry;
import org.apache.hc.core5.http.config.RegistryBuilder;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.osgi.util.NLS;
import org.rssowl.core.Owl;
import org.rssowl.core.connection.CredentialsException;
import org.rssowl.core.connection.IProxyCredentials;
import org.rssowl.core.connection.IProtocolHandler;
import org.rssowl.core.internal.interpreter.json.JSONArray;
import org.rssowl.core.internal.interpreter.json.JSONException;
import org.rssowl.core.internal.interpreter.json.JSONObject;
import org.rssowl.core.internal.persist.pref.DefaultPreferences;
import org.rssowl.core.persist.INews;
import org.rssowl.core.persist.dao.OwlDAO;
import org.rssowl.core.persist.pref.IPreferenceScope;
import org.rssowl.core.util.CoreUtils;
import org.rssowl.core.util.StringUtils;
import org.rssowl.core.util.URIUtils;
import org.rssowl.ui.internal.util.ArticleExtractor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generates abstracts and key points for a news article with an OpenAI
 * compatible chat completions API. The generated text is cached as a property
 * of the news so that it is only paid for once per article.
 *
 * @author RSSOwl Development Team
 */
public final class AiSummaryService {

  /** Property of a news that stores the cached summary */
  public static final String SUMMARY_PROPERTY = "org.rssowl.ai.summary"; //$NON-NLS-1$

  /* Maximum size of an article page fetched for summarization */
  private static final int MAX_FULL_TEXT_BYTES = 5 * 1024 * 1024;

  private static final String CHAT_COMPLETIONS_PATH = "/chat/completions"; //$NON-NLS-1$

  /**
   * The settings used to contact the AI service.
   */
  public static final class Config {
    /** Whether the feature is enabled */
    public boolean enabled;

    /** Base URL of the API, e.g. https://api.openai.com/v1 */
    public String baseUrl;

    /** API key, optional for local servers */
    public String apiKey;

    /** Model name */
    public String model;

    /** Desired output language, empty to use the article language */
    public String language;

    /** Maximum number of article characters sent to the model */
    public int maxChars;

    /** Request timeout in seconds */
    public int timeoutSeconds;

    /** Sampling temperature between 0 and 2 */
    public double temperature;

    /** Whether to fetch the full article page for more text */
    public boolean fetchFullText;

    /** Additional user instructions appended to the prompt */
    public String instructions;
  }

  /**
   * Creates a message with the given role and content for the chat
   * completions API. Also used for other AI features that talk to the same
   * service.
   *
   * @param role the role, e.g. "system" or "user".
   * @param content the content of the message.
   * @return the message.
   * @throws AiSummaryException if the message could not be created.
   */
  public static JSONObject createMessage(String role, String content) throws AiSummaryException {
    try {
      JSONObject message = new JSONObject();
      message.put("role", role); //$NON-NLS-1$
      message.put("content", content); //$NON-NLS-1$
      return message;
    } catch (JSONException e) {
      throw new AiSummaryException(Messages.AiSummaryService_PREPARE_FAILED, e);
    }
  }

  /**
   * Sends the given messages to the configured chat completions API and
   * returns the plain text answer. Also used for other AI features that talk
   * to the same service.
   *
   * @param config the AI service settings.
   * @param messages the messages to send.
   * @param monitor the monitor to report progress and check cancellation.
   * @return the plain text answer of the model.
   * @throws AiSummaryException in case of an error.
   */
  public static String complete(Config config, List<JSONObject> messages, IProgressMonitor monitor) throws AiSummaryException {
    if (monitor.isCanceled())
      throw new AiSummaryException(Messages.AiSummaryService_CANCELED);

    String body = createRequestBody(config, messages);
    String response = post(config, body, monitor);
    return extractSummary(response);
  }

  /**
   * An error while generating a summary. The message is user readable.
   */
  public static final class AiSummaryException extends Exception {
    private static final long serialVersionUID = 1L;

    /**
     * @param message the user readable error message.
     */
    public AiSummaryException(String message) {
      super(message);
    }

    /**
     * @param message the user readable error message.
     * @param cause the cause of the error.
     */
    public AiSummaryException(String message, Throwable cause) {
      super(message, cause);
    }
  }

  private AiSummaryService() {
    // Do not instantiate
  }

  /**
   * @return the currently configured AI summary settings.
   */
  public static Config getConfig() {
    IPreferenceScope preferences = Owl.getPreferenceService().getGlobalScope();

    Config config = new Config();
    config.enabled = preferences.getBoolean(DefaultPreferences.AI_SUMMARY_ENABLED);
    config.baseUrl = preferences.getString(DefaultPreferences.AI_SUMMARY_BASE_URL);
    config.apiKey = preferences.getString(DefaultPreferences.AI_SUMMARY_API_KEY);
    config.model = preferences.getString(DefaultPreferences.AI_SUMMARY_MODEL);
    config.language = preferences.getString(DefaultPreferences.AI_SUMMARY_LANGUAGE);
    config.maxChars = preferences.getInteger(DefaultPreferences.AI_SUMMARY_MAX_CHARS);
    config.timeoutSeconds = preferences.getInteger(DefaultPreferences.AI_SUMMARY_TIMEOUT);
    config.fetchFullText = preferences.getBoolean(DefaultPreferences.AI_SUMMARY_FETCH_FULL_TEXT);
    config.instructions = preferences.getString(DefaultPreferences.AI_SUMMARY_PROMPT);

    String temperature = preferences.getString(DefaultPreferences.AI_SUMMARY_TEMPERATURE);
    try {
      config.temperature = Double.parseDouble(temperature);
    } catch (NumberFormatException e) {
      config.temperature = 0.3;
    }

    return config;
  }

  /**
   * @param config the settings to check.
   * @return <code>true</code> if the feature is enabled and all mandatory
   * settings are present.
   */
  public static boolean isConfigured(Config config) {
    return config != null && config.enabled && StringUtils.isSet(config.baseUrl) && StringUtils.isSet(config.model);
  }

  /**
   * @param news the news to get the cached summary of.
   * @return the cached summary or <code>null</code> if none is available.
   */
  public static String getCachedSummary(INews news) {
    Object value = news.getProperty(SUMMARY_PROPERTY);
    if (value instanceof String) {
      String summary = ((String) value).trim();
      if (summary.length() > 0)
        return summary;
    }

    return null;
  }

  /**
   * Stores a summary on the news and persists it.
   *
   * @param news the news to attach the summary to.
   * @param summary the generated summary.
   */
  public static void saveSummary(INews news, String summary) {
    news.setProperty(SUMMARY_PROPERTY, summary);
    OwlDAO.save(news);
  }

  /**
   * Generates an abstract and key points for the given news.
   *
   * @param news the news to summarize.
   * @param config the AI service settings.
   * @param monitor the monitor to report progress and check cancellation.
   * @return the generated summary.
   * @throws AiSummaryException in case of an error.
   */
  public static String summarize(INews news, Config config, IProgressMonitor monitor) throws AiSummaryException {
    String articleText = collectArticleText(news, config, monitor);
    if (!StringUtils.isSet(articleText))
      throw new AiSummaryException(Messages.AiSummaryService_NO_CONTENT);

    if (monitor.isCanceled())
      throw new AiSummaryException(Messages.AiSummaryService_CANCELED);

    List<JSONObject> messages = new ArrayList<>();
    messages.add(createMessage("system", createSystemPrompt(config))); //$NON-NLS-1$
    messages.add(createMessage("user", createUserContent(news, articleText))); //$NON-NLS-1$

    return complete(config, messages, monitor);
  }

  /**
   * Sends a minimal request to validate the configured endpoint, key and
   * model.
   *
   * @param config the AI service settings to test.
   * @param monitor the monitor to report progress and check cancellation.
   * @throws AiSummaryException in case the request fails.
   */
  public static void test(Config config, IProgressMonitor monitor) throws AiSummaryException {
    List<JSONObject> messages = new ArrayList<>();
    messages.add(createMessage("user", "ping")); //$NON-NLS-1$ //$NON-NLS-2$

    String body = createRequestBody(config, messages);
    post(config, body, monitor);
  }

  private static String createRequestBody(Config config, List<JSONObject> messages) throws AiSummaryException {
    try {
      JSONArray messageArray = new JSONArray();
      for (JSONObject message : messages)
        messageArray.put(message);

      JSONObject body = new JSONObject();
      body.put("model", config.model); //$NON-NLS-1$
      body.put("temperature", config.temperature); //$NON-NLS-1$
      body.put("messages", messageArray); //$NON-NLS-1$
      return body.toString();
    } catch (JSONException e) {
      throw new AiSummaryException(Messages.AiSummaryService_PREPARE_FAILED, e);
    }
  }

  private static String createSystemPrompt(Config config) {
    String language = StringUtils.isSet(config.language) ? config.language.trim() : null;

    StringBuilder prompt = new StringBuilder();
    prompt.append("You summarize news articles for a reader who wants the essentials.\n\n"); //$NON-NLS-1$

    if (language != null)
      prompt.append("Write the answer in ").append(language).append(".\n\n"); //$NON-NLS-1$ //$NON-NLS-2$
    else
      prompt.append("Write the answer in the same language as the article.\n\n"); //$NON-NLS-1$

    prompt.append("Return plain text only, using exactly this layout:\n"); //$NON-NLS-1$
    prompt.append("1. One paragraph of two to four sentences that summarizes the article.\n"); //$NON-NLS-1$
    prompt.append("2. An empty line.\n"); //$NON-NLS-1$
    prompt.append("3. Three to six bullet points, each on its own line and starting with \"- \", that cover the key facts.\n\n"); //$NON-NLS-1$
    prompt.append("Do not add a title, headings, markdown emphasis, or any explanation before or after the summary.\n"); //$NON-NLS-1$

    if (StringUtils.isSet(config.instructions))
      prompt.append("\nAdditional instructions from the user, follow them if they do not conflict with the layout:\n").append(config.instructions.trim()); //$NON-NLS-1$

    return prompt.toString();
  }

  private static String createUserContent(INews news, String articleText) {
    StringBuilder content = new StringBuilder();

    String title = CoreUtils.getHeadline(news, true);
    if (StringUtils.isSet(title))
      content.append("Title: ").append(title).append('\n'); //$NON-NLS-1$

    String link = CoreUtils.getLink(news);
    if (StringUtils.isSet(link))
      content.append("URL: ").append(link).append('\n'); //$NON-NLS-1$

    content.append("Content:\n").append(articleText); //$NON-NLS-1$
    return content.toString();
  }

  private static String collectArticleText(INews news, Config config, IProgressMonitor monitor) {
    String description = toPlainText(news.getDescription());
    String fullText = null;

    if (config.fetchFullText && !monitor.isCanceled())
      fullText = fetchFullText(news, config, monitor);

    String text = fullText != null && fullText.length() > description.length() ? fullText : description;
    if (text == null)
      return null;

    text = text.trim();
    int maxChars = Math.max(500, config.maxChars);
    if (text.length() > maxChars) {

      /* Truncate at a word boundary if possible */
      int end = maxChars;
      int space = text.lastIndexOf(' ', end);
      if (space > maxChars - 200)
        end = space;
      text = text.substring(0, end).trim();
    }

    return text;
  }

  private static String fetchFullText(INews news, Config config, IProgressMonitor monitor) {
    String link = CoreUtils.getLink(news);
    if (!StringUtils.isSet(link))
      return null;

    URI uri = URIUtils.createURI(link);
    if (uri == null || !uri.isAbsolute())
      return null;

    InputStream input = null;
    try {
      IProtocolHandler handler = Owl.getConnectionService().getHandler(uri);
      if (handler == null)
        return null;

      input = handler.openStream(uri, monitor, null);
      ByteArrayOutputStream output = new ByteArrayOutputStream(64 * 1024);
      byte[] buffer = new byte[8192];
      int total = 0;
      int read;
      while (!monitor.isCanceled() && (read = input.read(buffer)) != -1) {
        int bytesToWrite = Math.min(read, MAX_FULL_TEXT_BYTES - total);
        if (bytesToWrite <= 0)
          break;
        output.write(buffer, 0, bytesToWrite);
        total += bytesToWrite;
      }

      if (monitor.isCanceled() || total == 0)
        return null;

      String html = ArticleExtractor.decode(output.toByteArray());
      ArticleExtractor.Result extracted = ArticleExtractor.extract(html, uri);
      if (extracted != null) {
        String plainText = toPlainText(extracted.getHtml());
        if (StringUtils.isSet(plainText))
          return plainText;
      }

      return toPlainText(html);
    } catch (Exception e) {
      return null;
    } finally {
      if (input != null) {
        try {
          input.close();
        } catch (IOException e) {
          // Ignore
        }
      }
    }
  }

  private static String post(Config config, String body, IProgressMonitor monitor) throws AiSummaryException {
    return postJson(createEndpoint(config.baseUrl), body, config.apiKey, config.timeoutSeconds, monitor);
  }

  /**
   * Sends a JSON POST request to the given endpoint and returns the response
   * body. The request honors the proxy settings of RSSOwl.
   *
   * @param endpoint the absolute URL to post to.
   * @param body the JSON request body.
   * @param apiKey the bearer token to send or <code>null</code>.
   * @param timeoutSeconds the request timeout in seconds.
   * @param monitor the monitor to check for cancellation.
   * @return the response body.
   * @throws AiSummaryException in case of an error.
   */
  public static String postJson(String endpoint, String body, String apiKey, int timeoutSeconds, IProgressMonitor monitor) throws AiSummaryException {
    if (monitor.isCanceled())
      throw new AiSummaryException(Messages.AiSummaryService_CANCELED);

    URI endpointUri;
    try {
      endpointUri = new URI(endpoint);
    } catch (URISyntaxException e) {
      throw new AiSummaryException(Messages.AiSummaryService_INVALID_URL);
    }

    IProxyCredentials proxyCredentials = getProxyCredentials(endpointUri);
    Config config = new Config();
    config.timeoutSeconds = timeoutSeconds;
    RequestConfig requestConfig = createRequestConfig(config, proxyCredentials);
    BasicCredentialsProvider credentialsProvider = createCredentialsProvider(proxyCredentials);

    try (CloseableHttpClient client = createHttpClient(credentialsProvider)) {
      HttpPost post = new HttpPost(endpointUri);
      post.setConfig(requestConfig);
      post.setEntity(new StringEntity(body, ContentType.create("application/json", java.nio.charset.StandardCharsets.UTF_8))); //$NON-NLS-1$
      post.setHeader(HttpHeaders.ACCEPT, "application/json"); //$NON-NLS-1$

      if (StringUtils.isSet(apiKey))
        post.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey.trim()); //$NON-NLS-1$

      try (CloseableHttpResponse response = client.execute(post)) {
        int statusCode = response.getCode();
        String responseBody = readEntity(response.getEntity());

        if (statusCode < 200 || statusCode >= 300)
          throw new AiSummaryException(NLS.bind(Messages.AiSummaryService_REQUEST_FAILED, statusCode, abbreviate(errorMessage(responseBody), 800)));

        return responseBody;
      }
    } catch (IOException e) {
      if (monitor.isCanceled())
        throw new AiSummaryException(Messages.AiSummaryService_CANCELED);

      throw new AiSummaryException(NLS.bind(Messages.AiSummaryService_CONNECTION_FAILED, e.getMessage()), e);
    }
  }

  private static RequestConfig createRequestConfig(Config config, IProxyCredentials proxyCredentials) {
    int seconds = Math.max(5, config.timeoutSeconds);
    Timeout timeout = Timeout.ofSeconds(seconds);

    HttpHost proxyHost = null;
    if (proxyCredentials != null)
      proxyHost = new HttpHost(URIUtils.HTTP_SCHEME, proxyCredentials.getHost(), proxyCredentials.getPort());

    return RequestConfig.custom() //
        .setConnectTimeout(timeout) //
        .setConnectionRequestTimeout(timeout) //
        .setResponseTimeout(timeout) //
        .setProxy(proxyHost) //
        .build();
  }

  private static IProxyCredentials getProxyCredentials(URI endpointUri) {
    try {
      return Owl.getConnectionService().getProxyCredentials(endpointUri);
    } catch (CredentialsException e) {
      return null;
    }
  }

  private static BasicCredentialsProvider createCredentialsProvider(IProxyCredentials proxyCredentials) {
    BasicCredentialsProvider credentialsProvider = new BasicCredentialsProvider();

    if (proxyCredentials != null && (proxyCredentials.getUsername() != null || proxyCredentials.getPassword() != null)) {
      String user = StringUtils.isSet(proxyCredentials.getUsername()) ? proxyCredentials.getUsername() : ""; //$NON-NLS-1$
      String password = StringUtils.isSet(proxyCredentials.getPassword()) ? proxyCredentials.getPassword() : ""; //$NON-NLS-1$
      AuthScope scope = new AuthScope(proxyCredentials.getHost(), proxyCredentials.getPort());

      if (StringUtils.isSet(proxyCredentials.getDomain()))
        credentialsProvider.setCredentials(scope, new NTCredentials(user, password.toCharArray(), proxyCredentials.getHost(), proxyCredentials.getDomain()));
      else
        credentialsProvider.setCredentials(scope, new UsernamePasswordCredentials(user, password.toCharArray()));
    }

    return credentialsProvider;
  }

  private static CloseableHttpClient createHttpClient(BasicCredentialsProvider credentialsProvider) {
    Registry<ConnectionSocketFactory> registry = RegistryBuilder.<ConnectionSocketFactory> create() //
        .register(URIUtils.HTTP_SCHEME, PlainConnectionSocketFactory.getSocketFactory()) //
        .register(URIUtils.HTTPS_SCHEME, Owl.getConnectionService().ConnectionSocketFactory()) //
        .build();

    BasicHttpClientConnectionManager connectionManager = new BasicHttpClientConnectionManager(registry);

    return HttpClients.custom() //
        .setConnectionManager(connectionManager) //
        .setDefaultCredentialsProvider(credentialsProvider) //
        .build();
  }

  private static String createEndpoint(String baseUrl) throws AiSummaryException {
    if (!StringUtils.isSet(baseUrl))
      throw new AiSummaryException(Messages.AiSummaryService_INVALID_URL);

    String base = baseUrl.trim();
    while (base.endsWith("/")) //$NON-NLS-1$
      base = base.substring(0, base.length() - 1);

    if (base.toLowerCase(Locale.ENGLISH).endsWith(CHAT_COMPLETIONS_PATH))
      return base;

    return base + CHAT_COMPLETIONS_PATH;
  }

  private static String readEntity(HttpEntity entity) throws IOException {
    if (entity == null)
      return ""; //$NON-NLS-1$

    try {
      return EntityUtils.toString(entity, java.nio.charset.StandardCharsets.UTF_8);
    } catch (ParseException e) {
      throw new IOException(e.getMessage(), e);
    }
  }

  private static String errorMessage(String responseBody) {
    if (!StringUtils.isSet(responseBody))
      return Messages.AiSummaryService_INVALID_RESPONSE;

    try {
      JSONObject json = new JSONObject(responseBody);
      JSONObject error = json.optJSONObject("error"); //$NON-NLS-1$
      if (error != null) {
        String message = error.optString("message", null); //$NON-NLS-1$
        if (StringUtils.isSet(message))
          return message;
      }
    } catch (JSONException e) {
      // Fall back to the raw response
    }

    return responseBody;
  }

  private static String extractSummary(String responseBody) throws AiSummaryException {
    try {
      JSONObject json = new JSONObject(responseBody);
      JSONArray choices = json.optJSONArray("choices"); //$NON-NLS-1$
      if (choices == null || choices.length() == 0)
        throw new AiSummaryException(Messages.AiSummaryService_INVALID_RESPONSE);

      JSONObject choice = choices.getJSONObject(0);
      JSONObject message = choice.optJSONObject("message"); //$NON-NLS-1$
      if (message == null)
        throw new AiSummaryException(Messages.AiSummaryService_INVALID_RESPONSE);

      Object content = message.opt("content"); //$NON-NLS-1$
      String summary = contentToString(content);
      if (!StringUtils.isSet(summary))
        throw new AiSummaryException(Messages.AiSummaryService_INVALID_RESPONSE);

      return summary.trim();
    } catch (JSONException e) {
      throw new AiSummaryException(Messages.AiSummaryService_INVALID_RESPONSE, e);
    }
  }

  private static String contentToString(Object content) {
    if (content instanceof String)
      return (String) content;

    /* Some providers return an array of content parts */
    if (content instanceof JSONArray) {
      StringBuilder result = new StringBuilder();
      JSONArray parts = (JSONArray) content;
      for (int i = 0; i < parts.length(); i++) {
        Object part = parts.opt(i);
        if (part instanceof JSONObject) {
          String text = ((JSONObject) part).optString("text", null); //$NON-NLS-1$
          if (StringUtils.isSet(text))
            result.append(text);
        } else if (part instanceof String)
          result.append((String) part);
      }

      return result.toString();
    }

    return null;
  }

  private static String abbreviate(String value, int maxLength) {
    if (value == null)
      return ""; //$NON-NLS-1$

    String result = value.trim().replace('\r', ' ').replace('\n', ' ');
    if (result.length() > maxLength)
      result = result.substring(0, maxLength) + "..."; //$NON-NLS-1$

    return result;
  }

  /**
   * Converts an HTML fragment into plain text for the model.
   *
   * @param html the HTML fragment.
   * @return the plain text of the fragment.
   */
  public static String toPlainText(String html) {
    if (!StringUtils.isSet(html))
      return ""; //$NON-NLS-1$

    String text = html;
    text = text.replaceAll("(?is)<(script|style)[^>]*>.*?</(script|style)>", " "); //$NON-NLS-1$ //$NON-NLS-2$
    text = text.replaceAll("(?i)</?br\\s*/?>", "\n"); //$NON-NLS-1$ //$NON-NLS-2$
    text = text.replaceAll("\\n +", "\n"); //$NON-NLS-1$ //$NON-NLS-2$
    text = text.replaceAll("(?i)</(p|div|li|h[1-6]|tr|blockquote)>", "\n"); //$NON-NLS-1$ //$NON-NLS-2$
    text = text.replaceAll("(?is)<[^>]+>", " "); //$NON-NLS-1$ //$NON-NLS-2$
    text = unescape(text);
    text = text.replaceAll("[\\t\\x0B\\f\\r ]+", " "); //$NON-NLS-1$ //$NON-NLS-2$
    text = text.replaceAll(" *\\n *", "\n"); //$NON-NLS-1$ //$NON-NLS-2$
    text = text.replaceAll("\\n{3,}", "\n\n"); //$NON-NLS-1$ //$NON-NLS-2$

    return text.trim();
  }

  private static String unescape(String text) {
    return text.replace("&nbsp;", " ") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("&#160;", " ") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("&lt;", "<") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("&gt;", ">") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("&quot;", "\"") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("&#39;", "'") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("&apos;", "'") //$NON-NLS-1$ //$NON-NLS-2$
        .replace("&amp;", "&"); //$NON-NLS-1$ //$NON-NLS-2$
  }
}