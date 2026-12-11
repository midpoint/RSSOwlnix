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
 **   This copyright notice MUST APPEAR in all copies of the file!           **
 **                                                                          **
 **   Contributors:                                                          **
 **     RSSOwl Development Team - initial API and implementation             **
 **                                                                          **
 **   This library is free software; you can redistribute it and/or          **
 **   modify it under the terms of the GNU Lesser General Public             **
 **   License as published by the Free Software Foundation; either           **
 **   version 2.1 of the License, or (at your option) any later version.     **
 **                                                                          **
 **   This library is distributed in the hope that it will be useful,        **
 **   but WITHOUT ANY WARRANTY; without even the implied warranty of         **
 **   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU      **
 **   Lesser General Public License for more details.                        **
 **                                                                          **
 **   You should have received a copy of the GNU Lesser General Public       **
 **   License along with this library; if not, write to the                  **
 **   Free Software Foundation, Inc., 59 Temple Place, Suite 330,            **
 **   Boston, MA 02111-1307  USA                                             **
 **                                                                          **
 **********************************************************************  */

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
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PlatformUI;
import org.rssowl.core.Owl;
import org.rssowl.core.persist.INews;
import org.rssowl.core.persist.INewsBin;
import org.rssowl.core.persist.dao.OwlDAO;
import org.rssowl.core.persist.reference.NewsReference;
import org.rssowl.core.util.StringUtils;
import org.rssowl.ui.internal.Activator;
import org.rssowl.ui.internal.Controller;
import org.rssowl.ui.internal.OwlUI;
import org.rssowl.ui.internal.services.GReaderFavoritesSync;

import java.net.URI;
import java.util.Collection;
import java.util.LinkedList;
import java.util.Queue;

/**
 * Toggles whether the selected news is a favorite of its Google Reader API
 * account: the news item is added to or removed from the Favorites bin of the
 * account and the change is synchronized with the server (star / unstar). The
 * action is only enabled for news that belongs to an account with a Favorites
 * bin.
 *
 * @author RSSOwl Development Team
 */
public class ToggleFavoriteAction extends Action {

  /** Action ID */
  public static final String ID = "org.rssowl.ui.ToggleFavoriteAction"; //$NON-NLS-1$

  /* Finds the bin copy of a news by its guid value; copies have a new entity id */
  public static INews findInBin(INewsBin bin, INews news) {
    String guid = guidOf(news);
    if (bin == null || guid == null)
      return null;

    for (INews copy : bin.getNews(INews.State.getVisible())) {
      if (guid.equals(guidOf(copy)))
        return copy;
    }
    return null;
  }

  private static String guidOf(INews news) {
    if (news == null || news.getGuid() == null || !StringUtils.isSet(news.getGuid().getValue()))
      return null;
    return news.getGuid().getValue();
  }

  /* Resolves the first account news of a selection, following news references */
  public static INews resolveNews(IStructuredSelection selection) {
    if (selection == null || selection.isEmpty())
      return null;

    Queue<Object> pending = new LinkedList<>();
    for (Object element : selection.toList())
      pending.add(element);

    while (!pending.isEmpty()) {
      Object element = pending.poll();
      if (element instanceof INews)
        return (INews) element;
      if (element instanceof NewsReference) {
        INews resolved = ((NewsReference) element).resolve();
        if (resolved != null)
          return resolved;
      } else if (element instanceof Collection) {
        pending.addAll((Collection<?>) element);
      } else if (element instanceof org.rssowl.ui.internal.EntityGroup) {
        pending.addAll(((org.rssowl.ui.internal.EntityGroup) element).getEntities());
      }
    }
    return null;
  }

  private final IStructuredSelection fSelection;
  private final Shell fShell;
  private final INews fNews;
  private final URI fEndpoint;
  private final INewsBin fBin;

  /**
   * @param selection the selected news.
   */
  public ToggleFavoriteAction(IStructuredSelection selection) {
    this(selection, null);
  }

  /**
   * @param selection the selected news.
   * @param shell the shell to open dialogs on, may be <code>null</code>.
   */
  public ToggleFavoriteAction(IStructuredSelection selection, Shell shell) {
    fSelection = selection != null ? selection : StructuredSelection.EMPTY;
    fShell = shell;
    fNews = resolveNews(fSelection);
    fEndpoint = fNews != null ? GReaderFavoritesSync.endpointOf(fNews) : null;
    fBin = fEndpoint != null ? GReaderFavoritesSync.findFavoritesBin(fEndpoint) : null;
    setId(ID);
    setActionDefinitionId(ID);
    setImageDescriptor(OwlUI.getImageDescriptor("icons/obj16/gr_starred.gif")); //$NON-NLS-1$
    setEnabled(isEnabledFor(fNews, fBin));
    setChecked(isFavorite());
  }

  /* Only account news with a Favorites bin can be toggled; other news stays local */
  public static boolean isEnabledFor(INews news, INewsBin bin) {
    return news != null && bin != null && guidOf(news) != null;
  }

  /**
   * @return <code>true</code> if the news is currently in the Favorites bin.
   */
  public boolean isFavorite() {
    return findInBin(fBin, fNews) != null;
  }

  /*
   * @see org.eclipse.jface.action.Action#getText()
   */
  @Override
  public String getText() {
    return isFavorite() ? Messages.ToggleFavoriteAction_REMOVE_FROM_FAVORITES : Messages.ToggleFavoriteAction_ADD_TO_FAVORITES;
  }

  /*
   * @see org.eclipse.jface.action.Action#getToolTipText()
   */
  @Override
  public String getToolTipText() {
    return getText();
  }

  /*
   * @see org.eclipse.jface.action.Action#run()
   */
  @Override
  public void run() {
    if (fNews == null || fBin == null)
      return;

    try {
      INews copy = findInBin(fBin, fNews);
      if (copy != null) {
        fBin.removeNews(copy);
        OwlDAO.save(fBin);
        OwlDAO.deleteAll(java.util.Collections.singletonList(copy));
      } else {
        copy = Owl.getModelFactory().createNews(fNews, fBin);
        if (copy.getState() == INews.State.NEW)
          copy.setState(INews.State.UNREAD);
        copy.setFlagged(true);
        OwlDAO.saveAll(java.util.Collections.singletonList(copy));
        OwlDAO.save(fBin);
      }
      Controller.getDefault().getSavedSearchService().forceQuickUpdate();
    } catch (Exception e) {
      Activator.getDefault().logError(e.getMessage(), e);
      showError(e);
      return;
    }

    setChecked(isFavorite());
    firePropertyChange(IAction.TEXT, null, getText());

    /* Push the toggle to the server in the background; the auto-sync listener
     * that also fires on the bin change is suppressed while this runs */
    Job job = new Job(Messages.SyncFavoritesAction_SYNCING) {
      @Override
      protected IStatus run(IProgressMonitor monitor) {
        try {
          GReaderFavoritesSync.synchronize(fBin, monitor);
          return Status.OK_STATUS;
        } catch (Exception e) {
          return Activator.getDefault().createErrorStatus(e.getMessage(), e);
        }
      }
    };
    job.setUser(true);
    job.addJobChangeListener(new JobChangeAdapter() {
      @Override
      public void done(IJobChangeEvent event) {
        IStatus result = event.getResult();
        if (result != null && !result.isOK() && !result.matches(IStatus.CANCEL)) {
          final String message = result.getMessage();
          Display.getDefault().asyncExec(new Runnable() {
            @Override
            public void run() {
              Shell shell = getShell();
              if (shell != null)
                MessageDialog.openError(shell, Messages.SyncFavoritesAction_TITLE, NLS.bind(Messages.SyncFavoritesAction_FAILED, message != null ? message : "")); //$NON-NLS-1$
            }
          });
        }
      }
    });
    job.schedule();
  }

  private void showError(Exception e) {
    Shell shell = getShell();
    if (shell != null)
      MessageDialog.openError(shell, Messages.SyncFavoritesAction_TITLE, NLS.bind(Messages.SyncFavoritesAction_FAILED, e.getMessage() != null ? e.getMessage() : "")); //$NON-NLS-1$
  }

  private Shell getShell() {
    if (fShell != null && !fShell.isDisposed())
      return fShell;

    if (PlatformUI.getWorkbench().getActiveWorkbenchWindow() != null)
      return PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
    return null;
  }
}
