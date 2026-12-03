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

package org.rssowl.ui.internal.actions;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.jface.action.Action;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.operation.IRunnableWithProgress;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.dialogs.PreferencesUtil;
import org.rssowl.core.persist.INews;
import org.rssowl.ui.internal.Activator;
import org.rssowl.ui.internal.ai.AiSummaryService.AiSummaryException;
import org.rssowl.ui.internal.ai.AiTranslationService;
import org.rssowl.ui.internal.ai.AiTranslationService.Config;
import org.rssowl.ui.internal.dialogs.preferences.AiTranslationPreferencePage;
import org.rssowl.ui.internal.editors.feed.FeedView;
import org.rssowl.ui.internal.editors.feed.NewsBrowserViewer;

import java.lang.reflect.InvocationTargetException;

/**
 * Shows the cached translation of a news in the article view or starts to
 * translate it if none is cached yet.
 *
 * @author RSSOwl Development Team
 */
public class AiTranslationAction extends Action {

  /** Action ID */
  public static final String ID = "org.rssowl.ui.AiTranslationAction"; //$NON-NLS-1$

  private final IStructuredSelection fSelection;
  private final Shell fShell;
  private final NewsBrowserViewer fViewer;

  /**
   * @param selection the selected news.
   */
  public AiTranslationAction(IStructuredSelection selection) {
    this(selection, null, null);
  }

  /**
   * @param selection the selected news.
   * @param shell the shell to open dialogs on.
   */
  public AiTranslationAction(IStructuredSelection selection, Shell shell) {
    this(selection, shell, null);
  }

  /**
   * @param selection the selected news.
   * @param shell the shell to open dialogs on.
   * @param viewer the viewer that displays the news or <code>null</code>.
   */
  public AiTranslationAction(IStructuredSelection selection, Shell shell, NewsBrowserViewer viewer) {
    fSelection = selection != null ? selection : StructuredSelection.EMPTY;
    fShell = shell;
    fViewer = viewer;
    setText(Messages.AiTranslationAction_TITLE);
    setId(ID);
    setActionDefinitionId(ID);
    setEnabled(getNews() != null);
  }

  /*
   * @see org.eclipse.jface.action.Action#run()
   */
  @Override
  public void run() {
    INews news = getNews();
    if (news != null)
      showOrGenerate(news, fShell, fViewer);
  }

  /**
   * Shows the cached translation of the news or generates a new one.
   *
   * @param news the news to translate.
   * @param shell the shell to open dialogs on or <code>null</code>.
   * @param viewer the article viewer that displays the news or <code>null</code>.
   */
  public static void showOrGenerate(INews news, Shell shell, NewsBrowserViewer viewer) {
    Config config = AiTranslationService.getConfig();
    if (!AiTranslationService.isConfigured(config)) {
      openSettings(shell);
      return;
    }

    String cachedTranslation = AiTranslationService.getCachedTranslation(news);
    if (cachedTranslation != null) {
      if (!showTranslation(news, viewer))
        showTranslationDialog(shell, cachedTranslation);
      return;
    }

    translate(news, config, shell, viewer);
  }

  /**
   * Discards the cached translation and generates a new one.
   *
   * @param news the news to translate.
   * @param shell the shell to open dialogs on or <code>null</code>.
   * @param viewer the article viewer that displays the news or <code>null</code>.
   */
  public static void regenerate(INews news, Shell shell, NewsBrowserViewer viewer) {
    Config config = AiTranslationService.getConfig();
    if (!AiTranslationService.isConfigured(config)) {
      openSettings(shell);
      return;
    }

    Shell dialogShell = getShell(shell);
    if (dialogShell != null && !MessageDialog.openQuestion(dialogShell, Messages.AiTranslationAction_TITLE, Messages.AiTranslationAction_CONFIRM_REGENERATE))
      return;

    translate(news, config, shell, viewer);
  }

  /**
   * Hides the translation box of the given news so that the original article
   * is shown again.
   *
   * @param news the news to show untranslated.
   * @param viewer the article viewer that displays the news or <code>null</code>.
   */
  public static void showOriginal(INews news, NewsBrowserViewer viewer) {
    if (viewer != null)
      viewer.hideTranslation(news.getId());
  }

  private static void translate(INews news, Config config, Shell shell, NewsBrowserViewer viewer) {
    final String[] translation = new String[1];
    final Throwable[] error = new Throwable[1];

    ProgressMonitorDialog dialog = new ProgressMonitorDialog(getShell(shell));
    try {
      dialog.run(true, true, new IRunnableWithProgress() {
        @Override
        public void run(IProgressMonitor monitor) {
          monitor.beginTask(Messages.AiTranslationAction_TRANSLATING, IProgressMonitor.UNKNOWN);
          try {
            translation[0] = AiTranslationService.translate(news, config, monitor);
            if (!monitor.isCanceled())
              AiTranslationService.saveTranslation(news, translation[0]);
          } catch (AiSummaryException e) {
            error[0] = e;
          } catch (RuntimeException e) {
            Activator.getDefault().logError(e.getMessage(), e);
            error[0] = e;
          } finally {
            monitor.done();
          }
        }
      });
    } catch (InvocationTargetException e) {
      error[0] = e.getCause() != null ? e.getCause() : e;
    } catch (InterruptedException e) {
      return; // Canceled by the user
    }

    if (error[0] != null) {
      Activator.getDefault().getLog().log(new Status(IStatus.ERROR, Activator.PLUGIN_ID, Messages.AiTranslationAction_FAILED, error[0]));
      showErrorDialog(shell, error[0].getMessage() != null ? error[0].getMessage() : Messages.AiTranslationAction_FAILED);
      return;
    }

    if (translation[0] != null && !showTranslation(news, viewer))
      showTranslationDialog(shell, translation[0]);
  }

  private static boolean showTranslation(INews news, NewsBrowserViewer viewer) {
    if (viewer != null && viewer.showTranslation(news.getId()))
      return true;

    IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
    IWorkbenchPage page = window != null ? window.getActivePage() : null;
    IEditorPart editor = page != null ? page.getActiveEditor() : null;
    if (editor instanceof FeedView)
      return ((FeedView) editor).showTranslation(news.getId());

    return false;
  }

  private static void showTranslationDialog(Shell shell, String translation) {
    Shell dialogShell = getShell(shell);
    if (dialogShell != null)
      MessageDialog.openInformation(dialogShell, Messages.AiTranslationAction_TITLE, translation);
  }

  private static void showErrorDialog(Shell shell, String message) {
    Shell dialogShell = getShell(shell);
    if (dialogShell != null)
      MessageDialog.openError(dialogShell, Messages.AiTranslationAction_FAILED, message);
  }

  private static void openSettings(Shell shell) {
    Shell dialogShell = getShell(shell);
    if (dialogShell != null) {
      MessageDialog.openInformation(dialogShell, Messages.AiTranslationAction_TITLE, Messages.AiTranslationAction_NOT_CONFIGURED);
      PreferencesUtil.createPreferenceDialogOn(dialogShell, AiTranslationPreferencePage.ID, null, null).open();
    }
  }

  private static Shell getShell(Shell shell) {
    if (shell != null && !shell.isDisposed())
      return shell;

    IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
    if (window != null && window.getShell() != null && !window.getShell().isDisposed())
      return window.getShell();

    return null;
  }

  private INews getNews() {
    for (Object element : fSelection.toList()) {
      if (element instanceof INews)
        return (INews) element;
    }

    return null;
  }
}
