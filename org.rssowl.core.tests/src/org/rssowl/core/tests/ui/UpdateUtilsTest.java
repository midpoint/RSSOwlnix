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

package org.rssowl.core.tests.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.rssowl.ui.internal.util.UpdateUtils;

/**
 * Tests the version handling of the update check.
 *
 * @author RSSOwl Development Team
 */
public class UpdateUtilsTest {

  /**
   * Tests that the version is read from the URL of a release tag.
   */
  @Test
  public void testReleaseVersionFromUrl() {
    assertEquals("3.0.22", UpdateUtils.releaseVersionFromUrl("https://github.com/midpoint/RSSOwlnix/releases/tag/v3.0.22")); //$NON-NLS-1$ //$NON-NLS-2$
    assertEquals("3.0.22", UpdateUtils.releaseVersionFromUrl("https://github.com/midpoint/RSSOwlnix/releases/tag/3.0.22")); //$NON-NLS-1$ //$NON-NLS-2$
    assertNull(UpdateUtils.releaseVersionFromUrl("https://github.com/midpoint/RSSOwlnix/releases/latest")); //$NON-NLS-1$
    assertNull(UpdateUtils.releaseVersionFromUrl(null));
  }

  /**
   * The release source is taken from the system property first, then from the
   * configured preference, and falls back to the default. Missing schemes and
   * trailing slashes are normalized.
   */
  @Test
  public void testBaseUrl() {
    assertEquals(UpdateUtils.DEFAULT_RELEASE_BASE_URL, UpdateUtils.baseUrl(null, null));
    assertEquals(UpdateUtils.DEFAULT_RELEASE_BASE_URL, UpdateUtils.baseUrl("", "   ")); //$NON-NLS-1$ //$NON-NLS-2$
    assertEquals("https://gitee.com/midpoint/RSSOwlnix", UpdateUtils.baseUrl(null, "https://gitee.com/midpoint/RSSOwlnix/")); //$NON-NLS-1$ //$NON-NLS-2$
    assertEquals("https://gitee.com/midpoint/RSSOwlnix", UpdateUtils.baseUrl(null, "gitee.com/midpoint/RSSOwlnix")); //$NON-NLS-1$ //$NON-NLS-2$
    assertEquals("https://mirror.example/repo", UpdateUtils.baseUrl("https://mirror.example/repo//", "https://gitee.com/midpoint/RSSOwlnix")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    assertEquals("http://localhost:8080/repo", UpdateUtils.baseUrl(null, " http://localhost:8080/repo/ ")); //$NON-NLS-1$ //$NON-NLS-2$
  }

  /**
   * Tests the comparison of installed and available versions.
   */
  @Test
  public void testIsNewer() {
    assertTrue(UpdateUtils.isNewer("3.0.21.202612100233", "3.0.22")); //$NON-NLS-1$ //$NON-NLS-2$
    assertTrue(UpdateUtils.isNewer("3.0.2", "3.0.22")); //$NON-NLS-1$ //$NON-NLS-2$
    assertTrue(UpdateUtils.isNewer("3.0.21", "v3.0.22")); //$NON-NLS-1$ //$NON-NLS-2$
    assertFalse(UpdateUtils.isNewer("3.0.22.202612100233", "3.0.22")); //$NON-NLS-1$ //$NON-NLS-2$
    assertFalse(UpdateUtils.isNewer("3.0.22", "3.0.21")); //$NON-NLS-1$ //$NON-NLS-2$
    assertFalse(UpdateUtils.isNewer(null, "3.0.22")); //$NON-NLS-1$
    assertFalse(UpdateUtils.isNewer("3.0.22", null)); //$NON-NLS-1$
    assertFalse(UpdateUtils.isNewer("unknown", "3.0.22")); //$NON-NLS-1$ //$NON-NLS-2$
  }

  /**
   * Tests that the startup configuration keeps the newest copy of an updated
   * bundle and no longer references bundles that left the product.
   */
  @Test
  public void testFixBundles() {
    String obsolete = "org.eclipse.equinox.p2.ui_2.8.0.jar"; //$NON-NLS-1$

    /* Duplicates: the bundle pool copy is newer than the installation copy */
    assertEquals("reference:file:../../.rssowlnix/plugins/org.rssowl.ui_3.0.2.202612100654.jar@4", //$NON-NLS-1$
        UpdateUtils.fixBundles("reference:file:org.rssowl.ui_3.0.2.202612100254.jar@4," //$NON-NLS-1$
            + "reference:file:../../.rssowlnix/plugins/org.rssowl.ui_3.0.2.202612100654.jar@4", obsolete));

    /* The newer entry may come first as well */
    assertEquals("reference:file:../../plugins/org.rssowl.ui_3.0.2.202612100654.jar@4", //$NON-NLS-1$
        UpdateUtils.fixBundles("reference:file:../../plugins/org.rssowl.ui_3.0.2.202612100654.jar@4," //$NON-NLS-1$
            + "reference:file:org.rssowl.ui_3.0.2.202612100254.jar@4", obsolete));

    /* Obsolete bundles are dropped, unrelated entries are kept as they are */
    assertEquals("reference:file:org.rssowl.core_3.0.2.202612100654.jar@4", //$NON-NLS-1$
        UpdateUtils.fixBundles("reference:file:org.rssowl.core_3.0.2.202612100654.jar@4," //$NON-NLS-1$
            + "reference:file:plugins/" + obsolete + "@4", obsolete)); //$NON-NLS-1$ //$NON-NLS-2$

    /* Entries that are not a bundle file are untouched */
    assertEquals("reference:file:plugins/,reference:file:foo.jar", //$NON-NLS-1$
        UpdateUtils.fixBundles("reference:file:plugins/,reference:file:foo.jar", obsolete)); //$NON-NLS-1$

    /* config.ini escapes the colons, the duplicates must still be found */
    assertEquals("reference\\:file\\:../../plugins/org.rssowl.ui_3.0.2.202612100654.jar@4", //$NON-NLS-1$
        UpdateUtils.fixBundles("reference\\:file\\:org.rssowl.ui_3.0.2.202612100254.jar@4," //$NON-NLS-1$
            + "reference\\:file\\:../../plugins/org.rssowl.ui_3.0.2.202612100654.jar@4", obsolete)); //$NON-NLS-1$
  }
}
