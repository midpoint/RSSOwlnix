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

/**
 * Helpers to deal with the names of theme properties that the workbench sends
 * to registered property change listeners.
 *
 * @author bpasero
 */
public class ThemeProperties {

  private ThemeProperties() {
    /* Prevent Instantiation */
  }

  /**
   * The workbench may either send the plain id of a theme element or qualify
   * it with the id of the current theme (and the CSS theme). This method
   * checks both forms so that a listener reacts to the element no matter how
   * the property is named.
   *
   * @param property the property that changed, may be <code>null</code>.
   * @param id the id of the theme element to check.
   * @return <code>true</code> if the property refers to the given theme element.
   */
  public static boolean isPropertyOf(String property, String id) {
    if (property == null || id == null)
      return false;

    return property.equals(id) || property.endsWith("." + id); //$NON-NLS-1$
  }
}
