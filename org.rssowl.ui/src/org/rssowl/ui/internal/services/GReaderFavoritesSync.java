/*   **********************************************************************  **
 **   Copyright notice                                                       **
 **                                                                          **
 **   (c) 2005-2011 RSSOwl Development Team                                  **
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

package org.rssowl.ui.internal.services;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.rssowl.core.Owl;
import org.rssowl.core.connection.ConnectionException;
import org.rssowl.core.internal.Activator;
import org.rssowl.core.internal.connection.GReaderClient;
import org.rssowl.core.internal.interpreter.json.JSONObject;
import org.rssowl.core.persist.IFeed;
import org.rssowl.core.persist.INews;
import org.rssowl.core.persist.INewsBin;
import org.rssowl.core.persist.dao.INewsBinDAO;
import org.rssowl.core.persist.dao.OwlDAO;
import org.rssowl.core.persist.event.NewsBinAdapter;
import org.rssowl.core.persist.event.NewsBinEvent;
import org.rssowl.core.persist.event.NewsBinListener;
import org.rssowl.core.persist.service.PersistenceException;
import org.rssowl.core.util.GReaderUtils;
import org.rssowl.core.util.StringUtils;
import org.rssowl.core.util.SyncUtils;
import org.rssowl.ui.internal.Controller;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Bidirectionally synchronizes the starred items of a Google Reader API
 * account with the local Favorites news bin of the account. The starred
 * stream is fetched from the server, interpreted with the existing JSON
 * interpreter and diffed against the news bin and the keys stored at the last
 * successful synchronization (see {@link StarredSyncPlan}). Uploads reuse the
 * edit-tag endpoint of {@link GReaderClient}, so a local addition or removal
 * becomes a server-side star or unstar and vice versa. Only items that belong
 * to the account take part in the merge: starred items of the server are
 * always downloaded, while local items of other feeds are left untouched and
 * never pushed to the server, since the server cannot know their starred
 * state.
 *
 * @author RSSOwl Development Team
 */
public final class GReaderFavoritesSync {

  /* Stream id of the starred stream */
  private static final String STARRED_STREAM = "user/-/state/com.google/starred"; //$NON-NLS-1$

  /* Number of item ids per edit-tag request */
  private static final int PAGE_SIZE = 100;

  /* Guards the automatic synchronization triggered by local bin changes */
  private static final AtomicBoolean AUTO_RUNNING = new AtomicBoolean();

  /* Prevents re-entrant synchronization while news bin events are fired */
  private static final AtomicBoolean SYNCING = new AtomicBoolean();

  /* The listener registered while automatic synchronization is active */
  private static NewsBinListener fListener;

  private GReaderFavoritesSync() {}

  /**
   * Starts listening for changes of Favorites news bins and synchronizes the
   * changed bin in the background. Local additions and removals are therefore
   * uploaded without waiting for a manual synchronization. Call
   * {@link #stopAutoSync()} on shutdown.
   */
  public static void startAutoSync() {
    if (fListener != null)
      return;

    fListener = new NewsBinAdapter() {
      @Override
      public void entitiesUpdated(Set<NewsBinEvent> events) {
        for (NewsBinEvent event : events) {
          INewsBin bin = event.getEntity();
          if (bin.getProperty(SyncUtils.GREADER_FAVORITES_BIN) == null)
            continue;
          if (SYNCING.get() || !AUTO_RUNNING.compareAndSet(false, true))
            return;
          org.rssowl.ui.internal.util.JobRunner.runInBackgroundThread(new Runnable() {
            @Override
            public void run() {
              try {
                synchronize(bin, new NullProgressMonitor());
              } catch (Exception e) {
                Activator.getDefault().logError(e.getMessage(), e);
              } finally {
                AUTO_RUNNING.set(false);
              }
            }
          });
          return;
        }
      }
    };
    OwlDAO.addEntityListener(INewsBin.class, fListener);
  }

  /**
   * Stops the automatic synchronization listener.
   */
  public static void stopAutoSync() {
    if (fListener != null) {
      OwlDAO.removeEntityListener(INewsBin.class, fListener);
      fListener = null;
    }
  }

  /**
   * @return all Favorites news bins of all Google Reader API accounts.
   */
  public static List<INewsBin> findFavoritesBins() {
    List<INewsBin> bins = new ArrayList<>();
    try {
      for (INewsBin bin : OwlDAO.getDAO(INewsBinDAO.class).loadAll()) {
        if (bin.getProperty(SyncUtils.GREADER_FAVORITES_BIN) != null)
          bins.add(bin);
      }
    } catch (PersistenceException e) {
      Activator.getDefault().logError(e.getMessage(), e);
    }
    return bins;
  }

  /**
   * @param endpoint the Google Reader API endpoint of an account.
   * @return its Favorites news bin or <code>null</code> if the account has none.
   */
  public static INewsBin findFavoritesBin(URI endpoint) {
    for (INewsBin bin : findFavoritesBins()) {
      if (endpoint.equals(endpointOf(bin)))
        return bin;
    }
    return null;
  }

  /**
   * @param bin a Favorites news bin.
   * @return the endpoint of its account or <code>null</code> if it cannot be determined.
   */
  public static URI endpointOf(INewsBin bin) {
    Object property = bin.getProperty(SyncUtils.GREADER_FAVORITES_BIN);
    if (property instanceof String && StringUtils.isSet((String) property)) {
      try {
        return new URI((String) property);
      } catch (URISyntaxException e) {
        /* Fall through to the news based detection */
      }
    }

    for (INews news : bin.getNews(INews.State.getVisible())) {
      URI endpoint = endpointOf(news);
      if (endpoint != null)
        return endpoint;
    }

    return null;
  }

  /**
   * @param news a news item.
   * @return the Google Reader API endpoint of its feed or <code>null</code>.
   */
  public static URI endpointOf(INews news) {
    String feedLink = news.getFeedLinkAsText();
    if (!StringUtils.isSet(feedLink) || !SyncUtils.isGReader(feedLink))
      return null;

    try {
      return GReaderUtils.toEndpoint(new URI(feedLink));
    } catch (URISyntaxException e) {
      return null;
    }
  }

  /**
   * Synchronizes every Favorites news bin once. A failing account is logged
   * and skipped so that the remaining accounts still synchronize.
   *
   * @param monitor a progress monitor.
   * @return the total number of synchronized items.
   */
  public static int synchronizeAll(IProgressMonitor monitor) {
    int itemCount = 0;
    for (INewsBin bin : findFavoritesBins()) {
      if (monitor != null && monitor.isCanceled())
        break;
      try {
        itemCount += synchronize(bin, monitor);
      } catch (Exception e) {
        Activator.getDefault().logError(e.getMessage(), e);
      }
    }
    return itemCount;
  }

  /**
   * Synchronizes one Favorites news bin with its account.
   *
   * @param bin the Favorites news bin.
   * @param monitor a progress monitor.
   * @return the number of synchronized items.
   * @throws ConnectionException in case of any connection or protocol error.
   */
  public static int synchronize(INewsBin bin, IProgressMonitor monitor) throws ConnectionException {
    if (!SYNCING.compareAndSet(false, true))
      return 0;

    try {
      return doSynchronize(bin, monitor);
    } finally {
      SYNCING.set(false);
    }
  }

  private static int doSynchronize(INewsBin bin, IProgressMonitor monitor) throws ConnectionException {
    /* Only a news bin marked as Favorites bin is synchronized */
    if (bin.getProperty(SyncUtils.GREADER_FAVORITES_BIN) == null)
      return 0;

    URI endpoint = endpointOf(bin);
    if (endpoint == null)
      return 0;

    IProgressMonitor effectiveMonitor = monitor != null ? monitor : new NullProgressMonitor();
    if (effectiveMonitor.isCanceled())
      return 0;

    String authToken = GReaderUtils.getAuthToken(endpoint);
    if (!StringUtils.isSet(authToken))
      throw new ConnectionException(Activator.getDefault().createErrorStatus("No Google Reader API token is stored for " + endpoint + ". Please create the Google Reader account again.", null)); //$NON-NLS-1$ //$NON-NLS-2$

    GReaderClient client = new GReaderClient();
    JSONObject json = client.fetchStarredContents(endpoint, authToken, STARRED_STREAM, effectiveMonitor);
    if (effectiveMonitor.isCanceled())
      return 0;

    Map<String, INews> serverNews = new HashMap<>();
    List<INews> parsed = parse(json, endpoint);
    for (INews news : parsed) {
      String key = keyOf(news);
      if (key != null)
        serverNews.put(key, news);
    }

    Map<String, INews> localNews = new HashMap<>();
    Set<String> accountKeys = new HashSet<>();
    for (INews news : bin.getNews(INews.State.getVisible())) {
      String key = keyOf(news);
      if (key == null)
        continue;

      localNews.put(key, news);
      if (endpoint.equals(endpointOf(news)))
        accountKeys.add(key);
    }

    Set<String> previouslySynchronized = lastSynchronized(bin);
    Set<String> localStarred = StarredSyncPlan.filterToAccount(localNews.keySet(), accountKeys, previouslySynchronized);
    StarredSyncPlan plan = new StarredSyncPlan(serverNews.keySet(), localStarred, previouslySynchronized);
    /* Uploads first: if the server cannot be updated, local additions are not removed either */
    int itemCount = 0;
    itemCount += editTags(client, endpoint, authToken, plan.upload, true, effectiveMonitor);
    itemCount += editTags(client, endpoint, authToken, plan.removeRemote, false, effectiveMonitor);
    if (effectiveMonitor.isCanceled())
      return itemCount;

    /* Local additions: copy the server news into the news bin */
    List<INews> toSave = new ArrayList<>();
    for (String key : plan.download) {
      if (effectiveMonitor.isCanceled())
        break;
      INews serverItem = serverNews.get(key);
      if (serverItem == null || localNews.containsKey(key))
        continue;
      toSave.add(Owl.getModelFactory().createNews(serverItem, bin));
    }
    if (!toSave.isEmpty()) {
      OwlDAO.saveAll(toSave);
      OwlDAO.save(bin);
    }

    /* Local removals: delete the copies from the news bin */
    List<INews> toDelete = new ArrayList<>();
    for (String key : plan.removeLocal) {
      INews localItem = localNews.get(key);
      if (localItem != null)
        toDelete.add(localItem);
    }
    removeFromBin(bin, toDelete);

    /* Store the synchronized state only when it changed to avoid further bin events */
    Set<String> merged = plan.merged();
    if (!merged.equals(previouslySynchronized)) {
      bin.setProperty(SyncUtils.GREADER_STARRED_KEYS, merged.toArray(new String[merged.size()]));
      OwlDAO.save(bin);
    }

    Controller.getDefault().getSavedSearchService().forceQuickUpdate();

    return itemCount + toSave.size() + toDelete.size();
  }

  private static List<INews> parse(JSONObject json, URI endpoint) throws ConnectionException {
    try {
      IFeed feed = Owl.getModelFactory().createFeed(null, endpoint);
      feed.setBase(endpoint);
      Owl.getInterpreter().interpretJSONObject(json, feed);
      return new ArrayList<>(feed.getNews());
    } catch (Exception e) {
      throw new ConnectionException(Activator.getDefault().createErrorStatus(e.getMessage(), e));
    }
  }

  private static int editTags(GReaderClient client, URI endpoint, String authToken, Set<String> keys, boolean star, IProgressMonitor monitor) throws ConnectionException {
    if (keys.isEmpty())
      return 0;

    /* Only item ids are sent, the feed does not matter for edit-tag */
    List<String> ids = new ArrayList<>();
    for (String key : keys) {
      String id = idOf(key);
      if (StringUtils.isSet(id))
        ids.add(id);
    }
    if (ids.isEmpty())
      return 0;

    String actionToken = client.fetchToken(endpoint, authToken, monitor);
    Set<String> tags = new HashSet<>();
    tags.add(SyncUtils.CATEGORY_STARRED);

    int itemCount = 0;
    for (int start = 0; start < ids.size(); start += PAGE_SIZE) {
      if (monitor.isCanceled())
        break;
      List<String> chunk = ids.subList(start, Math.min(start + PAGE_SIZE, ids.size()));
      if (star)
        client.editTags(endpoint, authToken, actionToken, chunk, tags, new HashSet<String>(), monitor);
      else
        client.editTags(endpoint, authToken, actionToken, chunk, new HashSet<String>(), tags, monitor);
      itemCount += chunk.size();
    }

    return itemCount;
  }

  private static void removeFromBin(INewsBin bin, List<INews> news) {
    if (news.isEmpty())
      return;

    for (INews item : news)
      bin.removeNews(item);

    try {
      OwlDAO.save(bin);
      OwlDAO.deleteAll(news);
    } catch (PersistenceException e) {
      Activator.getDefault().logError(e.getMessage(), e);
    }
  }

  private static Set<String> lastSynchronized(INewsBin bin) {
    Object property = bin.getProperty(SyncUtils.GREADER_STARRED_KEYS);
    if (property instanceof String[])
      return new LinkedHashSet<>(Arrays.asList((String[]) property));
    if (property instanceof String)
      return new LinkedHashSet<>(Arrays.asList(((String) property).split(","))); //$NON-NLS-1$
    return new HashSet<>();
  }

  /*
   * Item ids are unique per Google Reader API account, so the id alone is the
   * key. Using the feed link as well would not match server items with local
   * copies of the same article, since the interpreter assigns the account
   * endpoint as feed link while copies of bookmarked news keep the feed link
   * of their bookmark.
   */
  private static String keyOf(INews news) {
    if (news.getGuid() == null || !StringUtils.isSet(news.getGuid().getValue()))
      return null;
    return news.getGuid().getValue();
  }

  private static String idOf(String key) {
    return StringUtils.isSet(key) ? key : null;
  }
}
