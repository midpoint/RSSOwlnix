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

package org.rssowl.core.tests.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.rssowl.core.util.SyncUtils;
import org.rssowl.core.internal.persist.Feed;
import org.rssowl.core.internal.persist.Guid;
import org.rssowl.core.internal.persist.NewsBin;
import org.rssowl.core.persist.INews;
import org.rssowl.ui.internal.actions.ToggleFavoriteAction;
import org.rssowl.ui.internal.services.StarredSyncPlan;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Tests the three-way merge used to synchronize the starred items of a Google
 * Reader API account with the local Favorites news bin.
 *
 * @author RSSOwl Development Team
 */
public class GReaderStarredSyncTest {

  private static Set<String> set(String... keys) {
    return new HashSet<>(Arrays.asList(keys));
  }

  /**
   * Server additions are downloaded, local additions are uploaded, and items
   * removed on either side since the last synchronization are removed from
   * the other side. A key removed on both sides is a no-op.
   */
  @Test
  public void testPlan() {
    StarredSyncPlan plan = new StarredSyncPlan(set("serverOnly", "both", "removedLocally"), set("localOnly", "both", "removedRemotely"), set("both", "removedRemotely", "removedLocally"));

    assertEquals(set("serverOnly"), plan.download);
    assertEquals(set("removedRemotely"), plan.removeLocal);
    assertEquals(set("localOnly"), plan.upload);
    assertEquals(set("removedLocally"), plan.removeRemote);
    assertTrue(plan.hasChanges());
    assertEquals(set("serverOnly", "localOnly", "both"), plan.merged());
  }

  /**
   * Without a previous synchronization everything is additive: the union is
   * downloaded and uploaded, nothing is removed.
   */
  @Test
  public void testFirstSyncIsAdditive() {
    StarredSyncPlan plan = new StarredSyncPlan(set("a", "b"), set("b", "c"), null);

    assertEquals(set("a"), plan.download);
    assertEquals(set("c"), plan.upload);
    assertTrue(plan.removeLocal.isEmpty());
    assertTrue(plan.removeRemote.isEmpty());
    assertEquals(set("a", "b", "c"), plan.merged());
  }

  /**
   * Identical sets need no changes.
   */
  @Test
  public void testNoChanges() {
    StarredSyncPlan plan = new StarredSyncPlan(set("a", "b"), set("a", "b"), set("a", "b"));

    assertFalse(plan.hasChanges());
    assertEquals(set("a", "b"), plan.merged());
  }

  /**
   * Items of other feeds that sit in the Favorites bin are neither uploaded
   * nor removed, and they must not enter the stored synchronized set. Items
   * downloaded by an earlier synchronization are recognized as part of the
   * account even though their copies do not carry a Google Reader feed link.
   */
  @Test
  public void testOnlyAccountItemsEnterThePlan() {
    Set<String> localKeys = set("accountNew", "downloaded", "foreign");
    Set<String> accountKeys = set("accountNew");
    Set<String> lastSynchronized = set("downloaded");

    Set<String> filtered = StarredSyncPlan.filterToAccount(localKeys, accountKeys, lastSynchronized);
    assertEquals(set("accountNew", "downloaded"), filtered);

    StarredSyncPlan plan = new StarredSyncPlan(set("downloaded"), filtered, lastSynchronized);
    assertEquals(set("accountNew"), plan.upload);
    assertTrue(plan.removeLocal.isEmpty());
    assertTrue(plan.removeRemote.isEmpty());
    assertEquals(set("accountNew", "downloaded"), plan.merged());
  }

  /**
   * The favorite toggle finds the bin copy by guid value: a copy created by
   * the model factory has a different entity id than its source, so an
   * entity-id based membership test would never match.
   */
  @Test
  public void testFavoriteToggleMatchesByGuid() {
    NewsBin bin = new NewsBin(1L, new org.rssowl.core.internal.persist.Folder(10L, null, "Root"), "Favorites");
    Feed feed = new Feed(2L, java.net.URI.create("https://example.org/feed"));

    INews source = new org.rssowl.core.internal.persist.News(3L, feed, new java.util.Date());
    source.setGuid(new Guid("tag:google.com,2005:reader/item/00000000000000aa", true));
    INews other = new org.rssowl.core.internal.persist.News(4L, feed, new java.util.Date());
    other.setGuid(new Guid("tag:google.com,2005:reader/item/00000000000000bb", true));

    assertTrue(ToggleFavoriteAction.isEnabledFor(source, bin));
    assertFalse(ToggleFavoriteAction.isEnabledFor(source, null));
    assertEquals(null, ToggleFavoriteAction.findInBin(bin, source));

    INews copy = new org.rssowl.core.internal.persist.News(99L, feed, new java.util.Date());
    copy.setGuid(new Guid("tag:google.com,2005:reader/item/00000000000000aa", true));
    assertFalse(copy.getId().equals(source.getId()));
    bin.addNews(copy);
    assertEquals(copy, ToggleFavoriteAction.findInBin(bin, source));
    assertEquals(null, ToggleFavoriteAction.findInBin(bin, other));
  }

  /**
   * The Favorites bin marker and the last-synchronized keys are persisted as
   * entity properties with these keys.
   */
  @Test
  public void testFavoritesBinPropertyKeys() {
    assertEquals("org.rssowl.core.GReaderFavoritesBin", SyncUtils.GREADER_FAVORITES_BIN);
    assertEquals("org.rssowl.core.GReaderStarredKeys", SyncUtils.GREADER_STARRED_KEYS);
  }
}
