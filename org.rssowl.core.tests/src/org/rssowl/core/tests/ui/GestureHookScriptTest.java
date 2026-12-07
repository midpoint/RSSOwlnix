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
import org.rssowl.ui.internal.util.CBrowser;

/**
 * Tests that only real user input inside the browser counts as a gesture.
 *
 * @author RSSOwl Development Team
 */
public class GestureHookScriptTest {

  @Test
  public void scriptOnlyReportsTrustedEvents() {
    String script = CBrowser.createGestureHookScript();

    assertTrue(script.contains("e.isTrusted !== true")); //$NON-NLS-1$
    assertTrue(script.contains("'mousedown'")); //$NON-NLS-1$
    assertTrue(script.contains("'mouseup'")); //$NON-NLS-1$
    assertTrue(script.contains("'keydown'")); //$NON-NLS-1$
    assertTrue(script.contains("window.rssowlUserGesture()")); //$NON-NLS-1$
    assertFalse("must not trust synthetic events", script.contains("e.isTrusted !== false")); //$NON-NLS-1$
  }
}
