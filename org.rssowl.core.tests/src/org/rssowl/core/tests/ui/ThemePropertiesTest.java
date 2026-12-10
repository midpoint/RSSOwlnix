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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.rssowl.ui.internal.util.ThemeProperties;

/**
 * Tests the matching of theme property names sent by the workbench.
 *
 * @author RSSOwl Development Team
 */
public class ThemePropertiesTest {

  private static final String FONT_ID = "org.rssowl.ui.NewsTextFont"; //$NON-NLS-1$

  /**
   * Tests that the plain id matches.
   */
  @Test
  public void testMatchesPlainId() {
    assertTrue(ThemeProperties.isPropertyOf(FONT_ID, FONT_ID));
  }

  /**
   * Tests that an id qualified with a theme id matches.
   */
  @Test
  public void testMatchesQualifiedId() {
    assertTrue(ThemeProperties.isPropertyOf("org.eclipse.ui.defaultTheme." + FONT_ID, FONT_ID)); //$NON-NLS-1$
    assertTrue(ThemeProperties.isPropertyOf("org.eclipse.e4.ui.css.theme.e4_default." + FONT_ID, FONT_ID)); //$NON-NLS-1$
  }

  /**
   * Tests that other properties and null values do not match.
   */
  @Test
  public void testDoesNotMatchOtherProperties() {
    assertFalse(ThemeProperties.isPropertyOf("org.rssowl.ui.HeadlinesFont", FONT_ID)); //$NON-NLS-1$
    assertFalse(ThemeProperties.isPropertyOf("other.org.rssowl.ui.NewsTextFontExtra", FONT_ID)); //$NON-NLS-1$
    assertFalse(ThemeProperties.isPropertyOf(null, FONT_ID));
    assertFalse(ThemeProperties.isPropertyOf(FONT_ID, null));
  }
}
