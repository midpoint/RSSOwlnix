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

package org.rssowl.ui.internal.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Helpers to evaluate the release information used by the update check.
 *
 * @author RSSOwl Development Team
 */
public final class UpdateUtils {

  private static final Pattern RELEASE_TAG = Pattern.compile(".*/releases/tag/v?([0-9]+(?:\\.[0-9]+)*).*"); //$NON-NLS-1$

  private static final Pattern VERSION = Pattern.compile("v?([0-9]+(?:\\.[0-9]+)*).*"); //$NON-NLS-1$

  private UpdateUtils() {
    /* Prevent Instantiation */
  }

  /**
   * Extracts the release version from the final URL that GitHub redirects the
   * "latest release" request to.
   *
   * @param url the final URL, e.g. {@code .../releases/tag/v3.0.22}.
   * @return the version without the leading {@code v}, or <code>null</code> if
   * the URL does not point to a release tag.
   */
  public static String releaseVersionFromUrl(String url) {
    if (url == null)
      return null;

    Matcher matcher = RELEASE_TAG.matcher(url);
    return matcher.matches() ? matcher.group(1) : null;
  }

  /**
   * Compares two version strings by their major, minor and patch numbers. Any
   * qualifier (like a build timestamp) is ignored.
   *
   * @param currentVersion the version that is currently installed.
   * @param latestVersion the version that is available.
   * @return <code>true</code> if the latest version is newer than the current
   * version.
   */
  public static boolean isNewer(String currentVersion, String latestVersion) {
    int[] current = parseVersion(currentVersion);
    int[] latest = parseVersion(latestVersion);
    if (current == null || latest == null)
      return false;

    for (int i = 0; i < current.length; i++) {
      if (latest[i] != current[i])
        return latest[i] > current[i];
    }

    return false;
  }

  private static int[] parseVersion(String version) {
    if (version == null)
      return null;

    Matcher matcher = VERSION.matcher(version.trim());
    if (!matcher.matches())
      return null;

    String[] parts = matcher.group(1).split("\\."); //$NON-NLS-1$
    int[] result = new int[3];
    for (int i = 0; i < result.length && i < parts.length; i++) {
      try {
        result[i] = Integer.parseInt(parts[i]);
      } catch (NumberFormatException e) {
        return null;
      }
    }

    return result;
  }
}
