/*   **********************************************************************  **
 **   Copyright notice                                                       **
 **                                                                          **
 **   (c) 2005-2011 RSSOwl Development Team                                  **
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
import org.eclipse.core.runtime.jobs.IJobChangeEvent;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.core.runtime.jobs.JobChangeAdapter;
import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.IAction;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IObjectActionDelegate;
import org.eclipse.ui.IWorkbenchPart;
import org.eclipse.ui.PlatformUI;
import org.rssowl.core.Owl;
import org.rssowl.core.persist.IFolder;
import org.rssowl.core.persist.IMark;
import org.rssowl.core.persist.INewsBin;
import org.rssowl.core.persist.dao.OwlDAO;
import org.rssowl.core.util.SyncUtils;
import org.rssowl.ui.internal.Activator;
import org.rssowl.ui.internal.dialogs.bookmark.SyncAccountTarget;
import org.rssowl.ui.internal.services.GReaderFavoritesSync;

import java.net.URI;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Synchronizes the Favorites news bin of a Google Reader API account with the
 * starred items of the server. Available from the context menu of a Favorites
 * news bin and of the folder of a Google Reader API account.
 *
 * @author RSSOwl Development Team
 */
public class SyncFavoritesAction extends Action implements IObjectActionDelegate {

  private static final AtomicBoolean fSyncRunning = new AtomicBoolean();

  private INewsBin fBin;
  private URI fEndpoint;
  private IFolder fFolder;
  private org.eclipse.swt.widgets.Shell fShell;

  /** Keep for Reflection */
  public SyncFavoritesAction() {}

  /*
   * @see org.eclipse.jface.action.Action#run()
   */
  @Override
  public void run() {
    if (fEndpoint == null || !fSyncRunning.compareAndSet(false, true))
      return;

    final INewsBin bin = getOrCreateBin();
    if (bin == null) {
      fSyncRunning.set(false);
      return;
    }

    Job job = new Job(Messages.SyncFavoritesAction_SYNCING) {
      @Override
      protected IStatus run(IProgressMonitor monitor) {
        try {
          GReaderFavoritesSync.synchronize(bin, monitor);
          return Status.OK_STATUS;
        } catch (Exception e) {
          return Activator.getDefault().createErrorStatus(e.getMessage(), e);
        } finally {
          fSyncRunning.set(false);
        }
      }
    };
    job.setUser(true);
    job.addJobChangeListener(new JobChangeAdapter() {
      @Override
      public void done(IJobChangeEvent event) {
        final IStatus result = event.getResult();
        if (result != null && !result.isOK() && !result.matches(IStatus.CANCEL)) {
          final String message = result.getMessage();
          Display.getDefault().asyncExec(new Runnable() {
            @Override
            public void run() {
              MessageDialog.openError(fShell, Messages.SyncFavoritesAction_TITLE, NLS.bind(Messages.SyncFavoritesAction_FAILED, message != null ? message : "")); //$NON-NLS-1$
            }
          });
        }
      }
    });
    job.schedule();
  }

  /*
   * Creates the Favorites bin on first use when the account folder is
   * selected, so that existing accounts can adopt the feature as well.
   */
  private INewsBin getOrCreateBin() {
    if (fBin != null)
      return fBin;

    if (fFolder == null || fEndpoint == null)
      return null;

    try {
      String binName = org.rssowl.ui.internal.dialogs.bookmark.Messages.GReaderAccountWizard_FAVORITES_BIN;
      for (IMark mark : fFolder.getMarks()) {
        if (mark instanceof INewsBin && binName.equals(mark.getName())) {
          fBin = (INewsBin) mark;
          /* Adopt a manually created bin of the same name */
          if (fBin.getProperty(SyncUtils.GREADER_FAVORITES_BIN) == null) {
            fBin.setProperty(SyncUtils.GREADER_FAVORITES_BIN, fEndpoint.toASCIIString());
            OwlDAO.save(fFolder);
          }
          return fBin;
        }
      }

      fBin = Owl.getModelFactory().createNewsBin(null, fFolder, binName);
      fBin.setProperty(SyncUtils.GREADER_FAVORITES_BIN, fEndpoint.toASCIIString());
      OwlDAO.save(fFolder);
      return fBin;
    } catch (Exception e) {
      Activator.getDefault().logError(e.getMessage(), e);
      return null;
    }
  }

  /*
   * @see org.eclipse.ui.IActionDelegate#selectionChanged(org.eclipse.jface.action.IAction,
   * org.eclipse.jface.viewers.ISelection)
   */
  @Override
  public void selectionChanged(IAction action, ISelection selection) {
    fBin = null;
    fEndpoint = null;
    fFolder = null;

    if (selection instanceof IStructuredSelection) {
      IStructuredSelection structuredSelection = (IStructuredSelection) selection;
      if (structuredSelection.size() == 1) {
        Object element = structuredSelection.getFirstElement();
        if (element instanceof INewsBin) {
          INewsBin bin = (INewsBin) element;
          /* Only offer the action for news bins that are marked as favorites bin */
          if (bin.getProperty(SyncUtils.GREADER_FAVORITES_BIN) != null) {
            fBin = bin;
            fEndpoint = GReaderFavoritesSync.endpointOf(fBin);
          }
        } else if (element instanceof IFolder) {
          SyncAccountTarget target = SyncAccountTarget.fromSelection(element);
          if (target != null && !target.isFever()) {
            fEndpoint = target.endpoint;
            fFolder = (IFolder) element;
            fBin = GReaderFavoritesSync.findFavoritesBin(fEndpoint);
          }
        }
      }
    }

    action.setEnabled(fEndpoint != null && (fBin != null || fFolder != null));
  }

  /*
   * @see org.eclipse.ui.IActionDelegate#run(org.eclipse.jface.action.IAction)
   */
  @Override
  public void run(org.eclipse.jface.action.IAction action) {
    run();
  }

  /*
   * @see org.eclipse.ui.IObjectActionDelegate#setActivePart(org.eclipse.jface.action.IAction,
   * org.eclipse.jface.viewers.IWorkbenchPart)
   */
  @Override
  public void setActivePart(org.eclipse.jface.action.IAction action, IWorkbenchPart targetPart) {
    fShell = targetPart.getSite().getShell();
    if (fShell == null && PlatformUI.getWorkbench().getActiveWorkbenchWindow() != null)
      fShell = PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
  }
}
