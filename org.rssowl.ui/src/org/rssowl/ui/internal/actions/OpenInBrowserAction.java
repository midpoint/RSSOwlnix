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

import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.IAction;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchPart;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.IWorkbenchWindowActionDelegate;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.browser.IWebBrowser;
import org.eclipse.ui.browser.IWorkbenchBrowserSupport;
import org.rssowl.core.persist.INews;
import org.rssowl.core.util.CoreUtils;
import org.rssowl.core.util.StringUtils;
import org.rssowl.core.util.URIUtils;
import org.rssowl.ui.internal.Activator;
import org.rssowl.ui.internal.OwlUI;
import org.rssowl.ui.internal.editors.browser.EmbeddedWebBrowser;
import org.rssowl.ui.internal.editors.browser.WebBrowserContext;
import org.rssowl.ui.internal.editors.browser.WebBrowserView;
import org.rssowl.ui.internal.util.BrowserUtils;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;

/**
 * @author bpasero
 */
public class OpenInBrowserAction extends Action implements IWorkbenchWindowActionDelegate {

  /** Action ID */
  public static final String ID = "org.rssowl.ui.OpenInBrowserAction"; //$NON-NLS-1$

  private IStructuredSelection fSelection;
  private boolean fSelectionProvided;
  private WebBrowserContext fContext;
  private boolean fForceOpenInBackground;

  /** Default Constructor for Reflection */
  public OpenInBrowserAction() {
    this(StructuredSelection.EMPTY, null);

    /* The workbench will push the real selection later */
    fSelectionProvided = false;
  }

  /**
   * @param selection
   */
  public OpenInBrowserAction(IStructuredSelection selection) {
    this(selection, null);
  }

  /**
   * @param forceOpenInBackground if <code>true</code>, forces to open the
   * browser in the background and <code>false</code> otherwise asking the
   * global preferences.
   */
  public void setForceOpenInBackground(boolean forceOpenInBackground) {
    fForceOpenInBackground = forceOpenInBackground;
  }

  /**
   * @param selection
   * @param context
   */
  public OpenInBrowserAction(IStructuredSelection selection, WebBrowserContext context) {
    fSelection = selection;
    fSelectionProvided = selection != null;
    fContext = context;
    setText(Messages.OpenInBrowserAction_OPEN_IN_BROWSER);
    setId(ID);
    setActionDefinitionId(ID);
  }

  /*
   * @see org.eclipse.ui.IWorkbenchWindowActionDelegate#dispose()
   */
  @Override
  public void dispose() {}

  /*
   * @see org.eclipse.ui.IWorkbenchWindowActionDelegate#init(org.eclipse.ui.IWorkbenchWindow)
   */
  @Override
  public void init(IWorkbenchWindow window) {}

  /*
   * @see org.eclipse.ui.IActionDelegate#run(org.eclipse.jface.action.IAction)
   */
  @Override
  public void run(IAction action) {
    run();
  }

  /*
   * @see org.eclipse.jface.action.Action#run()
   */
  @Override
  public void run() {
    IStructuredSelection selection = getSelection();

    /* Nothing to do without any selection */
    if (selection.isEmpty())
      return;

    String title = Messages.OpenInBrowserAction_LOADING;
    List<?> elements = selection.toList();
    boolean opened = false;
    boolean openFailed = false;
    String unusableLink = null;

    for (Object object : elements) {
      URI link = null;
      String linkStr = null;

      /* News */
      if (object instanceof INews) {
        INews news = (INews) object;
        title = CoreUtils.getHeadline(news, true);
        linkStr = CoreUtils.getLink(news);
      }

      /* URI */
      else if (object instanceof URI)
        link = (URI) object;

      /* String */
      else if (object instanceof String)
        linkStr = (String) object;

      if (link == null && StringUtils.isSet(linkStr)) {
        link = toURI(linkStr);
        if (link == null && unusableLink == null)
          unusableLink = linkStr;
      }

      if (link == null || !link.isAbsolute())
        continue;

      if (openLink(title, link))
        opened = true;
      else
        openFailed = true;
    }

    /* Explain why nothing happened instead of failing silently */
    if (!opened && !openFailed) {
      if (unusableLink != null)
        showMessage(true, NLS.bind(Messages.OpenInBrowserAction_OPEN_FAILED, unusableLink));
      else
        showMessage(false, Messages.OpenInBrowserAction_NO_LINK);
    }
  }

  /*
   * Returns the selection of this action. Legacy popup menu contributions are
   * instantiated by the workbench and receive the selection via
   * selectionChanged(). If that never happened, fall back to the selection of
   * the active part.
   */
  private IStructuredSelection getSelection() {
    if (fSelectionProvided && fSelection != null)
      return fSelection;

    IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
    if (window != null) {
      IWorkbenchPage page = window.getActivePage();
      if (page != null) {
        IWorkbenchPart part = page.getActivePart();
        if (part != null && part.getSite() != null && part.getSite().getSelectionProvider() != null) {
          ISelection selection = part.getSite().getSelectionProvider().getSelection();
          if (selection instanceof IStructuredSelection)
            return (IStructuredSelection) selection;
        }
      }
    }

    return fSelection != null ? fSelection : StructuredSelection.EMPTY;
  }

  /*
   * Creates an absolute URI from the given link. Characters that
   * java.net.URI does not accept (e.g. spaces) are encoded first, since many
   * feeds contain links that are not strictly valid URIs.
   */
  private URI toURI(String linkStr) {
    if (!StringUtils.isSet(linkStr))
      return null;

    URI link = URIUtils.createURI(linkStr);
    if (link != null && link.isAbsolute())
      return link;

    try {
      link = new URI(linkStr.trim());
      if (link.isAbsolute())
        return link;
    } catch (URISyntaxException e) {
      Activator.getDefault().logError(e.getMessage(), e);
    }

    return null;
  }

  private boolean openLink(String title, URI link) {
    IWorkbenchBrowserSupport browserSupport = PlatformUI.getWorkbench().getBrowserSupport();
    try {
      IWebBrowser browser = browserSupport.createBrowser(WebBrowserView.EDITOR_ID);

      /* Our own Web Browser Support is used */
      if (browser instanceof EmbeddedWebBrowser) {
        String href = link.toString();
        WebBrowserContext context = fContext != null ? fContext : WebBrowserContext.createFrom(title);

        if (OwlUI.useExternalBrowser()) {
          BrowserUtils.openLinkExternal(href);
          return true;
        }

        WebBrowserView view = BrowserUtils.openLinkInternal(href, context, fForceOpenInBackground);
        if (view != null)
          return true;

        /* Fall back to the external browser if the internal one is unavailable */
        BrowserUtils.openLinkExternal(href);
        return true;
      }

      /* Any other Web Browser Support */
      browser.openURL(link.toURL());
      return true;
    } catch (PartInitException e) {
      Activator.getDefault().getLog().log(e.getStatus());
      showMessage(true, NLS.bind(Messages.OpenInBrowserAction_OPEN_FAILED, link.toString()));
    } catch (MalformedURLException e) {
      Activator.getDefault().logError(e.getMessage(), e);
      showMessage(true, NLS.bind(Messages.OpenInBrowserAction_OPEN_FAILED, link.toString()));
    } catch (RuntimeException e) {
      Activator.getDefault().logError(e.getMessage(), e);
      showMessage(true, NLS.bind(Messages.OpenInBrowserAction_OPEN_FAILED, link.toString()));
    }

    return false;
  }

  private void showMessage(boolean error, String message) {
    IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
    Shell shell = window != null ? window.getShell() : null;
    if (shell == null || shell.isDisposed())
      return;

    if (error)
      MessageDialog.openError(shell, Messages.OpenInBrowserAction_OPEN_IN_BROWSER, message);
    else
      MessageDialog.openInformation(shell, Messages.OpenInBrowserAction_OPEN_IN_BROWSER, message);
  }

  /*
   * @see org.eclipse.ui.IActionDelegate#selectionChanged(org.eclipse.jface.action.IAction,
   * org.eclipse.jface.viewers.ISelection)
   */
  @Override
  public void selectionChanged(IAction action, ISelection selection) {
    if (selection instanceof IStructuredSelection) {
      fSelection = (IStructuredSelection) selection;
      fSelectionProvided = true;
    }
  }
}
