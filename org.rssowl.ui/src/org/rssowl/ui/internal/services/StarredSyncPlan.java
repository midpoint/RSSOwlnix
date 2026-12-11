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

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Plans the bidirectional synchronization of a Google Reader account's starred
 * items with the local Favorites news bin. The plan is a pure three-way merge
 * of the server set, the local set and the set stored at the last successful
 * synchronization: items added on either side are copied to the other side,
 * items removed on either side since the last synchronization are removed from
 * the other side, and everything else is left alone. Without a three-way
 * comparison a one-sided removal cannot be told apart from a not yet
 * downloaded addition.
 *
 * @author RSSOwl Development Team
 */
public final class StarredSyncPlan {

  /** Item keys (feed link + '#' + item id) that are starred on the server. */
  public final Set<String> serverStarred;

  /** Item keys that are contained in the local Favorites news bin. */
  public final Set<String> localStarred;

  /** Item keys that were synchronized at the last successful synchronization. */
  public final Set<String> lastSynchronized;

  /** Keys to copy from the server into the local news bin. */
  public final Set<String> download;

  /** Keys to remove from the local news bin because they were unstarred on the server. */
  public final Set<String> removeLocal;

  /** Keys to star on the server because they were added to the local news bin. */
  public final Set<String> upload;

  /** Keys to unstar on the server because they were removed from the local news bin. */
  public final Set<String> removeRemote;

  /**
   * @param serverStarred the starred item keys reported by the server.
   * @param localStarred the starred item keys found in the local news bin.
   * @param lastSynchronized the starred item keys of the last synchronization,
   * or <code>null</code> if there was none yet.
   */
  public StarredSyncPlan(Set<String> serverStarred, Set<String> localStarred, Set<String> lastSynchronized) {
    this.serverStarred = new LinkedHashSet<>(serverStarred != null ? serverStarred : new HashSet<String>());
    this.localStarred = new LinkedHashSet<>(localStarred != null ? localStarred : new HashSet<String>());
    this.lastSynchronized = new LinkedHashSet<>(lastSynchronized != null ? lastSynchronized : new HashSet<String>());

    /* Server has it, the news bin does not: new on the server or removed locally */
    Set<String> serverOnly = minus(this.serverStarred, this.localStarred);
    download = minus(serverOnly, this.lastSynchronized);
    removeRemote = intersect(serverOnly, this.lastSynchronized);

    /* The news bin has it, the server does not: new locally or removed on the server */
    Set<String> localOnly = minus(this.localStarred, this.serverStarred);
    upload = minus(localOnly, this.lastSynchronized);
    removeLocal = intersect(localOnly, this.lastSynchronized);
  }

  /**
   * Filters the keys of the local news bin down to the items that belong to
   * the account. Only those items can be starred or unstarred on the server:
   * the starred state of an item of another feed or another account is unknown
   * to the server, and servers that derive their internal entry id from the
   * item id, like FreshRSS, could even map a foreign id to an unrelated entry.
   * Items downloaded by an earlier synchronization are recognized through the
   * set of the last synchronization, because their copies carry an HTTP feed
   * link and cannot be traced back to the account otherwise. Foreign items
   * must not enter the merge at all, since they would be mistaken for items
   * removed on the server on the next synchronization.
   *
   * @param localKeys all item keys of the local news bin.
   * @param accountKeys the item keys whose feed is part of the account.
   * @param lastSynchronized the item keys synchronized last time.
   * @return the local keys that belong to the account.
   */
  public static Set<String> filterToAccount(Set<String> localKeys, Set<String> accountKeys, Set<String> lastSynchronized) {
    Set<String> result = new LinkedHashSet<>();
    for (String key : localKeys) {
      if (accountKeys.contains(key) || lastSynchronized.contains(key))
        result.add(key);
    }
    return result;
  }

  /**
   * @return <code>true</code> if the plan contains any change.
   */
  public boolean hasChanges() {
    return !download.isEmpty() || !removeLocal.isEmpty() || !upload.isEmpty() || !removeRemote.isEmpty();
  }

  /**
   * @return the starred item keys to store after a successful synchronization:
   * every key that is starred on the server or in the local news bin, except
   * the ones removed on one side.
   */
  public Set<String> merged() {
    Set<String> merged = new LinkedHashSet<>(serverStarred);
    merged.addAll(localStarred);
    merged.removeAll(removeLocal);
    merged.removeAll(removeRemote);
    return merged;
  }

  private static Set<String> minus(Set<String> first, Set<String> second) {
    Set<String> result = new LinkedHashSet<>(first);
    result.removeAll(second);
    return result;
  }

  private static Set<String> intersect(Set<String> first, Set<String> second) {
    Set<String> result = new LinkedHashSet<>(first);
    result.retainAll(second);
    return result;
  }
}
