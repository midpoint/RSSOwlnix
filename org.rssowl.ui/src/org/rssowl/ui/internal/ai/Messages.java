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

package org.rssowl.ui.internal.ai;

import org.eclipse.osgi.util.NLS;
import org.rssowl.core.util.ExternalMessages;

public class Messages extends NLS {
  private static final String BUNDLE_NAME = "org.rssowl.ui.internal.ai.messages"; //$NON-NLS-1$
  public static String AiSummaryFormatter_COPY;
  public static String AiSummaryFormatter_REGENERATE;
  public static String AiSummaryFormatter_TITLE;
  public static String AiSummaryService_CANCELED;
  public static String AiSummaryService_CONNECTION_FAILED;
  public static String AiSummaryService_INVALID_RESPONSE;
  public static String AiSummaryService_INVALID_URL;
  public static String AiSummaryService_NO_CONTENT;
  public static String AiSummaryService_PREPARE_FAILED;
  public static String AiSummaryService_REQUEST_FAILED;
  public static String AiTranslationService_NO_CONTENT;
  public static String AiTranslationFormatter_COPY;
  public static String AiTranslationFormatter_REGENERATE;
  public static String AiTranslationFormatter_TITLE;
  public static String AiTranslationFormatter_VIEW_ORIGINAL;

  private Messages() {}

  static {
    // initialize resource bundle
    ExternalMessages.initializeMessages(BUNDLE_NAME, Messages.class);

    /* Fall back to the bundled messages when running from plain class files */
    try {
      ClassLoader loader = Messages.class.getClassLoader();
      java.util.ResourceBundle bundle = java.util.ResourceBundle.getBundle(BUNDLE_NAME, java.util.Locale.getDefault(), loader);
      for (java.lang.reflect.Field field : Messages.class.getFields()) {
        field.set(null, bundle.getString(field.getName()));
      }
    } catch (Exception e) {
      // Keep the messages that were loaded by the application
    }
  }
}
