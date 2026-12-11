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

import org.osgi.framework.Version;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Helpers to evaluate the release information used by the update check.
 *
 * @author RSSOwl Development Team
 */
public final class UpdateUtils {

  /** The repository used when no update source is configured. */
  public static final String DEFAULT_RELEASE_BASE_URL = "https://github.com/midpoint/RSSOwlnix"; //$NON-NLS-1$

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
   * Resolves the base URL of the release source. The system property takes
   * precedence over the configured preference so that the update check can be
   * pointed at a test server. A missing scheme is completed with HTTPS and
   * trailing slashes are removed, because the API paths are appended to the
   * base URL.
   *
   * @param systemPropertyValue the value of the {@code rssowl.update.baseUrl}
   * system property, may be <code>null</code>.
   * @param preferenceValue the configured update source, may be
   * <code>null</code> or empty.
   * @return the normalized base URL, or the default release source if neither
   * value is set.
   */
  public static String baseUrl(String systemPropertyValue, String preferenceValue) {
    String value = isSet(systemPropertyValue) ? systemPropertyValue : preferenceValue;
    if (!isSet(value))
      value = DEFAULT_RELEASE_BASE_URL;

    value = value.trim();
    if (!value.contains("://")) //$NON-NLS-1$
      value = "https://" + value; //$NON-NLS-1$

    int schemeEnd = value.indexOf("://") + 3; //$NON-NLS-1$
    int end = value.length();
    while (end > schemeEnd && value.charAt(end - 1) == '/')
      end--;

    return value.substring(0, end);
  }

  private static boolean isSet(String value) {
    return value != null && value.trim().length() > 0;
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

  /**
   * Repairs the value of the {@code osgi.bundles} property of a startup
   * configuration. Bundles whose identifier is listed in
   * <code>obsoleteBundleIds</code> are dropped. If a bundle is listed more than
   * once, which happens after an update because the new copy is installed into
   * the user's bundle pool while the original entry remains, only the entry
   * with the highest version is kept.
   *
   * @param bundles the value of the property, a comma separated list of bundle
   * entries such as {@code reference:file:plugins/foo_1.0.0.jar@4}.
   * @param obsoleteBundleIds identifiers of bundles that are no longer part of
   * the product.
   * @return the repaired value.
   */
  public static String fixBundles(String bundles, String... obsoleteBundleIds) {
    List<String> kept = new ArrayList<String>();
    Map<String, Integer> indexById = new HashMap<String, Integer>();

    for (String entry : bundles.split(",")) { //$NON-NLS-1$
      if (isObsolete(entry, obsoleteBundleIds))
        continue;

      String id = bundleId(entry);
      if (id == null) {
        kept.add(entry);
        continue;
      }

      Integer index = indexById.get(id);
      if (index == null) {
        indexById.put(id, Integer.valueOf(kept.size()));
        kept.add(entry);
      } else if (isNewerVersion(entry, kept.get(index.intValue()))) {
        kept.set(index.intValue(), entry);
      }
    }

    StringBuilder result = new StringBuilder();
    for (String entry : kept) {
      if (result.length() > 0)
        result.append(',');
      result.append(entry);
    }

    return result.toString();
  }

  private static boolean isObsolete(String entry, String[] obsoleteBundleIds) {
    if (obsoleteBundleIds == null)
      return false;

    for (String id : obsoleteBundleIds) {
      if (entry.contains(id))
        return true;
    }

    return false;
  }

  /*
   * Extracts the bundle symbolic name from an entry like
   * "reference:file:../../.rssowlnix/plugins/org.example_1.0.0.jar@4".
   */
  private static String bundleId(String entry) {
    String name = bundleName(entry);
    int underscore = name.lastIndexOf('_');
    return underscore > 0 ? name.substring(0, underscore) : null;
  }

  private static String bundleVersion(String entry) {
    String name = bundleName(entry);
    int underscore = name.lastIndexOf('_');
    return underscore > 0 && underscore < name.length() - 1 ? name.substring(underscore + 1) : null;
  }

  private static String bundleName(String entry) {
    int startLevel = entry.indexOf('@');
    String path = startLevel >= 0 ? entry.substring(0, startLevel) : entry;

    /* Backslashes escape ":" and "=" in the properties file */
    path = path.replace("\\:", ":").replace("\\=", "="); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

    /* Drop the URL such as "reference:file:" in front of the bundle path */
    int file = path.lastIndexOf("file:"); //$NON-NLS-1$
    if (file >= 0)
      path = path.substring(file + 5);

    int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
    if (slash >= 0)
      path = path.substring(slash + 1);

    if (path.endsWith(".jar")) //$NON-NLS-1$
      path = path.substring(0, path.length() - 4);

    return path;
  }

  private static boolean isNewerVersion(String first, String second) {
    String firstVersion = bundleVersion(first);
    String secondVersion = bundleVersion(second);
    if (firstVersion == null || secondVersion == null)
      return firstVersion != null;

    try {
      return new Version(firstVersion).compareTo(new Version(secondVersion)) > 0;
    } catch (IllegalArgumentException e) {
      return firstVersion.compareTo(secondVersion) > 0;
    }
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
