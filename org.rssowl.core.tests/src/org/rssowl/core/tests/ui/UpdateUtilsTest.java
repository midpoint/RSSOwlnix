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
}
