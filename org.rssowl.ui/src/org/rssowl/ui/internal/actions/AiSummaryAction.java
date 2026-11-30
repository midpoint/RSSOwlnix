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
import org.rssowl.ui.internal.ai.AiSummaryService;
import org.rssowl.ui.internal.ai.AiSummaryService.AiSummaryException;
import org.rssowl.ui.internal.ai.AiSummaryService.Config;
import org.rssowl.ui.internal.dialogs.preferences.AiSummaryPreferencePage;
import org.rssowl.ui.internal.editors.feed.FeedView;
import org.rssowl.ui.internal.editors.feed.NewsBrowserViewer;

import java.lang.reflect.InvocationTargetException;

/**
 * Opens the AI generated summary of a news in the article view or starts to
 * generate it if none is cached yet.
 *
 * @author RSSOwl Development Team
 */
public class AiSummaryAction extends Action {

  /** Action ID */
  public static final String ID = "org.rssowl.ui.AiSummaryAction"; //$NON-NLS-1$

  private final IStructuredSelection fSelection;
  private final Shell fShell;
  private final NewsBrowserViewer fViewer;

  /**
   * @param selection the selected news.
   */
  public AiSummaryAction(IStructuredSelection selection) {
    this(selection, null, null);
  }

  /**
   * @param selection the selected news.
   * @param shell the shell to open dialogs on.
   */
  public AiSummaryAction(IStructuredSelection selection, Shell shell) {
    this(selection, shell, null);
  }

  /**
   * @param selection the selected news.
   * @param shell the shell to open dialogs on.
   * @param viewer the viewer that displays the news or <code>null</code>.
   */
  public AiSummaryAction(IStructuredSelection selection, Shell shell, NewsBrowserViewer viewer) {
    fSelection = selection != null ? selection : StructuredSelection.EMPTY;
    fShell = shell;
    fViewer = viewer;
    setText(Messages.AiSummaryAction_TITLE);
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
   * Shows the cached summary of the news or generates a new one.
   *
   * @param news the news to summarize.
   * @param shell the shell to open dialogs on or <code>null</code>.
   * @param viewer the article viewer that displays the news or <code>null</code>.
   */
  public static void showOrGenerate(INews news, Shell shell, NewsBrowserViewer viewer) {
    Config config = AiSummaryService.getConfig();
    if (!AiSummaryService.isConfigured(config)) {
      openSettings(shell);
      return;
    }

    String cachedSummary = AiSummaryService.getCachedSummary(news);
    if (cachedSummary != null) {
      if (!showSummary(news, viewer))
        showSummaryDialog(shell, cachedSummary);
      return;
    }

    generate(news, config, shell, viewer);
  }

  /**
   * Discards the cached summary and generates a new one.
   *
   * @param news the news to summarize.
   * @param shell the shell to open dialogs on or <code>null</code>.
   * @param viewer the article viewer that displays the news or <code>null</code>.
   */
  public static void regenerate(INews news, Shell shell, NewsBrowserViewer viewer) {
    Config config = AiSummaryService.getConfig();
    if (!AiSummaryService.isConfigured(config)) {
      openSettings(shell);
      return;
    }

    Shell dialogShell = getShell(shell);
    if (dialogShell != null && !MessageDialog.openQuestion(dialogShell, Messages.AiSummaryAction_TITLE, Messages.AiSummaryAction_CONFIRM_REGENERATE))
      return;

    generate(news, config, shell, viewer);
  }

  private static void generate(INews news, Config config, Shell shell, NewsBrowserViewer viewer) {
    final String[] summary = new String[1];
    final Throwable[] error = new Throwable[1];

    ProgressMonitorDialog dialog = new ProgressMonitorDialog(getShell(shell));
    try {
      dialog.run(true, true, new IRunnableWithProgress() {
        @Override
        public void run(IProgressMonitor monitor) {
          monitor.beginTask(Messages.AiSummaryAction_GENERATING, IProgressMonitor.UNKNOWN);
          try {
            summary[0] = AiSummaryService.summarize(news, config, monitor);
            if (!monitor.isCanceled())
              AiSummaryService.saveSummary(news, summary[0]);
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
      Activator.getDefault().getLog().log(new Status(IStatus.ERROR, Activator.PLUGIN_ID, Messages.AiSummaryAction_FAILED, error[0]));
      showErrorDialog(shell, error[0].getMessage() != null ? error[0].getMessage() : Messages.AiSummaryAction_FAILED);
      return;
    }

    if (summary[0] != null && !showSummary(news, viewer))
      showSummaryDialog(shell, summary[0]);
  }

  private static boolean showSummary(INews news, NewsBrowserViewer viewer) {
    if (viewer != null && viewer.showSummary(news.getId()))
      return true;

    IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
    IWorkbenchPage page = window != null ? window.getActivePage() : null;
    IEditorPart editor = page != null ? page.getActiveEditor() : null;
    if (editor instanceof FeedView)
      return ((FeedView) editor).showSummary(news.getId());

    return false;
  }

  private static void showSummaryDialog(Shell shell, String summary) {
    Shell dialogShell = getShell(shell);
    if (dialogShell != null)
      MessageDialog.openInformation(dialogShell, Messages.AiSummaryAction_TITLE, summary);
  }

  private static void showErrorDialog(Shell shell, String message) {
    Shell dialogShell = getShell(shell);
    if (dialogShell != null)
      MessageDialog.openError(dialogShell, Messages.AiSummaryAction_FAILED, message);
  }

  private static void openSettings(Shell shell) {
    Shell dialogShell = getShell(shell);
    if (dialogShell != null) {
      MessageDialog.openInformation(dialogShell, Messages.AiSummaryAction_TITLE, Messages.AiSummaryAction_NOT_CONFIGURED);
      PreferencesUtil.createPreferenceDialogOn(dialogShell, AiSummaryPreferencePage.ID, null, null).open();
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