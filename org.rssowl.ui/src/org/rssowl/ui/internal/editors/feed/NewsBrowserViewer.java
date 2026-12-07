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

package org.rssowl.ui.internal.editors.feed;

import org.eclipse.core.commands.ParameterizedCommand;
import org.eclipse.core.runtime.Assert;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.GroupMarker;
import org.eclipse.jface.bindings.Binding;
import org.eclipse.jface.bindings.Scheme;
import org.eclipse.jface.bindings.keys.KeySequence;
import org.eclipse.jface.bindings.keys.KeyStroke;
import org.eclipse.jface.action.IAction;
import org.eclipse.jface.action.IMenuListener;
import org.eclipse.jface.action.IMenuManager;
import org.eclipse.jface.action.MenuManager;
import org.eclipse.jface.action.Separator;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.jface.viewers.ContentViewer;
import org.eclipse.jface.viewers.IBaseLabelProvider;
import org.eclipse.jface.viewers.IContentProvider;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredContentProvider;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.SelectionChangedEvent;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.jface.viewers.ViewerFilter;
import org.eclipse.jface.window.SameShellProvider;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.browser.Browser;
import org.eclipse.swt.browser.BrowserFunction;
import org.eclipse.swt.browser.ProgressEvent;
import org.eclipse.swt.browser.ProgressListener;
import org.eclipse.swt.dnd.Clipboard;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.events.DisposeEvent;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.ui.IWorkbenchActionConstants;
import org.eclipse.ui.IWorkbenchWindowActionDelegate;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.IHandlerService;
import org.eclipse.ui.keys.IBindingService;
import org.eclipse.ui.internal.IObjectActionContributor;
import org.rssowl.core.Owl;
import org.rssowl.core.connection.ConnectionException;
import org.rssowl.core.connection.IProtocolHandler;
import org.rssowl.core.internal.persist.pref.DefaultPreferences;
import org.rssowl.core.persist.ICategory;
import org.rssowl.core.persist.IEntity;
import org.rssowl.core.persist.ILabel;
import org.rssowl.core.persist.IModelFactory;
import org.rssowl.core.persist.INews;
import org.rssowl.core.persist.INewsBin;
import org.rssowl.core.persist.INewsMark;
import org.rssowl.core.persist.IPerson;
import org.rssowl.core.persist.ISearch;
import org.rssowl.core.persist.ISearchCondition;
import org.rssowl.core.persist.ISearchField;
import org.rssowl.core.persist.SearchSpecifier;
import org.rssowl.core.persist.dao.INewsDAO;
import org.rssowl.core.persist.dao.OwlDAO;
import org.rssowl.core.persist.event.NewsEvent;
import org.rssowl.core.persist.pref.IPreferenceScope;
import org.rssowl.core.persist.reference.NewsReference;
import org.rssowl.core.util.CoreUtils;
import org.rssowl.core.util.ITask;
import org.rssowl.core.util.ITask.Priority;
import org.rssowl.core.util.Pair;
import org.rssowl.core.util.StringUtils;
import org.rssowl.core.util.URIUtils;
import org.rssowl.ui.internal.Activator;
import org.rssowl.ui.internal.ApplicationActionBarAdvisor;
import org.rssowl.ui.internal.ApplicationServer;
import org.rssowl.ui.internal.Controller;
import org.rssowl.ui.internal.EntityGroup;
import org.rssowl.ui.internal.EntityGroupItem;
import org.rssowl.ui.internal.ILinkHandler;
import org.rssowl.ui.internal.OwlUI;
import org.rssowl.ui.internal.OwlUI.Layout;
import org.rssowl.ui.internal.actions.AiSummaryAction;
import org.rssowl.ui.internal.actions.AiTranslationAction;
import org.rssowl.ui.internal.actions.ArchiveNewsAction;
import org.rssowl.ui.internal.actions.AutomateFilterAction;
import org.rssowl.ui.internal.actions.CreateFilterAction.PresetAction;
import org.rssowl.ui.internal.actions.MakeNewsStickyAction;
import org.rssowl.ui.internal.actions.MarkAllNewsReadAction;
import org.rssowl.ui.internal.actions.MoveCopyNewsToBinAction;
import org.rssowl.ui.internal.actions.NavigationActionFactory;
import org.rssowl.ui.internal.actions.OpenInExternalBrowserAction;
import org.rssowl.ui.internal.actions.OpenNewsAction;
import org.rssowl.ui.internal.actions.ToggleReadStateAction;
import org.rssowl.ui.internal.dialogs.SearchNewsDialog;
import org.rssowl.ui.internal.editors.feed.NewsBrowserLabelProvider.Dynamic;
import org.rssowl.ui.internal.undo.NewsStateOperation;
import org.rssowl.ui.internal.undo.StickyOperation;
import org.rssowl.ui.internal.ai.AiSummaryFormatter;
import org.rssowl.ui.internal.ai.AiSummaryService;
import org.rssowl.ui.internal.ai.AiTranslationFormatter;
import org.rssowl.ui.internal.ai.AiTranslationService;
import org.rssowl.ui.internal.undo.UndoStack;
import org.rssowl.ui.internal.util.ArticleExtractor;
import org.rssowl.ui.internal.util.HtmlToMarkdown;
import org.rssowl.ui.internal.util.CBrowser;
import org.rssowl.ui.internal.util.JobRunner;
import org.rssowl.ui.internal.util.JobTracker;
import org.rssowl.ui.internal.util.MarkdownRenderer;
import org.rssowl.ui.internal.util.MBrowserEmbedded;
import org.rssowl.ui.internal.util.ModelUtils;
import org.rssowl.ui.internal.util.UIBackgroundJob;
import org.rssowl.ui.internal.util.VideoResolver;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.regex.Pattern;

/**
 * @author bpasero
 */
@MBrowserEmbedded
public class NewsBrowserViewer extends ContentViewer implements ILinkHandler {

  /* ID for Link Handlers */
  static final String MARK_READ_HANDLER_ID = "org.rssowl.ui.MarkRead"; //$NON-NLS-1$
  static final String TOGGLE_READ_HANDLER_ID = "org.rssowl.ui.ToggleRead"; //$NON-NLS-1$
  static final String TOGGLE_STICKY_HANDLER_ID = "org.rssowl.ui.ToggleSticky"; //$NON-NLS-1$
  static final String ARCHIVE_HANDLER_ID = "org.rssowl.ui.Archive"; //$NON-NLS-1$
  static final String DELETE_HANDLER_ID = "org.rssowl.ui.Delete"; //$NON-NLS-1$
  static final String ATTACHMENT_HANDLER_ID = "org.rssowl.ui.DownloadAttachment"; //$NON-NLS-1$
  static final String ATTACHMENTS_MENU_HANDLER_ID = "org.rssowl.ui.AttachmentsMenu"; //$NON-NLS-1$
  static final String LABELS_MENU_HANDLER_ID = "org.rssowl.ui.LabelsMenu"; //$NON-NLS-1$
  static final String EXPAND_NEWS_HANDLER_ID = "org.rssowl.ui.ExpandNews"; //$NON-NLS-1$
  static final String COLLAPSE_NEWS_HANDLER_ID = "org.rssowl.ui.CollapseNews"; //$NON-NLS-1$
  static final String EXPAND_GROUP_HANDLER_ID = "org.rssowl.ui.ExpandGroup"; //$NON-NLS-1$
  static final String COLLAPSE_GROUP_HANDLER_ID = "org.rssowl.ui.CollapseGroup"; //$NON-NLS-1$
  static final String GROUP_MENU_HANDLER_ID = "org.rssowl.ui.GroupMenu"; //$NON-NLS-1$
  static final String NEWS_MENU_HANDLER_ID = "org.rssowl.ui.NewsMenu"; //$NON-NLS-1$
  static final String SHARE_NEWS_MENU_HANDLER_ID = "org.rssowl.ui.ShareNewsMenu"; //$NON-NLS-1$
  static final String NEXT_NEWS_HANDLER_ID = "org.rssowl.ui.NextNews"; //$NON-NLS-1$
  static final String NEXT_UNREAD_NEWS_HANDLER_ID = "org.rssowl.ui.NextUnreadNews"; //$NON-NLS-1$
  static final String PREVIOUS_NEWS_HANDLER_ID = "org.rssowl.ui.PreviousNews"; //$NON-NLS-1$
  static final String PREVIOUS_UNREAD_NEWS_HANDLER_ID = "org.rssowl.ui.PreviousUnreadNews"; //$NON-NLS-1$
  static final String TRANSFORM_HANDLER_ID = "org.rssowl.ui.TransformNews"; //$NON-NLS-1$
  static final String TRANSLATE_HANDLER_ID = "org.rssowl.ui.TranslateNews"; //$NON-NLS-1$
  static final String RELATED_NEWS_MENU_HANDLER_ID = "org.rssowl.ui.RelatedNewsMenu"; //$NON-NLS-1$
  static final String NEXT_PAGE_HANDLER_ID = "org.rssowl.ui.NextPage"; //$NON-NLS-1$
  static final String SCROLL_NEXT_PAGE_HANDLER_ID = "org.rssowl.ui.ScrollNextPage"; //$NON-NLS-1$

  /* Delay in millies before reacting on user interaction */
  private static final int USER_INTERACTION_DELAY = 500;

  /* Unique identifier of the <body> element */
  private static final String BODY_ELEMENT_ID = "owlbody"; //$NON-NLS-1$

  /* Minimum text length of a full-content result before trying local extraction */
  private static final int MIN_TRANSFORMED_TEXT_LENGTH = 1000;

  /* Minimum text length of an article extracted from the original page */
  private static final int MIN_LOCAL_ARTICLE_TEXT_LENGTH = 200;

  /* Maximum size of an article page fetched for local extraction */
  private static final int MAX_ARTICLE_HTML_BYTES = 5 * 1024 * 1024;

  /* Delay to accumulate zoom gestures from the browser */
  private static final int ZOOM_DEBOUNCE_MILLIS = 180;

  /* Matches timestamps that some feeds provide as the only content */
  private static final Pattern DATE_TIME_PATTERN = Pattern.compile(
      "\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}(?:[ T]+\\d{1,2}:\\d{2}(?::\\d{2})?)?" //$NON-NLS-1$
          + "|\\d{4}年\\d{1,2}月\\d{1,2}日(?:\\s*\\d{1,2}:\\d{2}(?::\\d{2})?)?" //$NON-NLS-1$
          + "|\\d{1,2}月\\d{1,2}日(?:\\s*\\d{1,2}:\\d{2}(?::\\d{2})?)?" //$NON-NLS-1$
          + "|\\d{1,2}:\\d{2}(?::\\d{2})?" //$NON-NLS-1$
          + "|\\d{1,2}[-/.]\\d{1,2}"); //$NON-NLS-1$

  private Object fInput;
  private CBrowser fBrowser;
  private IFeedViewSite fSite;
  private boolean fIsEmbedded;
  private Menu fNewsContextMenu;
  private Menu fAttachmentsContextMenu;
  private Menu fLabelsContextMenu;
  private Menu fShareNewsContextMenu;
  private Menu fFindRelatedContextMenu;
  private IStructuredSelection fCurrentSelection = StructuredSelection.EMPTY;
  private final ApplicationServer fServer;
  private final String fId;
  private boolean fBlockRefresh;
  private boolean fMarkReadOnExpand = true;
  private boolean fMarkReadOnScrolling = true;
  private int fPageSize;
  private final IModelFactory fFactory;
  private final IPreferenceScope fPreferences = Owl.getPreferenceService().getGlobalScope();
  private final INewsDAO fNewsDao = OwlDAO.getDAO(INewsDAO.class);
  private final JobTracker fUserInteractionTracker = new JobTracker(USER_INTERACTION_DELAY, false, true, Priority.INTERACTIVE);
  private final Set<Long> fMarkedUnreadByUserCache = Collections.synchronizedSet(new HashSet<Long>());
  private final Set<Long> fAutoTransformedNews = Collections.synchronizedSet(new HashSet<Long>());
  private BrowserFunction fKeyFunction;
  private BrowserFunction fZoomFunction;
  private BrowserFunction fClickFunction;
  private int fPendingZoomSteps;
  private boolean fZoomScheduled;

  /* This viewer's sorter. <code>null</code> means there is no sorter. */
  private ViewerComparator fSorter;

  /* This viewer's filters (element type: <code>ViewerFilter</code>). */
  private List<ViewerFilter> fFilters;
  private NewsFilter fNewsFilter;

  /* A model of what is displayed in the browser */
  private final NewsBrowserViewModel fViewModel;

  /* Special Element that denotes a Paging Latch */
  static final class PageLatch {}

  /* Task to perform some news related actions based on user interaction */
  final class UserInteractionTask implements ITask {
    private final NewsBrowserViewModel fViewModel;
    private final CBrowser fCBrowser;

    public UserInteractionTask(NewsBrowserViewModel model, CBrowser browser) {
      fViewModel = model;
      fCBrowser = browser;
    }

    @Override
    public IStatus run(IProgressMonitor monitor) {

      /* Return early if canceled or disposed */
      if (monitor.isCanceled() || fCBrowser.getControl().isDisposed())
        return Status.OK_STATUS;

      /* Reveal next page as necessary */
      if (fPageSize != 0 && fViewModel.hasHiddenNews()) {
        long lastVisibleNewsId = fViewModel.getLastVisibleNews();
        if (lastVisibleNewsId != -1) {
          StringBuilder js = new StringBuilder();
          if (fCBrowser.isIE()) {
            js.append("var scrollPosY = document.body.scrollTop; "); //$NON-NLS-1$
            js.append("var windowHeight = document.body.clientHeight; "); //$NON-NLS-1$
          } else {
            js.append("var scrollPosY = window.pageYOffset; "); //$NON-NLS-1$
            js.append("var windowHeight = window.innerHeight; "); //$NON-NLS-1$
          }

          js.append("if (scrollPosY > 0) {"); //$NON-NLS-1$
          js.append("  var node = document.getElementById('").append(Dynamic.NEWS.getId(lastVisibleNewsId)).append("'); "); //$NON-NLS-1$//$NON-NLS-2$
          js.append("  if (node) {"); //$NON-NLS-1$
          js.append("    if ((scrollPosY + windowHeight) >= node.offsetTop) {"); //$NON-NLS-1$
          js.append("      window.location.href = '").append(ILinkHandler.HANDLER_PROTOCOL + SCROLL_NEXT_PAGE_HANDLER_ID).append("'; "); //$NON-NLS-1$ //$NON-NLS-2$
          js.append("    }"); //$NON-NLS-1$
          js.append("  }"); //$NON-NLS-1$
          js.append("}"); //$NON-NLS-1$

          if (!monitor.isCanceled() && !fCBrowser.getControl().isDisposed())
            fCBrowser.execute(js.toString(), "UserInteractionTask#0"); //$NON-NLS-1$
        }
      }

      /* Return early if canceled or disposed */
      if (monitor.isCanceled() || fCBrowser.getControl().isDisposed())
        return Status.OK_STATUS;

      /* Mark Seen News as Read if necessary */
      if (fMarkReadOnScrolling && !isGroupingByState()) {//Ignore if grouping by state to avoid refresh
        StringBuilder js = new StringBuilder();
        if (fCBrowser.isIE()) {
          js.append("var scrollPosY = document.body.scrollTop; "); //$NON-NLS-1$
          js.append("var windowHeight = document.body.clientHeight; "); //$NON-NLS-1$
        } else {
          js.append("var scrollPosY = window.pageYOffset; "); //$NON-NLS-1$
          js.append("var windowHeight = window.innerHeight; "); //$NON-NLS-1$
        }

        boolean varDefined = false;
        List<Long> visibleUnreadNews = fViewModel.getVisibleUnreadNews();
        long lastNews = fViewModel.getLastNews();
        js.append("var lastNews = document.getElementById('").append(Dynamic.NEWS.getId(lastNews)).append("'); "); //$NON-NLS-1$//$NON-NLS-2$
        js.append("if (lastNews) {"); //$NON-NLS-1$
        js.append("  var newsIds = ''; "); //$NON-NLS-1$
        js.append("  var lastNewsPosY = lastNews.offsetTop; "); //$NON-NLS-1$
        js.append("  var lastNewsHeight = lastNews.offsetHeight; "); //$NON-NLS-1$
        for (Long id : visibleUnreadNews) {
          if (fMarkedUnreadByUserCache.contains(id))
            continue; //Skip those news explicitly marked as unread by the user

          if (!varDefined) {
            js.append("var "); //$NON-NLS-1$
            varDefined = true;
          }

          /*
           * Conditions under which a news gets marked as read:
           *
           * "divPosY < scrollPosY" : Top Border of News is above top scroll position
           * "lastNewsPosY < scrollPosY + windowHeight" : Last news is visible
           */
          js.append("node = document.getElementById('").append(Dynamic.NEWS.getId(id)).append("'); "); //$NON-NLS-1$//$NON-NLS-2$
          js.append("  if (node) {"); //$NON-NLS-1$
          js.append("    var divPosY = node.offsetTop; "); //$NON-NLS-1$
          js.append("    var divHeight = node.offsetHeight; "); //$NON-NLS-1$
          js.append("    if (divPosY < scrollPosY || (lastNewsPosY > 0 && lastNewsPosY < scrollPosY + windowHeight)) {"); //$NON-NLS-1$
          js.append("      newsIds = newsIds + '").append(id).append(",'; "); //$NON-NLS-1$ //$NON-NLS-2$
          js.append("    }"); //$NON-NLS-1$
          js.append("  }"); //$NON-NLS-1$
        }

        js.append("  if (newsIds.length != 0) { "); //$NON-NLS-1$
        js.append("    window.location.href = '").append(ILinkHandler.HANDLER_PROTOCOL + MARK_READ_HANDLER_ID + "?").append("' + newsIds; "); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        js.append("  } "); //$NON-NLS-1$
        js.append("}"); //$NON-NLS-1$

        if (!monitor.isCanceled() && !fCBrowser.getControl().isDisposed())
          fCBrowser.execute(js.toString(), "UserInteractionTask#1"); //$NON-NLS-1$
      }

      return Status.OK_STATUS;
    }

    @Override
    public String getName() {
      return null;
    }

    @Override
    public Priority getPriority() {
      return Priority.INTERACTIVE;
    }
  }

  /**
   * @param parent the parent {@link Composite} to host this viewer.
   * @param style the style of the {@link Browser} in this viewer.
   */
  public NewsBrowserViewer(Composite parent, int style) {
    this(parent, style, null);
  }

  /**
   * @param parent the parent {@link Composite} to host this viewer.
   * @param style the style of the {@link Browser} in this viewer.
   * @param site the {@link IFeedViewSite} if this viewer is being used from a
   * {@link FeedView} or <code>null</code> otherwise.
   */
  public NewsBrowserViewer(Composite parent, int style, IFeedViewSite site) {
    fBrowser = new CBrowser(parent, style);
    fBrowser.setCanOpenLinksInTabs(true);
    fViewModel = new NewsBrowserViewModel(this);
    fSite = site;
    fIsEmbedded = (fSite != null);
    hookControl(fBrowser.getControl());
    hookNewsContextMenu();
    hookAttachmentsContextMenu();
    hookLabelContextMenu();
    hookShareNewsContextMenu();
    hookFindRelatedContextMenu();
    fId = String.valueOf(hashCode());
    fServer = ApplicationServer.getDefault();
    fServer.register(fId, this);
    fFactory = Owl.getModelFactory();

    /* Register Link Handler */
    fBrowser.addLinkHandler(MARK_READ_HANDLER_ID, this);
    fBrowser.addLinkHandler(TOGGLE_READ_HANDLER_ID, this);
    fBrowser.addLinkHandler(TOGGLE_STICKY_HANDLER_ID, this);
    fBrowser.addLinkHandler(ARCHIVE_HANDLER_ID, this);
    fBrowser.addLinkHandler(DELETE_HANDLER_ID, this);
    fBrowser.addLinkHandler(ATTACHMENT_HANDLER_ID, this);
    fBrowser.addLinkHandler(ATTACHMENTS_MENU_HANDLER_ID, this);
    fBrowser.addLinkHandler(LABELS_MENU_HANDLER_ID, this);
    fBrowser.addLinkHandler(EXPAND_NEWS_HANDLER_ID, this);
    fBrowser.addLinkHandler(COLLAPSE_NEWS_HANDLER_ID, this);
    fBrowser.addLinkHandler(EXPAND_GROUP_HANDLER_ID, this);
    fBrowser.addLinkHandler(COLLAPSE_GROUP_HANDLER_ID, this);
    fBrowser.addLinkHandler(GROUP_MENU_HANDLER_ID, this);
    fBrowser.addLinkHandler(NEWS_MENU_HANDLER_ID, this);
    fBrowser.addLinkHandler(SHARE_NEWS_MENU_HANDLER_ID, this);
    fBrowser.addLinkHandler(NEXT_NEWS_HANDLER_ID, this);
    fBrowser.addLinkHandler(NEXT_UNREAD_NEWS_HANDLER_ID, this);
    fBrowser.addLinkHandler(PREVIOUS_NEWS_HANDLER_ID, this);
    fBrowser.addLinkHandler(PREVIOUS_UNREAD_NEWS_HANDLER_ID, this);
    fBrowser.addLinkHandler(TRANSFORM_HANDLER_ID, this);
    fBrowser.addLinkHandler(TRANSLATE_HANDLER_ID, this);
    fBrowser.addLinkHandler(RELATED_NEWS_MENU_HANDLER_ID, this);
    fBrowser.addLinkHandler(NEXT_PAGE_HANDLER_ID, this);
    fBrowser.addLinkHandler(SCROLL_NEXT_PAGE_HANDLER_ID, this);
    fBrowser.addLinkHandler(AiSummaryFormatter.REFRESH_HANDLER_ID, this);
    fBrowser.addLinkHandler(AiSummaryFormatter.COPY_HANDLER_ID, this);
    fBrowser.addLinkHandler(AiTranslationFormatter.REFRESH_HANDLER_ID, this);
    fBrowser.addLinkHandler(AiTranslationFormatter.COPY_HANDLER_ID, this);

    /* Forward key strokes from the browser to the workbench key bindings */
    try {
      fKeyFunction = new BrowserFunction(fBrowser.getControl(), "rssowlHandleKey") { //$NON-NLS-1$
        @Override
        public Object function(Object[] arguments) {
          return Boolean.valueOf(handleBrowserKey(arguments));
        }
      };
    } catch (RuntimeException e) {
      fKeyFunction = null;
    }

    /* Zoom gestures of the browser are forwarded to the workbench */
    try {
      fZoomFunction = new BrowserFunction(fBrowser.getControl(), "rssowlZoom") { //$NON-NLS-1$
        @Override
        public Object function(Object[] arguments) {
          int steps = 0;
          if (arguments != null && arguments.length > 0 && arguments[0] instanceof Number)
            steps = ((Number) arguments[0]).intValue();

          zoomNewsTextFromBrowser(steps);
          return null;
        }
      };
    } catch (RuntimeException e) {
      fZoomFunction = null;
    }

    /* Report clicks inside the article, WebKit does not forward them as SWT events */
    try {
      fClickFunction = new BrowserFunction(fBrowser.getControl(), "rssowlArticleClicked") { //$NON-NLS-1$
        @Override
        public Object function(Object[] arguments) {
          if (!fBrowser.getControl().isDisposed()) {
            fBrowser.getControl().getDisplay().asyncExec(new Runnable() {
              @Override
              public void run() {
                OwlUI.hideMinimizedBookMarkExplorer();
              }
            });
          }
          return null;
        }
      };
    } catch (RuntimeException e) {
      fClickFunction = null;
    }

    /* Automatically retrieve the full content for a single, empty news page */
    fBrowser.getControl().addProgressListener(new ProgressListener() {
      @Override
      public void changed(ProgressEvent event) {
        installBrowserEnhancements();
      }

      @Override
      public void completed(ProgressEvent event) {
        installBrowserEnhancements();
        if (fInput instanceof INews && !fBrowser.getControl().isDisposed()) {
          String inputUrl = fServer.toUrl(fId, fInput);
          if (inputUrl.equals(fBrowser.getControl().getUrl()))
            autoTransformNewsIfNecessary((INews) fInput);
        }
      }
    });

    /* React on User Interaction (Mouse Scrolling, Mouse Down, Key Pressed) */
    Listener listener = new Listener() {
      @Override
      public void handleEvent(Event event) {
        if (event.type == SWT.MouseDown && event.button == 1)
          OwlUI.hideMinimizedBookMarkExplorer();
        onUserInteraction();
      }
    };
    fBrowser.getControl().addListener(SWT.MouseWheel, listener);
    fBrowser.getControl().addListener(SWT.MouseDown, listener);
    fBrowser.getControl().addListener(SWT.KeyDown, listener);

    installBrowserEnhancements();
  }

  private void onUserInteraction() {

    /* Return if feature not necessary at all */
    if (!fIsEmbedded || (!fMarkReadOnScrolling && fPageSize == 0))
      return;

    /* Return if disposed or already running */
    if (fBrowser.getControl().isDisposed() || fUserInteractionTracker.isRunning())
      return;

    /* Tell the tracker about user interaction*/
    fUserInteractionTracker.run(new UserInteractionTask(fViewModel, fBrowser));
  }

  private void installBrowserEnhancements() {
    if (fBrowser.getControl().isDisposed())
      return;

    StringBuilder js = new StringBuilder();
    js.append("if (!window.__rssowlEnhanced) {"); //$NON-NLS-1$
    js.append("window.__rssowlEnhanced = true;"); //$NON-NLS-1$
    js.append("window.rssowlFixImages = function() {"); //$NON-NLS-1$
    js.append("  var imgs = document.getElementsByTagName('img');"); //$NON-NLS-1$
    js.append("  for (var i = 0; i < imgs.length; i++) {"); //$NON-NLS-1$
    js.append("    var img = imgs[i];"); //$NON-NLS-1$
    js.append("    if (img.getAttribute('data-rssowl-proxy') === '1') continue;"); //$NON-NLS-1$
    js.append("    var lazySrc = img.getAttribute('data-src') || img.getAttribute('data-original');"); //$NON-NLS-1$
    js.append("    if (lazySrc) {"); //$NON-NLS-1$
    js.append("      lazySrc = lazySrc.replace(/\\\\/g, '/');"); //$NON-NLS-1$
    js.append("      if (lazySrc.indexOf('//') === 0) lazySrc = window.location.protocol + lazySrc;"); //$NON-NLS-1$
    js.append("      img.src = lazySrc;"); //$NON-NLS-1$
    js.append("    }"); //$NON-NLS-1$
    js.append("    var src = img.src || '';"); //$NON-NLS-1$
    js.append("    if (!src || /^data:/i.test(src) || src.indexOf('imageProxy=') >= 0) continue;"); //$NON-NLS-1$
    js.append("    img.setAttribute('data-rssowl-proxy', '1');"); //$NON-NLS-1$
    js.append("    img.setAttribute('data-rssowl-original', src);"); //$NON-NLS-1$
    js.append("    if (/mmbiz\\.qpic\\.cn|mmvideo\\.qpic\\.cn/i.test(src)) {"); //$NON-NLS-1$
    js.append("      var origin = window.location.protocol + '//' + window.location.host;"); //$NON-NLS-1$
    js.append("      img.src = origin + '/?imageProxy=' + encodeURIComponent(src) + '&referer=';"); //$NON-NLS-1$
    js.append("      continue;"); //$NON-NLS-1$
    js.append("    }"); //$NON-NLS-1$
    js.append("    img.onerror = function() {"); //$NON-NLS-1$
    js.append("      var original = this.getAttribute('data-rssowl-original') || '';"); //$NON-NLS-1$
    js.append("      if (!original) return;"); //$NON-NLS-1$
    js.append("      var tried = this.getAttribute('data-rssowl-proxy-tried') || '';"); //$NON-NLS-1$
    js.append("      if (/googleusercontent\\.com|blogspot\\.com/i.test(original) && tried.indexOf('weserv') < 0) {"); //$NON-NLS-1$
    js.append("        this.setAttribute('data-rssowl-proxy-tried', tried + 'weserv');"); //$NON-NLS-1$
    js.append("        this.src = 'https://images.weserv.nl/?url=' + encodeURIComponent(original);"); //$NON-NLS-1$
    js.append("        return;"); //$NON-NLS-1$
    js.append("      }"); //$NON-NLS-1$
    js.append("      if (tried.indexOf('local') < 0) {"); //$NON-NLS-1$
    js.append("        this.setAttribute('data-rssowl-proxy-tried', tried + 'local');"); //$NON-NLS-1$
    js.append("        var referer = document.baseURI || window.location.href;"); //$NON-NLS-1$
    js.append("        var origin = window.location.protocol + '//' + window.location.host;"); //$NON-NLS-1$
    js.append("        this.src = origin + '/?imageProxy=' + encodeURIComponent(original) + '&referer=' + encodeURIComponent(referer);"); //$NON-NLS-1$
    js.append("      }"); //$NON-NLS-1$
    js.append("    };"); //$NON-NLS-1$
    js.append("    if (img.complete && img.naturalWidth === 0) img.onerror();"); //$NON-NLS-1$
    js.append("  }"); //$NON-NLS-1$
    js.append("};"); //$NON-NLS-1$
    js.append("document.addEventListener('keydown', function(e) {"); //$NON-NLS-1$
    js.append("  try {"); //$NON-NLS-1$
    js.append("    if (!e || e.isComposing || e.key === 'Process' || e.key === 'Dead' || e.key === 'Unidentified') return;"); //$NON-NLS-1$
    js.append("    if (e.key === 'Control' || e.key === 'Shift' || e.key === 'Alt' || e.key === 'Meta' || e.key === 'OS') return;"); //$NON-NLS-1$
    js.append("    var t = e.target;"); //$NON-NLS-1$
    js.append("    if (t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.tagName === 'SELECT' || t.isContentEditable)) return;"); //$NON-NLS-1$
    js.append("    if (e.ctrlKey && e.altKey) return;"); //$NON-NLS-1$
    js.append("    if (typeof window.rssowlHandleKey === 'function' && window.rssowlHandleKey(e.key, e.ctrlKey || false, e.altKey || false, e.shiftKey || false, e.metaKey || false)) {"); //$NON-NLS-1$
    js.append("      e.preventDefault();"); //$NON-NLS-1$
    js.append("      e.stopPropagation();"); //$NON-NLS-1$
    js.append("    }"); //$NON-NLS-1$
    js.append("  } catch (err) {}"); //$NON-NLS-1$
    js.append("}, true);"); //$NON-NLS-1$
    js.append("window.rssowlShowImage = function(src) {"); //$NON-NLS-1$
    js.append("  var old = document.getElementById('rssowlImageOverlay');"); //$NON-NLS-1$
    js.append("  if (old && old.parentNode) old.parentNode.removeChild(old);"); //$NON-NLS-1$
    js.append("  var overlay = document.createElement('div');"); //$NON-NLS-1$
    js.append("  overlay.id = 'rssowlImageOverlay';"); //$NON-NLS-1$
    js.append("  overlay.style.cssText = 'position:fixed;left:0;top:0;right:0;bottom:0;z-index:2147483647;background:rgba(0,0,0,0.85);display:flex;align-items:center;justify-content:center;cursor:zoom-out;';"); //$NON-NLS-1$
    js.append("  var big = document.createElement('img');"); //$NON-NLS-1$
    js.append("  big.src = src;"); //$NON-NLS-1$
    js.append("  big.style.cssText = 'max-width:96%;max-height:96%;width:auto;height:auto;background:#fff;box-shadow:0 0 24px rgba(0,0,0,0.6);';"); //$NON-NLS-1$
    js.append("  overlay.appendChild(big);"); //$NON-NLS-1$
    js.append("  var closeOverlay = function() {"); //$NON-NLS-1$
    js.append("    if (overlay.parentNode) overlay.parentNode.removeChild(overlay);"); //$NON-NLS-1$
    js.append("    document.removeEventListener('keydown', onKeyDown, true);"); //$NON-NLS-1$
    js.append("  };"); //$NON-NLS-1$
    js.append("  var onKeyDown = function(ev) {"); //$NON-NLS-1$
    js.append("    if (ev.key === 'Escape' || ev.keyCode === 27) {"); //$NON-NLS-1$
    js.append("      closeOverlay();"); //$NON-NLS-1$
    js.append("      ev.preventDefault();"); //$NON-NLS-1$
    js.append("      if (ev.stopImmediatePropagation) ev.stopImmediatePropagation(); else ev.stopPropagation();"); //$NON-NLS-1$
    js.append("    }"); //$NON-NLS-1$
    js.append("  };"); //$NON-NLS-1$
    js.append("  overlay.addEventListener('click', closeOverlay);"); //$NON-NLS-1$
    js.append("  document.addEventListener('keydown', onKeyDown, true);"); //$NON-NLS-1$
    js.append("  document.body.appendChild(overlay);"); //$NON-NLS-1$
    js.append("};"); //$NON-NLS-1$
    js.append("document.addEventListener('click', function(e) {"); //$NON-NLS-1$
    js.append("  try {"); //$NON-NLS-1$
    js.append("    if (!e || e.defaultPrevented || (typeof e.button === 'number' && e.button !== 0) || e.ctrlKey || e.metaKey || e.shiftKey || e.altKey) return;"); //$NON-NLS-1$
    js.append("    var img = e.target;"); //$NON-NLS-1$
    js.append("    if (!img || img.tagName !== 'IMG') return;"); //$NON-NLS-1$
    js.append("    var node = img;"); //$NON-NLS-1$
    js.append("    var inContent = false;"); //$NON-NLS-1$
    js.append("    while (node && node !== document.body) {"); //$NON-NLS-1$
    js.append("      if (node.tagName === 'A') {"); //$NON-NLS-1$
    js.append("        var href = node.getAttribute('href') || '';"); //$NON-NLS-1$
    js.append("        if (href.indexOf('rssowl:') === 0) return;"); //$NON-NLS-1$
    js.append("      }"); //$NON-NLS-1$
    js.append("      if (node.nodeType === 1 && node.classList && node.classList.contains('content')) {"); //$NON-NLS-1$
    js.append("        inContent = true;"); //$NON-NLS-1$
    js.append("        break;"); //$NON-NLS-1$
    js.append("      }"); //$NON-NLS-1$
    js.append("      node = node.parentNode;"); //$NON-NLS-1$
    js.append("    }"); //$NON-NLS-1$
    js.append("    if (!inContent) return;"); //$NON-NLS-1$
    js.append("    var src = img.currentSrc || img.src || '';"); //$NON-NLS-1$
    js.append("    if (!src || /^data:/i.test(src)) return;"); //$NON-NLS-1$
    js.append("    e.preventDefault();"); //$NON-NLS-1$
    js.append("    if (e.stopImmediatePropagation) e.stopImmediatePropagation(); else e.stopPropagation();"); //$NON-NLS-1$
    js.append("    window.rssowlShowImage(src);"); //$NON-NLS-1$
    js.append("  } catch (err) {}"); //$NON-NLS-1$
    js.append("}, true);"); //$NON-NLS-1$
    js.append("document.addEventListener('mousedown', function(e) {"); //$NON-NLS-1$
    js.append("  try {"); //$NON-NLS-1$
    js.append("    if (!e || (typeof e.button === 'number' && e.button !== 0)) return;"); //$NON-NLS-1$
    js.append("    if (typeof window.rssowlArticleClicked === 'function') window.rssowlArticleClicked();"); //$NON-NLS-1$
    js.append("  } catch (err) {}"); //$NON-NLS-1$
    js.append("}, true);"); //$NON-NLS-1$
    js.append("document.addEventListener('wheel', function(e) {"); //$NON-NLS-1$
    js.append("  try {"); //$NON-NLS-1$
    js.append("    if (!e || !e.ctrlKey || e.metaKey || e.altKey || e.shiftKey || !e.deltaY) return;"); //$NON-NLS-1$
    js.append("    if (document.getElementById('rssowlImageOverlay')) return;"); //$NON-NLS-1$
    js.append("    e.preventDefault();"); //$NON-NLS-1$
    js.append("    e.stopPropagation();"); //$NON-NLS-1$
    js.append("    if (typeof window.rssowlZoom === 'function') window.rssowlZoom(e.deltaY > 0 ? -1 : 1);"); //$NON-NLS-1$
    js.append("  } catch (err) {}"); //$NON-NLS-1$
    js.append("}, { passive: false });"); //$NON-NLS-1$
    js.append("}"); //$NON-NLS-1$
    js.append("if (window.rssowlFixImages) window.rssowlFixImages();"); //$NON-NLS-1$
    fBrowser.execute(js.toString(), "installBrowserEnhancements"); //$NON-NLS-1$
  }

  private void zoomNewsTextFromBrowser(int steps) {
    if (steps == 0 || fBrowser.getControl().isDisposed())
      return;

    fPendingZoomSteps += steps;
    if (fZoomScheduled)
      return;

    fZoomScheduled = true;
    fBrowser.getControl().getDisplay().timerExec(ZOOM_DEBOUNCE_MILLIS, new Runnable() {
      @Override
      public void run() {
        fZoomScheduled = false;
        int pendingSteps = fPendingZoomSteps;
        fPendingZoomSteps = 0;
        if (pendingSteps != 0 && !fBrowser.getControl().isDisposed())
          OwlUI.zoomNewsTextBy(pendingSteps);
      }
    });
  }

  private boolean handleBrowserKey(Object[] arguments) {
    if (arguments == null || arguments.length < 5 || fBrowser.getControl().isDisposed())
      return false;

    boolean ctrl = isTrue(arguments[1]);
    boolean alt = isTrue(arguments[2]);
    boolean shift = isTrue(arguments[3]);
    boolean meta = isTrue(arguments[4]);
    if (ctrl && alt)
      return false;

    String key = arguments[0] != null ? arguments[0].toString() : ""; //$NON-NLS-1$
    int keyCode = toKeyCode(key);
    if (keyCode == 0)
      return false;

    int stateMask = 0;
    if (ctrl)
      stateMask |= SWT.CTRL;
    if (alt)
      stateMask |= SWT.ALT;
    if (shift)
      stateMask |= SWT.SHIFT;
    if (meta)
      stateMask |= SWT.COMMAND;

    IBindingService bindingService = getBindingService();
    if (bindingService == null)
      return false;

    Binding binding = findBinding(bindingService, createKeySequence(stateMask, keyCode));
    if (binding == null && shift && isShiftedPunctuation(keyCode))
      binding = findBinding(bindingService, createKeySequence(stateMask & ~SWT.SHIFT, keyCode));
    if (binding == null)
      return false;

    ParameterizedCommand command = binding.getParameterizedCommand();
    if (command == null)
      return false;

    try {
      IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
      if (handlerService != null) {
        handlerService.executeCommand(command, null);
        return true;
      }
    } catch (Exception e) {
      // Ignore commands that are not enabled in the current context
    }

    return false;
  }

  private Binding findBinding(IBindingService bindingService, KeySequence sequence) {
    if (sequence == null)
      return null;

    Binding perfectMatch = bindingService.getPerfectMatch(sequence);
    if (perfectMatch != null)
      return perfectMatch;

    Scheme activeScheme = bindingService.getActiveScheme();
    String schemeId = activeScheme != null ? activeScheme.getId() : null;
    for (Binding binding : bindingService.getBindings()) {
      if (sequence.equals(binding.getTriggerSequence()) && (schemeId == null || schemeId.equals(binding.getSchemeId())))
        return binding;
    }

    return null;
  }

  private KeySequence createKeySequence(int stateMask, int keyCode) {
    try {
      return KeySequence.getInstance(KeyStroke.getInstance(stateMask, keyCode));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private IBindingService getBindingService() {
    if (PlatformUI.getWorkbench() == null)
      return null;

    return PlatformUI.getWorkbench().getService(IBindingService.class);
  }

  private int toKeyCode(String key) {
    if ("ArrowLeft".equals(key) || "Left".equals(key)) //$NON-NLS-1$ //$NON-NLS-2$
      return SWT.ARROW_LEFT;
    if ("ArrowRight".equals(key) || "Right".equals(key)) //$NON-NLS-1$ //$NON-NLS-2$
      return SWT.ARROW_RIGHT;
    if ("ArrowUp".equals(key) || "Up".equals(key)) //$NON-NLS-1$ //$NON-NLS-2$
      return SWT.ARROW_UP;
    if ("ArrowDown".equals(key) || "Down".equals(key)) //$NON-NLS-1$ //$NON-NLS-2$
      return SWT.ARROW_DOWN;
    if ("Enter".equals(key)) //$NON-NLS-1$
      return SWT.CR;
    if ("Escape".equals(key) || "Esc".equals(key)) //$NON-NLS-1$ //$NON-NLS-2$
      return SWT.ESC;
    if ("Tab".equals(key)) //$NON-NLS-1$
      return SWT.TAB;
    if ("Backspace".equals(key)) //$NON-NLS-1$
      return SWT.BS;
    if ("Delete".equals(key) || "Del".equals(key)) //$NON-NLS-1$ //$NON-NLS-2$
      return SWT.DEL;
    if (" ".equals(key) || "Spacebar".equals(key)) //$NON-NLS-1$ //$NON-NLS-2$
      return SWT.SPACE;
    if ("Home".equals(key)) //$NON-NLS-1$
      return SWT.HOME;
    if ("End".equals(key)) //$NON-NLS-1$
      return SWT.END;
    if ("PageUp".equals(key)) //$NON-NLS-1$
      return SWT.PAGE_UP;
    if ("PageDown".equals(key)) //$NON-NLS-1$
      return SWT.PAGE_DOWN;
    if ("Insert".equals(key)) //$NON-NLS-1$
      return SWT.INSERT;

    if (key.length() > 1 && key.charAt(0) == 'F') {
      try {
        int number = Integer.parseInt(key.substring(1));
        if (number >= 1 && number <= 12)
          return SWT.F1 + number - 1;
      } catch (NumberFormatException e) {
        // Not a function key
      }
    }

    if (key.length() == 1) {
      char character = key.charAt(0);
      if (character >= 32 && character < 127)
        return Character.toUpperCase(character);
    }

    return 0;
  }

  private boolean isShiftedPunctuation(int keyCode) {
    return keyCode > 32 && keyCode < 127 && !Character.isLetterOrDigit((char) keyCode);
  }

  private boolean isTrue(Object value) {
    return Boolean.TRUE.equals(value) || "true".equals(String.valueOf(value)); //$NON-NLS-1$
  }

  private void hookNewsContextMenu() {
    MenuManager manager = new MenuManager();
    manager.setRemoveAllWhenShown(true);
    manager.addMenuListener(new IMenuListener() {
      @Override
      @SuppressWarnings("restriction")
      public void menuAboutToShow(IMenuManager manager) {

        /* Open */
        {
          boolean useSeparator = true;

          /* Open in FeedView */
          if (!fIsEmbedded) {
            manager.add(new Separator("internalopen")); //$NON-NLS-1$
            if (!fCurrentSelection.isEmpty()) {
              manager.appendToGroup("internalopen", new OpenNewsAction(fCurrentSelection, fBrowser.getControl().getShell())); //$NON-NLS-1$
              useSeparator = false;
            }
          }

          manager.add(useSeparator ? new Separator("open") : new GroupMarker("open")); //$NON-NLS-1$ //$NON-NLS-2$

          /* Show only when internal browser is used */
          if (!fCurrentSelection.isEmpty() && !OwlUI.useExternalBrowser())
            manager.add(new OpenInExternalBrowserAction(fCurrentSelection));
        }

        /* AI Summary / Translate */
        if (!fCurrentSelection.isEmpty() && !ModelUtils.isEntityGroupSelected(fCurrentSelection)) {
          manager.add(new Separator("ai")); //$NON-NLS-1$
          manager.add(new AiSummaryAction(fCurrentSelection, fBrowser.getControl().getShell(), NewsBrowserViewer.this));
          manager.add(new AiTranslationAction(fCurrentSelection, fBrowser.getControl().getShell(), NewsBrowserViewer.this));
        }

        /* Attachments */
        {
          ApplicationActionBarAdvisor.fillAttachmentsMenu(manager, fCurrentSelection, new SameShellProvider(fBrowser.getControl().getShell()), false);
        }

        /* Mark / Label */
        {
          manager.add(new Separator("mark")); //$NON-NLS-1$

          /* Mark */
          MenuManager markMenu = new MenuManager(Messages.NewsBrowserViewer_MARK, "mark"); //$NON-NLS-1$
          manager.add(markMenu);

          /* Mark as Read */
          IAction action = new ToggleReadStateAction(fCurrentSelection);
          action.setEnabled(!fCurrentSelection.isEmpty());
          markMenu.add(action);

          /* Mark All Read */
          action = new MarkAllNewsReadAction();
          markMenu.add(action);

          /* Sticky */
          markMenu.add(new Separator());
          action = new MakeNewsStickyAction(fCurrentSelection);
          action.setEnabled(!fCurrentSelection.isEmpty());
          markMenu.add(action);

          /* Label */
          ApplicationActionBarAdvisor.fillLabelMenu(manager, fCurrentSelection, new SameShellProvider(fBrowser.getControl().getShell()), false);
        }

        /* Move To / Copy To */
        if (!fCurrentSelection.isEmpty()) {
          manager.add(new Separator("movecopy")); //$NON-NLS-1$

          /* Load all news bins and sort by name */
          List<INewsBin> newsbins = new ArrayList<>(OwlDAO.loadAll(INewsBin.class));

          Comparator<INewsBin> comparator = new Comparator<INewsBin>() {
            @Override
            public int compare(INewsBin o1, INewsBin o2) {
              return o1.getName().compareTo(o2.getName());
            };
          };

          Collections.sort(newsbins, comparator);

          /* Move To */
          MenuManager moveMenu = new MenuManager(Messages.NewsBrowserViewer_MOVE_TO, "moveto"); //$NON-NLS-1$
          manager.add(moveMenu);

          for (INewsBin bin : newsbins) {
            if (contained(bin, fCurrentSelection))
              continue;

            moveMenu.add(new MoveCopyNewsToBinAction(fCurrentSelection, bin, true));
          }

          moveMenu.add(new MoveCopyNewsToBinAction(fCurrentSelection, null, true));
          moveMenu.add(new Separator());
          moveMenu.add(new AutomateFilterAction(PresetAction.MOVE, fCurrentSelection));

          /* Copy To */
          MenuManager copyMenu = new MenuManager(Messages.NewsBrowserViewer_COPY_TO, "copyto"); //$NON-NLS-1$
          manager.add(copyMenu);

          for (INewsBin bin : newsbins) {
            if (contained(bin, fCurrentSelection))
              continue;

            copyMenu.add(new MoveCopyNewsToBinAction(fCurrentSelection, bin, false));
          }

          copyMenu.add(new MoveCopyNewsToBinAction(fCurrentSelection, null, false));
          copyMenu.add(new Separator());
          copyMenu.add(new AutomateFilterAction(PresetAction.COPY, fCurrentSelection));

          /* Archive */
          manager.add(new ArchiveNewsAction(fCurrentSelection));
        }

        /* Share */
        boolean entityGroupSelected = ModelUtils.isEntityGroupSelected(fCurrentSelection);
        if (!entityGroupSelected)
          ApplicationActionBarAdvisor.fillShareMenu(manager, fCurrentSelection, new SameShellProvider(fBrowser.getControl().getShell()), false);

        manager.add(new Separator("filter")); //$NON-NLS-1$
        manager.add(new Separator("copy")); //$NON-NLS-1$
        manager.add(new GroupMarker("edit")); //$NON-NLS-1$

        /* Collapse All */
        if (entityGroupSelected) {
          manager.add(new Separator());
          ImageDescriptor icon = OwlUI.getImageDescriptor("icons/etool16/collapseall.gif"); //$NON-NLS-1$
          manager.add(new Action(Messages.NewsBrowserViewer_COLLAPSE_GROUPS, icon) {
            @Override
            public void run() {
              Set<Entry<Long, List<Long>>> groups = fViewModel.getGroups().entrySet();
              for (Entry<Long, List<Long>> group : groups) {
                Long groupId = group.getKey();
                if (fViewModel.isGroupVisible(groupId)) {
                  List<Long> newsIds = group.getValue();
                  if (newsIds != null && !newsIds.isEmpty())
                    setGroupExpanded(groupId, newsIds, false);
                }
              }
            };
          });
        }

        manager.add(new Separator(IWorkbenchActionConstants.MB_ADDITIONS));

        /* Fill Contributions if Context Menu not registered */
        if (fSite == null)
          org.eclipse.ui.internal.ObjectActionContributorManager.getManager().contributeObjectActions(null, manager, NewsBrowserViewer.this, new HashSet<IObjectActionContributor>(0));
      }
    });

    /* Create and Register with Workbench */
    fNewsContextMenu = manager.createContextMenu(fBrowser.getControl().getShell());

    /* Register with Part Site if possible */
    if (fSite != null)
      fSite.getEditorSite().registerContextMenu(manager, this);
  }

  private void hookAttachmentsContextMenu() {
    MenuManager manager = new MenuManager();
    manager.setRemoveAllWhenShown(true);
    manager.addMenuListener(new IMenuListener() {
      @Override
      public void menuAboutToShow(IMenuManager manager) {
        ApplicationActionBarAdvisor.fillAttachmentsMenu(manager, fCurrentSelection, new SameShellProvider(fBrowser.getControl().getShell()), true);
      }
    });

    /* Create  */
    fAttachmentsContextMenu = manager.createContextMenu(fBrowser.getControl().getShell());
  }

  private void hookLabelContextMenu() {
    MenuManager manager = new MenuManager();
    manager.setRemoveAllWhenShown(true);
    manager.addMenuListener(new IMenuListener() {
      @Override
      public void menuAboutToShow(IMenuManager manager) {
        ApplicationActionBarAdvisor.fillLabelMenu(manager, fCurrentSelection, new SameShellProvider(fBrowser.getControl().getShell()), true);
      }
    });

    /* Create  */
    fLabelsContextMenu = manager.createContextMenu(fBrowser.getControl().getShell());
  }

  private void hookShareNewsContextMenu() {
    MenuManager manager = new MenuManager();
    manager.setRemoveAllWhenShown(true);
    manager.addMenuListener(new IMenuListener() {
      @Override
      public void menuAboutToShow(IMenuManager manager) {
        ApplicationActionBarAdvisor.fillShareMenu(manager, fCurrentSelection, new SameShellProvider(fBrowser.getControl().getShell()), true);
      }
    });

    /* Create  */
    fShareNewsContextMenu = manager.createContextMenu(fBrowser.getControl().getShell());
  }

  private void hookFindRelatedContextMenu() {
    MenuManager manager = new MenuManager();
    manager.setRemoveAllWhenShown(true);
    manager.addMenuListener(new IMenuListener() {
      @Override
      public void menuAboutToShow(IMenuManager manager) {
        if (fCurrentSelection.size() == 1) {
          Object element = fCurrentSelection.getFirstElement();
          if (element instanceof INews) {
            final INews news = (INews) element;
            final String entity = INews.class.getName();

            /* Find Related by Title */
            manager.add(new Action(Messages.NewsBrowserViewer_SIMILAR_CONTENT) {
              @Override
              public void run() {
                List<ISearchCondition> conditions = new ArrayList<>(1);
                String headline = CoreUtils.getHeadline(news, false);

                ISearchField field = fFactory.createSearchField(IEntity.ALL_FIELDS, entity);
                ISearchCondition condition = fFactory.createSearchCondition(field, SearchSpecifier.CONTAINS, headline);
                conditions.add(condition);

                doSearch(conditions, true);
              };
            });

            /* Find Related by Author */
            if (news.getAuthor() != null) {
              IPerson person = news.getAuthor();
              String name = person.getName();
              String email = (person.getEmail() != null) ? person.getEmail().toASCIIString() : null;

              final String author = StringUtils.isSet(name) ? name : email;
              if (StringUtils.isSet(author)) {
                manager.add(new Separator());
                manager.add(new Action(NLS.bind(Messages.NewsBrowserViewer_AUTHORED_BY, escapeForMenu(author))) {
                  @Override
                  public void run() {
                    List<ISearchCondition> conditions = new ArrayList<>(1);

                    ISearchField field = fFactory.createSearchField(INews.AUTHOR, entity);
                    ISearchCondition condition = fFactory.createSearchCondition(field, SearchSpecifier.CONTAINS_ALL, author);
                    conditions.add(condition);

                    doSearch(conditions, false);
                  };
                });
              }
            }

            /* Find Related by Category */
            if (!news.getCategories().isEmpty()) {

              /* Directly show for one category */
              if (news.getCategories().size() == 1) {
                final String name = news.getCategories().get(0).getName();
                if (StringUtils.isSet(name)) {
                  manager.add(new Action(NLS.bind(Messages.NewsBrowserViewer_CATEGORIZED_N, escapeForMenu(name))) {
                    @Override
                    public void run() {
                      List<ISearchCondition> conditions = new ArrayList<>(1);

                      ISearchField field = fFactory.createSearchField(INews.CATEGORIES, entity);
                      ISearchCondition condition = fFactory.createSearchCondition(field, SearchSpecifier.IS, name);
                      conditions.add(condition);

                      doSearch(conditions, false);
                    };
                  });
                }
              }

              /* Use a Sub Menu for many categories */
              else {
                MenuManager categoriesMenu = new MenuManager(Messages.NewsBrowserViewer_BY_CATEGORY);
                for (ICategory category : news.getCategories()) {
                  final String name = category.getName();
                  if (StringUtils.isSet(name)) {
                    categoriesMenu.add(new Action(escapeForMenu(name)) {
                      @Override
                      public void run() {
                        List<ISearchCondition> conditions = new ArrayList<>(1);

                        ISearchField field = fFactory.createSearchField(INews.CATEGORIES, entity);
                        ISearchCondition condition = fFactory.createSearchCondition(field, SearchSpecifier.IS, name);
                        conditions.add(condition);

                        doSearch(conditions, false);
                      };
                    });
                  }
                }
                manager.add(categoriesMenu);
              }
            }

            /* Find Related by Labels */
            if (!news.getLabels().isEmpty()) {
              manager.add(new Separator());
              for (final ILabel label : news.getLabels()) {
                manager.add(new Action(NLS.bind(Messages.NewsBrowserViewer_LABELED_N, escapeForMenu(label.getName()))) {
                  @Override
                  public void run() {
                    List<ISearchCondition> conditions = new ArrayList<>(1);

                    ISearchField field = fFactory.createSearchField(INews.LABEL, entity);
                    ISearchCondition condition = fFactory.createSearchCondition(field, SearchSpecifier.IS, label.getName());
                    conditions.add(condition);

                    doSearch(conditions, false);
                  };
                });
              }
            }
          }
        }
      }
    });

    /* Create  */
    fFindRelatedContextMenu = manager.createContextMenu(fBrowser.getControl().getShell());
  }

  private String escapeForMenu(String str) {
    return StringUtils.replaceAll(str, "&", "&&"); //$NON-NLS-1$ //$NON-NLS-2$
  }

  private void doSearch(final List<ISearchCondition> conditions, final boolean useLowScoreFilter) {
    if (conditions.size() >= 1 && !fBrowser.getControl().isDisposed()) {

      /* See Bug 747 - run asynced */
      delayInUI(new Runnable() {
        @Override
        public void run() {
          SearchNewsDialog dialog = new SearchNewsDialog(fBrowser.getControl().getShell(), conditions, true, true);
          dialog.setUseLowScoreFilter(useLowScoreFilter);
          dialog.open();
        }
      });
    }
  }

  private boolean contained(INewsBin bin, IStructuredSelection selection) {
    if (selection == null || selection.isEmpty())
      return false;

    Object element = selection.getFirstElement();
    if (element instanceof INews) {
      INews news = (INews) element;
      return news.getParentId() == bin.getId();
    }

    return false;
  }

  void setBlockRefresh(boolean block) {
    fBlockRefresh = block;
  }

  /*
   * @see org.rssowl.ui.internal.ILinkHandler#handle(java.lang.String, java.net.URI)
   */
  @Override
  public void handle(final String id, URI link) {

    /* Extract Query Part and Decode */
    String query = link.getQuery();
    boolean queryProvided = StringUtils.isSet(query);
    if (queryProvided) {
      query = URIUtils.urlDecode(query).trim();
      queryProvided = StringUtils.isSet(query);
    }

    /* Mark Read */
    if (queryProvided && MARK_READ_HANDLER_ID.equals(id)) {
      final List<INews> news = getNewsList(query);
      Runnable runnable = new Runnable() {
        @Override
        public void run() {
          INews.State newState = INews.State.READ;
          boolean affectEquivalentNews = OwlUI.markReadDuplicates();
          UndoStack.getInstance().addOperation(new NewsStateOperation(news, newState, affectEquivalentNews));
          fNewsDao.setState(news, newState, affectEquivalentNews, false);
        }
      };

      if (CBrowser.isMozillaRunningOnWindows()) //Bug in XULRunner, otherwise won't work
        delayInUI(runnable);
      else
        runnable.run();
    }

    /*  Toggle Read */
    else if (queryProvided && TOGGLE_READ_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null) {

        /* Remove Focus from Link */
        blur(Dynamic.TOGGLE_READ_LINK.getId(news));

        /* Update State */
        INews.State newState = (news.getState() == INews.State.READ) ? INews.State.UNREAD : INews.State.READ;
        Set<INews> singleNewsSet = Collections.singleton(news);
        boolean affectEquivalentNews = (newState != INews.State.UNREAD && OwlUI.markReadDuplicates());
        UndoStack.getInstance().addOperation(new NewsStateOperation(singleNewsSet, newState, affectEquivalentNews));
        fNewsDao.setState(singleNewsSet, newState, affectEquivalentNews, false);
        if (newState == INews.State.UNREAD)
          fMarkedUnreadByUserCache.add(news.getId());
      }
    }

    /*  Toggle Sticky */
    else if (queryProvided && TOGGLE_STICKY_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null) {

        /* Remove Focus from Link */
        blur(Dynamic.TOGGLE_STICKY_LINK.getId(news));
        if (isHeadlinesLayout())
          blur(Dynamic.TINY_TOGGLE_STICKY_LINK.getId(news), true);

        /* Toggle Sticky State */
        Set<INews> singleNewsSet = Collections.singleton(news);
        UndoStack.getInstance().addOperation(new StickyOperation(singleNewsSet, !news.isFlagged()));
        news.setFlagged(!news.isFlagged());
        Controller.getDefault().getSavedSearchService().forceQuickUpdate();
        OwlDAO.saveAll(singleNewsSet);
      }
    }

    /*  Archive */
    else if (queryProvided && ARCHIVE_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null) {
        ArchiveNewsAction action = new ArchiveNewsAction(new StructuredSelection(news));
        action.run();
      }
    }

    /*  Delete */
    else if (queryProvided && DELETE_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null) {
        Set<INews> singleNewsSet = Collections.singleton(news);
        UndoStack.getInstance().addOperation(new NewsStateOperation(singleNewsSet, INews.State.HIDDEN, false));
        fNewsDao.setState(singleNewsSet, INews.State.HIDDEN, false, false);
      }
    }

    /*  Labels Menu */
    else if (queryProvided && LABELS_MENU_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null) {

        /* Remove Focus from Link */
        blur(Dynamic.LABELS_MENU_LINK.getId(news));

        /* Show Menu */
        setSelection(new StructuredSelection(news));
        Point cursorLocation = fBrowser.getControl().getDisplay().getCursorLocation();
        cursorLocation.y = cursorLocation.y + 16;
        fLabelsContextMenu.setLocation(cursorLocation);
        fLabelsContextMenu.setVisible(true);
      }
    }

    /*  Attachments Menu */
    else if (queryProvided && (ATTACHMENTS_MENU_HANDLER_ID.equals(id) || ATTACHMENT_HANDLER_ID.equals(id))) {
      INews news = getNews(query);
      if (news != null) {

        /* Remove Focus from Link */
        if (ATTACHMENT_HANDLER_ID.equals(id))
          blur(Dynamic.ATTACHMENT_LINK.getId(news));
        else if (ATTACHMENTS_MENU_HANDLER_ID.equals(id))
          blur(Dynamic.ATTACHMENTS_MENU_LINK.getId(news));

        /* Show Menu */
        setSelection(new StructuredSelection(news));
        Point cursorLocation = fBrowser.getControl().getDisplay().getCursorLocation();
        cursorLocation.y = cursorLocation.y + 16;
        fAttachmentsContextMenu.setLocation(cursorLocation);
        fAttachmentsContextMenu.setVisible(true);
      }
    }

    /* Toggle News Item Visibility */
    else if (queryProvided && (EXPAND_NEWS_HANDLER_ID.equals(id) || COLLAPSE_NEWS_HANDLER_ID.equals(id))) {
      INews news = getNews(query);
      if (news != null) {
        setNewsExpanded(news, EXPAND_NEWS_HANDLER_ID.equals(id));
        onUserInteraction();
      }
    }

    /* Toggle Group Items Visibility */
    else if (queryProvided && (EXPAND_GROUP_HANDLER_ID.equals(id) || COLLAPSE_GROUP_HANDLER_ID.equals(id))) {
      long groupId = getId(query);
      List<Long> newsIds = fViewModel.getNewsIds(groupId);
      if (!newsIds.isEmpty())
        setGroupExpanded(groupId, newsIds, EXPAND_GROUP_HANDLER_ID.equals(id));
    }

    /* Group Context Menu */
    else if (queryProvided && GROUP_MENU_HANDLER_ID.equals(id)) {
      EntityGroup group = getEntityGroup(query);
      if (group != null) {

        /* Remove Focus from Link */
        blur(Dynamic.GROUP_MENU_LINK.getId(group));

        /* Show Menu */
        setSelection(new StructuredSelection(group));
        Point cursorLocation = fBrowser.getControl().getDisplay().getCursorLocation();
        cursorLocation.y = cursorLocation.y + 16;
        fNewsContextMenu.setLocation(cursorLocation);
        fNewsContextMenu.setVisible(true);
      }
    }

    /* News Context Menu */
    else if (queryProvided && NEWS_MENU_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null) {

        /* Remove Focus from Link */
        blur(Dynamic.NEWS_MENU_LINK.getId(news), true);
        blur(Dynamic.FOOTER_NEWS_MENU_LINK.getId(news), true);

        /* Show Menu */
        setSelection(new StructuredSelection(news));
        Point cursorLocation = fBrowser.getControl().getDisplay().getCursorLocation();
        cursorLocation.y = cursorLocation.y + 16;
        fNewsContextMenu.setLocation(cursorLocation);
        fNewsContextMenu.setVisible(true);
      }
    }

    /* Share News Context Menu */
    else if (queryProvided && SHARE_NEWS_MENU_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null) {

        /* Remove Focus from Link */
        blur(Dynamic.SHARE_MENU_LINK.getId(news));

        /* Show Menu */
        setSelection(new StructuredSelection(news));
        Point cursorLocation = fBrowser.getControl().getDisplay().getCursorLocation();
        cursorLocation.y = cursorLocation.y + 16;
        fShareNewsContextMenu.setLocation(cursorLocation);
        fShareNewsContextMenu.setVisible(true);
      }
    }

    /* Find Related Context Menu */
    else if (queryProvided && RELATED_NEWS_MENU_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null) {

        /* Remove Focus from Link */
        blur(Dynamic.FIND_RELATED_MENU_LINK.getId(news));

        /* Show Menu */
        setSelection(new StructuredSelection(news));
        Point cursorLocation = fBrowser.getControl().getDisplay().getCursorLocation();
        cursorLocation.y = cursorLocation.y + 16;
        fFindRelatedContextMenu.setLocation(cursorLocation);
        fFindRelatedContextMenu.setVisible(true);
      }
    }

    /* Go to Next News / Go to Next Unread News / Go to Previous News / Go to Previous Unread News */
    else if (NEXT_NEWS_HANDLER_ID.equals(id) || NEXT_UNREAD_NEWS_HANDLER_ID.equals(id) || PREVIOUS_NEWS_HANDLER_ID.equals(id) || PREVIOUS_UNREAD_NEWS_HANDLER_ID.equals(id)) {
      Runnable runnable = new Runnable() {
        @Override
        public void run() {
          handleNavigateAction(id);
        }
      };

      if (CBrowser.isMozillaRunningOnWindows()) //Bug in XULRunner, otherwise won't work
        delayInUI(runnable);
      else
        runnable.run();
    }

    /* Transform News */
    else if (TRANSFORM_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null)
        transformNews(news);
    }

    /* Regenerate AI Summary */
    else if (queryProvided && AiSummaryFormatter.REFRESH_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null)
        AiSummaryAction.regenerate(news, fBrowser.getControl().getShell(), this);
    }

    /* Copy AI Summary */
    else if (queryProvided && AiSummaryFormatter.COPY_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null) {
        String summary = AiSummaryService.getCachedSummary(news);
        if (summary != null)
          copyToClipboard(summary);
      }
    }

    /* Translate News */
    else if (queryProvided && TRANSLATE_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null)
        AiTranslationAction.showOrGenerate(news, fBrowser.getControl().getShell(), this);
    }

    /* Regenerate AI Translation */
    else if (queryProvided && AiTranslationFormatter.REFRESH_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null)
        AiTranslationAction.regenerate(news, fBrowser.getControl().getShell(), this);
    }

    /* Copy AI Translation */
    else if (queryProvided && AiTranslationFormatter.COPY_HANDLER_ID.equals(id)) {
      INews news = getNews(query);
      if (news != null) {
        String translation = AiTranslationService.getCachedTranslation(news);
        if (translation != null)
          copyToClipboard(translation);
      }
    }

    /* Reveal Next Page */
    else if (NEXT_PAGE_HANDLER_ID.equals(id)) {
      revealNextPage(true);
    }

    /* Scroll Reveal Next Page */
    else if (SCROLL_NEXT_PAGE_HANDLER_ID.equals(id)) {
      Runnable runnable = new Runnable() {
        @Override
        public void run() {
          revealNextPage(false);
        }
      };

      if (CBrowser.isMozillaRunningOnWindows()) //Bug in XULRunner, otherwise won't work
        delayInUI(runnable);
      else
        runnable.run();
    }
  }

  private void handleNavigateAction(final String id) {

    /* Special Case Navigation in Newspaper mode when some news are hidden from the page */
    if (!isHeadlinesLayout() && fPageSize != 0 && (NEXT_NEWS_HANDLER_ID.equals(id) || NEXT_UNREAD_NEWS_HANDLER_ID.equals(id))) {
      boolean onlyUnread = NEXT_UNREAD_NEWS_HANDLER_ID.equals(id);
      int totalNewsCount = fViewModel.getNewsCount();
      int visibleNewsCount = fViewModel.getVisibleNewsCount();

      /* There are hidden News beyond the Page Latch */
      if (totalNewsCount != 0 && totalNewsCount > visibleNewsCount) {
        long firstHiddenNewsId = fViewModel.getFirstHiddenNews(onlyUnread);
        if (firstHiddenNewsId != -1) {
          showSelection(new StructuredSelection(new NewsReference(firstHiddenNewsId)));
          return;
        }
      }
    }

    /* Forward the navigation action to the outer scope */
    delayInUI(new Runnable() {
      @Override
      public void run() {
        NavigationActionFactory factory = new NavigationActionFactory();
        try {
          NavigationActionFactory.NavigationActionType type = null;
          if (NEXT_NEWS_HANDLER_ID.equals(id))
            type = NavigationActionFactory.NavigationActionType.NEXT_FEED_NEXT_NEWS;
          else if (NEXT_UNREAD_NEWS_HANDLER_ID.equals(id))
            type = NavigationActionFactory.NavigationActionType.NEXT_UNREAD_FEED_NEXT_UNREAD_NEWS;
          else if (PREVIOUS_NEWS_HANDLER_ID.equals(id))
            type = NavigationActionFactory.NavigationActionType.PREVIOUS_FEED_PREVIOUS_NEWS;
          else if (PREVIOUS_UNREAD_NEWS_HANDLER_ID.equals(id))
            type = NavigationActionFactory.NavigationActionType.PREVIOUS_UNREAD_FEED_PREVIOUS_UNREAD_NEWS;

          if (type != null) {
            factory.setInitializationData(null, null, type.getId());
            IWorkbenchWindowActionDelegate action = (IWorkbenchWindowActionDelegate) factory.create();
            action.run(null);
          }
        } catch (CoreException e) {
          /* Ignore */
        }
      }
    });
  }

  private void setNewsExpanded(INews news, boolean expanded) {
    setNewsExpanded(news, expanded, true);
  }

  private void setNewsExpanded(INews news, boolean expanded, boolean scrollIntoView) {

    /* Return early if visibility already matches state */
    if (expanded == fViewModel.isNewsExpanded(news))
      return;

    /* Link and Image */
    final StringBuilder js = new StringBuilder();
    String newsLink = CoreUtils.getLink(news);

    /* Blur Links */
    js.append(getElementById(Dynamic.TITLE_LINK.getId(news)).append(".blur(); ")); //$NON-NLS-1$

    /* Update Links */
    String link = HANDLER_PROTOCOL + (expanded ? COLLAPSE_NEWS_HANDLER_ID : EXPAND_NEWS_HANDLER_ID) + "?" + news.getId(); //$NON-NLS-1$
    if (expanded && StringUtils.isSet(newsLink))
      js.append(getElementById(Dynamic.TITLE_LINK.getId(news)).append(".href = '" + URIUtils.toManaged(newsLink) + "'; ")); //$NON-NLS-1$ //$NON-NLS-2$
    else
      js.append(getElementById(Dynamic.TITLE_LINK.getId(news)).append(".href='").append(link).append("'; ")); //$NON-NLS-1$ //$NON-NLS-2$

    /* Update Toggle Sticky Link Visibility */
    if (expanded)
      js.append(getElementById(Dynamic.TINY_TOGGLE_STICKY_LINK.getId(news))).append(".style.display='none'; "); //$NON-NLS-1$
    else
      js.append(getElementById(Dynamic.TINY_TOGGLE_STICKY_LINK.getId(news))).append(".style.display='inline'; "); //$NON-NLS-1$

    /* Update Subtitle if present */
    if (expanded)
      js.append(getElementById(Dynamic.SUBTITLE_LINK.getId(news))).append(".style.display='none'; "); //$NON-NLS-1$
    else {
      StringBuilder subtitleContent = new StringBuilder();
      IBaseLabelProvider lp = getLabelProvider();
      if (lp instanceof NewsBrowserLabelProvider)
        ((NewsBrowserLabelProvider) lp).fillSubtitle(subtitleContent, news, CoreUtils.getSortedLabels(news), false);
      if (subtitleContent.length() > 0)
        js.append(getElementById(Dynamic.SUBTITLE_LINK.getId(news))).append(".innerHTML='").append(escapeForInnerHtml(subtitleContent.toString())).append("'; "); //$NON-NLS-1$ //$NON-NLS-2$
      js.append(getElementById(Dynamic.SUBTITLE_LINK.getId(news))).append(".style.display='inline'; "); //$NON-NLS-1$
    }

    /* Update News Div Visibility */
    Set<Dynamic> elements = Dynamic.asSet(Dynamic.SUBLINE, Dynamic.DELETE, Dynamic.CONTENT, Dynamic.FOOTER);
    for (Dynamic element : elements) {
      if (expanded)
        js.append(getElementById(element.getId(news))).append(".style.display='block'; "); //$NON-NLS-1$
      else
        js.append(getElementById(element.getId(news))).append(".style.display='none'; "); //$NON-NLS-1$
    }

    /* Update Headlines Separator if present and parent group (if any) is not collapsed */
    boolean showHeadlinesSeparator = !expanded;
    if (isGroupingEnabled()) {
      long groupId = fViewModel.findGroup(news.getId());
      if (!fViewModel.isGroupExpanded(groupId))
        showHeadlinesSeparator = false;
    }

    js.append("if (").append(getElementById(Dynamic.HEADLINE_SEPARATOR.getId(news))).append(") {"); //$NON-NLS-1$ //$NON-NLS-2$
    if (showHeadlinesSeparator)
      js.append(getElementById(Dynamic.HEADLINE_SEPARATOR.getId(news))).append(".style.display='block'; "); //$NON-NLS-1$
    else
      js.append(getElementById(Dynamic.HEADLINE_SEPARATOR.getId(news))).append(".style.display='none'; "); //$NON-NLS-1$
    js.append("}"); //$NON-NLS-1$

    /* Update Title CSS */
    if (expanded)
      js.append(getElementById(Dynamic.TITLE.getId(news))).append(".className='titleExpanded'; "); //$NON-NLS-1$
    else
      js.append(getElementById(Dynamic.TITLE.getId(news))).append(".className='titleCollapsed'; "); //$NON-NLS-1$

    /* Update News Content as needed */
    if (expanded) {
      fillNewsContent(news, js, newsLink);
      js.append("if (window.rssowlFixImages) window.rssowlFixImages(); "); //$NON-NLS-1$
    } else
      js.append(getElementById(Dynamic.CONTENT.getId(news)).append(".innerHTML = ''; ")); //$NON-NLS-1$

    /* Scroll expanded news into view as necessary */
    if (scrollIntoView && expanded)
      scrollIfNecessary(news, js);

    /* Collapse other visible news if present */
    if (expanded) {
      long expandedNewsId = fViewModel.getExpandedNews();
      if (expandedNewsId != -1) {
        INews item = resolve(expandedNewsId);
        if (item != null)
          setNewsExpanded(item, false);
      }
    }

    /* Block external navigation while setting innerHTML */
    fBrowser.blockExternalNavigationWhile(new Runnable() {
      @Override
      public void run() {
        fBrowser.execute(js.toString(), "setNewsExpanded"); //$NON-NLS-1$
      }
    });

    /* Automatically retrieve full content if the expanded news is empty */
    if (expanded)
      autoTransformNewsIfNecessary(news);
    else
      fAutoTransformedNews.remove(news.getId());

    /* Update State if not already marked as read */
    if (fMarkReadOnExpand && expanded && news.getState() != INews.State.READ && !isGroupingByState()) { //Ignore if grouping by state to avoid refresh
      Set<INews> singleNewsSet = Collections.singleton(news);
      boolean affectEquivalentNews = OwlUI.markReadDuplicates();
      UndoStack.getInstance().addOperation(new NewsStateOperation(singleNewsSet, INews.State.READ, affectEquivalentNews));
      fNewsDao.setState(singleNewsSet, INews.State.READ, affectEquivalentNews, false);
    }

    /* Update Cache of Expanded News */
    fViewModel.setNewsExpanded(news, expanded);
  }

  private void fillNewsContent(INews news, final StringBuilder js, String newsLink) {
    String description = news.getDescription();

    /* Content is provided */
    if (StringUtils.isSet(description) && !description.equals(news.getTitle())) {
      IBaseLabelProvider labelProvider = getLabelProvider();
      if (labelProvider instanceof NewsBrowserLabelProvider) {
        description = ((NewsBrowserLabelProvider) labelProvider).prepareNewsContent(description);
        description = ((NewsBrowserLabelProvider) labelProvider).highlightSearchTermsIfNecessary(description);
      }
    }

    /* Content is not provided */
    else {
      StringBuilder emptyDescription = new StringBuilder();
      emptyDescription.append(Messages.NewsBrowserViewer_NO_CONTENT);
      if (StringUtils.isSet(newsLink)) {
        String link = HANDLER_PROTOCOL + TRANSFORM_HANDLER_ID + "?" + news.getId(); //$NON-NLS-1$
        emptyDescription.append(" <a href=\"").append(link).append("\">").append(Messages.NewsBrowserViewer_DOWNLOAD_CONTENT).append("</a>"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
      }

      description = emptyDescription.toString();
    }

    /* Prepend inline media enclosures (podcast audio / video) so they persist
       across the innerHTML replacement performed above */
    String media = NewsBrowserLabelProvider.renderMediaEnclosures(news);
    if (StringUtils.isSet(media))
      description = media + description;

    js.append(getElementById(Dynamic.CONTENT.getId(news)).append(".innerHTML = '" + escapeForInnerHtml(description) + "'; ")); //$NON-NLS-1$ //$NON-NLS-2$
  }

  private void scrollIfNecessary(INews news, final StringBuilder js) {
    if (fBrowser.isIE()) {
      js.append("var scrollPosY = document.body.scrollTop; "); //$NON-NLS-1$
      js.append("var windowHeight = document.body.clientHeight; "); //$NON-NLS-1$
    } else {
      js.append("var scrollPosY = window.pageYOffset; "); //$NON-NLS-1$
      js.append("var windowHeight = window.innerHeight; "); //$NON-NLS-1$
    }

    js.append("var divPosY = ").append(getElementById(Dynamic.NEWS.getId(news))).append(".offsetTop; "); //$NON-NLS-1$ //$NON-NLS-2$
    js.append("var divHeight = ").append(getElementById(Dynamic.NEWS.getId(news))).append(".offsetHeight; "); //$NON-NLS-1$ //$NON-NLS-2$
    js.append("if (scrollPosY > divPosY || divHeight > windowHeight) {"); //$NON-NLS-1$ //Scroll up to reveal the top of the news (also scroll up if the news is larger the client height
    js.append(getElementById(Dynamic.NEWS.getId(news))).append(".scrollIntoView(true); "); //$NON-NLS-1$
    js.append("} else if (scrollPosY + windowHeight < divPosY + divHeight) {"); //$NON-NLS-1$ //Scroll down to reveal the bottom of the news
    js.append(getElementById(Dynamic.NEWS.getId(news))).append(".scrollIntoView(false); "); //$NON-NLS-1$
    js.append("}"); //$NON-NLS-1$
  }

  private void setGroupExpanded(long groupId, List<Long> newsIds, boolean expanded) {
    setGroupExpanded(groupId, newsIds, expanded, true);
  }

  private void setGroupExpanded(long groupId, List<Long> newsIds, boolean expanded, boolean scrollIntoView) {

    /* Image */
    StringBuilder js = new StringBuilder();
    String newToggleImgUri;
    if (fBrowser.isIE())
      newToggleImgUri = expanded ? OwlUI.getImageUri("/icons/elcl16/expanded.gif", "expanded.gif") : OwlUI.getImageUri("/icons/elcl16/collapsed.gif", "collapsed.gif"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    else
      newToggleImgUri = expanded ? ApplicationServer.getDefault().toResourceUrl("/icons/elcl16/expanded.gif") : ApplicationServer.getDefault().toResourceUrl("/icons/elcl16/collapsed.gif"); //$NON-NLS-1$ //$NON-NLS-2$

    /* Blur Links */
    js.append(getElementById(Dynamic.TOGGLE_GROUP_LINK.getId(groupId)).append(".blur(); ")); //$NON-NLS-1$
    js.append(getElementById(Dynamic.GROUP_MENU_LINK.getId(groupId)).append(".blur(); ")); //$NON-NLS-1$

    /* Update Links */
    String toggleVisibilityLink = HANDLER_PROTOCOL + (expanded ? COLLAPSE_GROUP_HANDLER_ID : EXPAND_GROUP_HANDLER_ID) + "?" + groupId; //$NON-NLS-1$
    js.append(getElementById(Dynamic.TOGGLE_GROUP_LINK.getId(groupId)).append(".href='").append(toggleVisibilityLink).append("'; ")); //$NON-NLS-1$ //$NON-NLS-2$
    if (expanded)
      js.append(getElementById(Dynamic.GROUP_MENU_LINK.getId(groupId)).append(".href='").append(HANDLER_PROTOCOL + GROUP_MENU_HANDLER_ID + "?" + groupId).append("'; ")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    else
      js.append(getElementById(Dynamic.GROUP_MENU_LINK.getId(groupId)).append(".href='").append(toggleVisibilityLink).append("'; ")); //$NON-NLS-1$ //$NON-NLS-2$

    /* Update Triangle Image */
    js.append(getElementById(Dynamic.TOGGLE_GROUP_IMG.getId(groupId)).append(".src = '" + newToggleImgUri + "'; ")); //$NON-NLS-1$ //$NON-NLS-2$

    /* Update Visibility */
    for (Long id : newsIds) {
      if (!fViewModel.isNewsVisible(id))
        continue; //Skip news if it is actually hidden

      /* News Item */
      if (expanded)
        js.append(getElementById(Dynamic.NEWS.getId(id))).append(".style.display='block'; "); //$NON-NLS-1$
      else
        js.append(getElementById(Dynamic.NEWS.getId(id))).append(".style.display='none'; "); //$NON-NLS-1$

      /* Separator if using headlines layout */
      if (isHeadlinesLayout()) {
        js.append("if (").append(getElementById(Dynamic.HEADLINE_SEPARATOR.getId(id))).append(") {"); //$NON-NLS-1$ //$NON-NLS-2$
        if (expanded)
          js.append(getElementById(Dynamic.HEADLINE_SEPARATOR.getId(id))).append(".style.display='block'; "); //$NON-NLS-1$
        else
          js.append(getElementById(Dynamic.HEADLINE_SEPARATOR.getId(id))).append(".style.display='none'; "); //$NON-NLS-1$
        js.append("}"); //$NON-NLS-1$
      }
    }

    /* Scroll expanded group into view as necessary */
    if (scrollIntoView && expanded && !newsIds.isEmpty()) {
      if (fBrowser.isIE()) {
        js.append("var scrollPosY = document.body.scrollTop; "); //$NON-NLS-1$
        js.append("var windowHeight = document.body.clientHeight; "); //$NON-NLS-1$
      } else {
        js.append("var scrollPosY = window.pageYOffset; "); //$NON-NLS-1$
        js.append("var windowHeight = window.innerHeight; "); //$NON-NLS-1$
      }

      /* Find the last visible news of the group */
      long lastVisibleNewsId = -1;
      for (int i = newsIds.size() - 1; i >= 0; i--) {
        if (fViewModel.isNewsVisible(newsIds.get(i))) {
          lastVisibleNewsId = newsIds.get(i);
          break;
        }
      }

      if (lastVisibleNewsId != -1) {
        js.append("var divPosY = ").append(getElementById(Dynamic.NEWS.getId(lastVisibleNewsId))).append(".offsetTop; "); //$NON-NLS-1$ //$NON-NLS-2$
        js.append("var divHeight = ").append(getElementById(Dynamic.NEWS.getId(lastVisibleNewsId))).append(".offsetHeight; "); //$NON-NLS-1$ //$NON-NLS-2$
        js.append("if (scrollPosY + windowHeight < divPosY + divHeight) {"); //$NON-NLS-1$ //Scroll up to reveal as much news as possible from the group
        js.append(getElementById(Dynamic.TOGGLE_GROUP_IMG.getId(groupId))).append(".scrollIntoView(true); "); //$NON-NLS-1$
        js.append("}"); //$NON-NLS-1$
      }
    }

    /* Execute */
    fBrowser.execute(js.toString(), "setGroupExpanded"); //$NON-NLS-1$

    /* Update View Model */
    fViewModel.setGroupExpanded(groupId, expanded);
  }

  private void blur(String elementId) {
    blur(elementId, false);
  }

  private void blur(String elementId, boolean guardNull) {
    StringBuilder js = new StringBuilder();
    if (guardNull) {
      js.append("if (").append(getElementById(elementId)).append(") {"); //$NON-NLS-1$ //$NON-NLS-2$
      js.append(getElementById(elementId).append(".blur();")); //$NON-NLS-1$
      js.append("}"); //$NON-NLS-1$
    } else
      js.append(getElementById(elementId).append(".blur();")); //$NON-NLS-1$
    fBrowser.execute(js.toString(), "blur"); //$NON-NLS-1$
  }

  private void autoTransformNewsIfNecessary(INews news) {
    if (news == null || !StringUtils.isSet(CoreUtils.getLink(news)) || !isMetadataOnlyContent(news))
      return;

    /* Only attempt once automatically to avoid repeated network requests */
    if (fAutoTransformedNews.add(news.getId()))
      transformNews(news);
  }

  /*
   * Returns true if the news has no displayable content. Besides an empty
   * description this also covers feeds that only provide a timestamp for
   * pages whose content is a video or a gallery.
   */
  private boolean isMetadataOnlyContent(INews news) {
    if (CoreUtils.isEmpty(news))
      return true;

    String description = news.getDescription();
    if (description == null)
      return true;

    /* Timestamp-only descriptions are short, avoid parsing large full content */
    if (description.length() > 1024)
      return false;

    /* Normalize non-breaking spaces so that they do not count as content */
    description = description.replace("&nbsp;", " ").replace("&#160;", " ").replace(' ', ' '); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    String withoutTimestamps = DATE_TIME_PATTERN.matcher(description).replaceAll(" "); //$NON-NLS-1$
    return ArticleExtractor.textLength(withoutTimestamps) == 0;
  }

  private void transformNews(final INews news) {
    String link = CoreUtils.getLink(news);
    if (!StringUtils.isSet(link))
      return;

    /* Indicate Progress (the link is optional if the footer is hidden) */
    StringBuilder fullContentLink = getElementById(Dynamic.FULL_CONTENT_LINK.getId(news));
    StringBuilder fullContentText = getElementById(Dynamic.FULL_CONTENT_LINK_TEXT.getId(news));
    StringBuilder js = new StringBuilder();
    js.append("if (").append(fullContentText).append(") {"); //$NON-NLS-1$ //$NON-NLS-2$
    js.append(fullContentText).append(".innerHTML='").append(escapeForInnerHtml(Messages.NewsBrowserViewer_LOADING)).append("'; } "); //$NON-NLS-1$ //$NON-NLS-2$
    js.append("if (").append(fullContentLink).append(") {"); //$NON-NLS-1$ //$NON-NLS-2$
    js.append(fullContentLink).append(".blur(); "); //$NON-NLS-1$
    js.append(fullContentLink).append(".style.fontStyle = 'italic'; } "); //$NON-NLS-1$
    fBrowser.execute(js.toString(), "transformNews"); //$NON-NLS-1$

    /* First cancel all running jobs for this news if any */
    NewsReference reference = news.toReference();
    Job.getJobManager().cancel(reference);

    /* Load news content in background and update HTML afterwards */
    final String transformedUrl = Controller.getDefault().getEmbeddedTransformedUrl(link);
    UIBackgroundJob transformationJob = new UIBackgroundJob(fBrowser.getControl(), Messages.NewsBrowserViewer_RETRIEVING_ARTICLE_CONTENT, reference) {
      StringBuilder result = new StringBuilder();

      @Override
      protected void runInBackground(IProgressMonitor monitor) {
        /* Prefer the original article, the online transformer often returns teasers */
        String articleHtml = fetchArticleAsMarkdown(link, monitor);

        if (articleHtml == null && !monitor.isCanceled())
          articleHtml = fetchTransformedArticle(transformedUrl, link, monitor);

        if (articleHtml != null)
          result.append(articleHtml);
      }

      @Override
      protected void runInUI(IProgressMonitor monitor) {
        if (result.length() > 0 && !monitor.isCanceled() && !fBrowser.getControl().isDisposed())
          showTransformation(news, result.toString());
      }
    };

    JobRunner.runUIUpdater(transformationJob, true);
  }

  /*
   * Fetches the original article, extracts its main content and returns it as
   * rendered Markdown. This preserves much more information than the online
   * readability service whose result is frequently only a teaser.
   */
  private String fetchArticleAsMarkdown(String link, IProgressMonitor monitor) {
    if (monitor.isCanceled())
      return null;

    try {
      URI articleUri = new URI(link);
      String html = readPage(articleUri, monitor);
      if (html == null)
        return null;

      ArticleExtractor.Result extracted = ArticleExtractor.extract(html, articleUri);
      if (extracted == null || extracted.getTextLength() < MIN_LOCAL_ARTICLE_TEXT_LENGTH)
        return null;

      String markdown = HtmlToMarkdown.toMarkdown(extracted.getHtml(), articleUri);
      if (!StringUtils.isSet(markdown))
        return null;

      String rendered = MarkdownRenderer.toHtml(markdown);
      rendered = VideoResolver.resolve(rendered, monitor);

      return "<!-- rssowl-markdown --><div class=\"rssowl-article\">" + rendered + "</div>"; //$NON-NLS-1$ //$NON-NLS-2$
    } catch (URISyntaxException e) {
      return null;
    } catch (ConnectionException e) {
      return null;
    } catch (IOException e) {
      return null;
    } catch (RuntimeException e) {
      Activator.getDefault().logError(e.getMessage(), e);
      return null;
    }
  }

  /*
   * Fetches the article through the configured online transformer.
   */
  private String fetchTransformedArticle(String transformedUrl, String link, IProgressMonitor monitor) {
    StringBuilder transformed = new StringBuilder();
    try {
      URI uri = new URI(transformedUrl);
      IProtocolHandler handler = Owl.getConnectionService().getHandler(uri);
      if (handler == null)
        return null;

      BufferedReader reader = null;
      try {
        InputStream inS = handler.openStream(uri, monitor, null);
        reader = new BufferedReader(new InputStreamReader(inS, "UTF-8")); //$NON-NLS-1$
        String line;
        while (!monitor.isCanceled() && (line = reader.readLine()) != null)
          transformed.append(line);
      } finally {
        if (reader != null) {
          try {
            reader.close();
          } catch (IOException e) {
            // Ignore
          }
        }
      }
    } catch (URISyntaxException e) {
      Activator.getDefault().logError(e.getMessage(), e);
      return null;
    } catch (ConnectionException e) {
      Activator.getDefault().logError(e.getMessage(), e);
      return null;
    } catch (IOException e) {
      Activator.getDefault().logError(e.getMessage(), e);
      return null;
    }

    if (monitor.isCanceled() || transformed.length() == 0)
      return null;

    return extractFullContent(link, transformed.toString(), monitor);
  }

  private static String readPage(URI uri, IProgressMonitor monitor) throws ConnectionException, IOException {
    IProtocolHandler handler = Owl.getConnectionService().getHandler(uri);
    if (handler == null)
      return null;

    InputStream input = null;
    try {
      input = handler.openStream(uri, monitor, null);
      ByteArrayOutputStream output = new ByteArrayOutputStream(64 * 1024);
      byte[] buffer = new byte[8192];
      int total = 0;
      int read;
      while (!monitor.isCanceled() && (read = input.read(buffer)) != -1) {
        int bytesToWrite = Math.min(read, MAX_ARTICLE_HTML_BYTES - total);
        if (bytesToWrite <= 0)
          break;
        output.write(buffer, 0, bytesToWrite);
        total += bytesToWrite;
      }

      if (monitor.isCanceled() || total == 0)
        return null;

      return ArticleExtractor.decode(output.toByteArray());
    } finally {
      if (input != null) {
        try {
          input.close();
        } catch (IOException e) {
          // Ignore
        }
      }
    }
  }

  private String extractFullContent(String link, String transformed, IProgressMonitor monitor) {
    if (monitor.isCanceled())
      return transformed;

    int transformedTextLength = ArticleExtractor.textLength(transformed);
    if (transformedTextLength >= MIN_TRANSFORMED_TEXT_LENGTH)
      return transformed;

    try {
      URI articleUri = new URI(link);
      String html = readPage(articleUri, monitor);
      if (html == null)
        return transformed;

      ArticleExtractor.Result extracted = ArticleExtractor.extract(html, articleUri);
      boolean textImproved = extracted != null && extracted.getTextLength() > transformedTextLength + 100;
      boolean mediaRelevant = extracted != null && extracted.hasMedia() && (transformedTextLength < 200 || extracted.getTextLength() >= transformedTextLength);
      if (textImproved || mediaRelevant) {
        String extractedHtml = VideoResolver.resolve(extracted.getHtml(), monitor);
        return "<!-- rssowl-extracted -->" + extractedHtml; //$NON-NLS-1$
      }
    } catch (URISyntaxException e) {
      // Keep the original transformation
    } catch (ConnectionException e) {
      // Keep the original transformation
    } catch (IOException e) {
      // Keep the original transformation
    }

    return transformed;
  }

  private void showTransformation(INews news, String result) {
    installBrowserEnhancements();

    /* Transformer script surrounds content with a DIV, display it inline to avoid extra whitespace */
    int index = result.indexOf("<div"); //$NON-NLS-1$
    if (index != -1 && index < 10) { //Ensure the DIV is really at the beginning
      index += "<div".length(); //$NON-NLS-1$
      StringBuilder inlineResult = new StringBuilder();
      inlineResult.append(result.substring(0, index));
      inlineResult.append(" style=\"display: inline;\" "); //$NON-NLS-1$
      inlineResult.append(result.substring(index));
      result = inlineResult.toString();
    }

    /* Support stripping media tags if set and highlight search terms if any */
    IBaseLabelProvider labelProvider = getLabelProvider();
    if (labelProvider instanceof NewsBrowserLabelProvider) {
      result = ((NewsBrowserLabelProvider) labelProvider).prepareNewsContent(result);
      result = ((NewsBrowserLabelProvider) labelProvider).highlightSearchTermsIfNecessary(result);
    }

    /* Keep podcast media players visible after full-content transformation */
    String media = NewsBrowserLabelProvider.renderMediaEnclosures(news);
    if (StringUtils.isSet(media))
      result = media + result;

    /* Guard against the news no longer being displayed while loading */
    StringBuilder content = getElementById(Dynamic.CONTENT.getId(news));
    StringBuilder fullContentLink = getElementById(Dynamic.FULL_CONTENT_LINK.getId(news));
    StringBuilder fullContentText = getElementById(Dynamic.FULL_CONTENT_LINK_TEXT.getId(news));
    final StringBuilder js = new StringBuilder();
    js.append("if (").append(content).append(") {"); //$NON-NLS-1$ //$NON-NLS-2$
    js.append(content).append(".innerHTML='").append(escapeForInnerHtml(result)).append("'; "); //$NON-NLS-1$ //$NON-NLS-2$
    js.append("if (").append(fullContentLink).append(") {"); //$NON-NLS-1$ //$NON-NLS-2$
    js.append(fullContentLink).append(".style.fontStyle = 'normal'; } "); //$NON-NLS-1$
    js.append("if (").append(fullContentText).append(") {"); //$NON-NLS-1$ //$NON-NLS-2$
    js.append(fullContentText).append(".innerHTML='").append(escapeForInnerHtml(Messages.NewsBrowserViewer_FULL_CONTENT)).append("'; } "); //$NON-NLS-1$ //$NON-NLS-2$
    js.append("if (window.rssowlFixImages) window.rssowlFixImages(); "); //$NON-NLS-1$
    scrollIfNecessary(news, js);
    js.append("} "); //$NON-NLS-1$

    /* Block external navigation while setting innerHTML */
    fBrowser.blockExternalNavigationWhile(new Runnable() {
      @Override
      public void run() {
        fBrowser.execute(js.toString(), "showTransformation"); //$NON-NLS-1$
      }
    });
  }

  private String escapeForInnerHtml(String str) {
    StringBuilder result = new StringBuilder(str.length());

    BufferedReader reader = new BufferedReader(new StringReader(str));
    String line;
    try {
      while ((line = reader.readLine()) != null) {

        /* Escape single and double quotes */
        line = StringUtils.replaceAll(line, "\"", "\\\""); //$NON-NLS-1$ //$NON-NLS-2$
        line = StringUtils.replaceAll(line, "'", "\\'"); //$NON-NLS-1$ //$NON-NLS-2$

        /* XULRunner: Need to escape % with its ASCII HEX counterpart as XUL decodes it */
        if (CBrowser.isMozillaRunningOnWindows())
          line = StringUtils.replaceAll(line, "%", "%25"); //$NON-NLS-1$ //$NON-NLS-2$

        /* Properly escape multilines */
        result.append(line).append("\\n"); //$NON-NLS-1$
      }
    } catch (IOException e) {
    }

    return result.toString().trim();
  }

  @SuppressWarnings("unchecked")
  private void revealNextPage(boolean scrollIntoView) {

    /* Get next page from View Model */
    Pair<List<Long>, List<Long>> nextPage = fViewModel.getNextPage(fPageSize);
    List<Long> revealedGroups = nextPage.getFirst();
    List<Long> revealedNews = nextPage.getSecond();

    revealItems(revealedGroups, revealedNews, scrollIntoView);
  }

  @SuppressWarnings("unchecked")
  private void revealItems(List<Long> revealedGroups, List<Long> revealedNews, boolean scrollIntoView) {

    /* Return early if no more news to reveal */
    if (revealedNews.isEmpty())
      return;

    final StringBuilder js = new StringBuilder();

    /* Blur Links */
    if (scrollIntoView) //Action was invoked from latch
      js.append(getElementById(Dynamic.PAGE_LATCH_LINK.getId()).append(".blur(); ")); //$NON-NLS-1$

    /* Check if the first revealed news belongs to a group that is already showing but collapsed */
    long group = fViewModel.findGroup(revealedNews.get(0));
    if (group != -1 && fViewModel.isGroupVisible(group) && !fViewModel.isGroupExpanded(group))
      setGroupExpanded(group, fViewModel.getNewsIds(group), true, false);

    /* Reveal Groups */
    for (Long groupId : revealedGroups) {
      if (fViewModel.isGroupVisible(groupId))
        continue; //Skip if already visible

      /* Update View Model */
      fViewModel.setGroupVisible(groupId, true);

      /* Show Group */
      js.append(getElementById(Dynamic.GROUP.getId(groupId))).append(".style.display='block'; "); //$NON-NLS-1$
    }

    /* Reveal News */
    Long firstNewsId = null;
    for (Long newsId : revealedNews) {
      if (fViewModel.isNewsVisible(newsId))
        continue; //Skip if already visible

      /* Remember the first news made visible to scroll to */
      if (firstNewsId == null)
        firstNewsId = newsId;

      /* Update View Model */
      fViewModel.setNewsVisible(newsId, true);

      /* Get News from Contentprovider */
      INews news = resolve(newsId);
      if (news == null)
        continue;

      final StringBuilder newsJs = new StringBuilder(); //Use own builder since News JS can be large depending on content

      String html = ((NewsBrowserLabelProvider) getLabelProvider()).getLabel(news, true, true, true, fViewModel.indexOfNewsItem(newsId));
      newsJs.append(getElementById(Dynamic.NEWS.getId(newsId))).append(".style.display='block'; "); //$NON-NLS-1$
      newsJs.append(getElementById(Dynamic.NEWS.getId(newsId))).append(".innerHTML ='").append(escapeForInnerHtml(html)).append("'; "); //$NON-NLS-1$ //$NON-NLS-2$;
      if (isHeadlinesLayout())
        newsJs.append(getElementById(Dynamic.HEADLINE_SEPARATOR.getId(newsId))).append(".style.display='block'; "); //$NON-NLS-1$

      /* Block external navigation while setting innerHTML */
      fBrowser.blockExternalNavigationWhile(new Runnable() {
        @Override
        public void run() {
          fBrowser.execute(newsJs.toString(), "revealItems#0"); //$NON-NLS-1$
        }
      });
    }

    /* Update Scroll Position */
    if (firstNewsId != null && scrollIntoView)
      js.append(getElementById(Dynamic.NEWS.getId(firstNewsId))).append(".scrollIntoView(true); "); //$NON-NLS-1$

    /* Update Latch if necessary */
    updateLatchIfNecessary(js);

    /* Block external navigation while setting innerHTML */
    fBrowser.blockExternalNavigationWhile(new Runnable() {
      @Override
      public void run() {
        fBrowser.execute(js.toString(), "revealItems#1"); //$NON-NLS-1$
      }
    });
  }

  private void updateLatchIfNecessary(StringBuilder js) {
    if (fPageSize == 0)
      return; //Return if pagination turned off

    /* Latch no longer required - hide */
    if (fViewModel.getVisibleNewsCount() == fViewModel.getNewsCount()) {
      js.append("var latch = ").append(getElementById(Dynamic.PAGE_LATCH.getId())).append("; "); //$NON-NLS-1$ //$NON-NLS-2$
      js.append("if (latch) {"); //$NON-NLS-1$
      js.append("  latch.style.display='none'; "); //$NON-NLS-1$
      js.append("}"); //$NON-NLS-1$
    }

    /* Otherwise update Latch Label */
    else if (getLabelProvider() instanceof NewsBrowserLabelProvider) {
      String updatedLatchName = ((NewsBrowserLabelProvider) getLabelProvider()).getLatchName();
      js.append("var latch = ").append(getElementById(Dynamic.PAGE_LATCH_TEXT.getId())).append("; "); //$NON-NLS-1$ //$NON-NLS-2$
      js.append("if (latch) {"); //$NON-NLS-1$
      js.append("  latch.innerHTML='").append(escapeForInnerHtml(updatedLatchName)).append("'; "); //$NON-NLS-1$ //$NON-NLS-2$
      js.append("}"); //$NON-NLS-1$
    }
  }

  private void delayInUI(Runnable runnable) {
    JobRunner.runInUIThread(0, true, getControl(), runnable);
  }

  private long getId(String query) {
    return Long.parseLong(query);
  }

  private INews getNews(String query) {
    try {
      long id = getId(query);
      return resolve(id);
    } catch (NullPointerException e) {
      return null;
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private List<INews> getNewsList(String query) {
    List<INews> news = new ArrayList<>();

    StringTokenizer tokenizer = new StringTokenizer(query, ","); //$NON-NLS-1$
    while (tokenizer.hasMoreTokens()) {
      String nextElement = tokenizer.nextToken();
      if (StringUtils.isSet(nextElement)) {
        INews item = getNews(nextElement);
        if (item != null)
          news.add(item);
      }
    }

    return news;
  }

  private EntityGroup getEntityGroup(String query) {
    long id = getId(query);

    /* Try to resolve the news from the mapping table */
    List<Long> newsIds = fViewModel.getNewsIds(id);
    if (!newsIds.isEmpty()) {
      List<INews> news = new ArrayList<>(newsIds.size());
      for (Long newsId : newsIds) {
        try {
          INews item = resolve(newsId);
          if (item != null)
            news.add(item);
        } catch (NullPointerException e) {
          continue;
        }
      }

      /* Create a temporary new EntityGroup to be used from the context menu */
      EntityGroup group = new EntityGroup(id, NewsGrouping.GROUP_CATEGORY_ID);
      for (INews item : news) {
        new EntityGroupItem(group, item);
      }

      return group;
    }

    return null;
  }

  /*
   * @see org.eclipse.jface.viewers.ContentViewer#setLabelProvider(org.eclipse.jface.viewers.IBaseLabelProvider)
   */
  @Override
  public void setLabelProvider(IBaseLabelProvider labelProvider) {
    fBlockRefresh = true;
    try {
      super.setLabelProvider(labelProvider);
    } finally {
      fBlockRefresh = false;
    }
  }

  /*
   * @see org.eclipse.jface.viewers.ContentViewer#setContentProvider(org.eclipse.jface.viewers.IContentProvider)
   */
  @Override
  public void setContentProvider(IContentProvider contentProvider) {
    fBlockRefresh = true;
    try {
      super.setContentProvider(contentProvider);
    } finally {
      fBlockRefresh = false;
    }
  }

  /**
   * Refreshes the article view if it currently displays the given news so that
   * a cached AI summary becomes visible.
   *
   * @param newsId the ID of the news.
   * @return <code>true</code> if the article view was refreshed.
   */
  public boolean showSummary(long newsId) {
    if (!fViewModel.hasNews(newsId) || !fViewModel.isNewsVisible(newsId))
      return false;

    String url = fBrowser.getControl().getUrl();
    if (!fServer.isDisplayOperation(url))
      return false;

    INews news = resolve(newsId);
    if (news == null)
      return false;

    String summary = AiSummaryService.getCachedSummary(news);
    if (summary == null)
      return false;

    /* Insert the box without reloading the page to keep the scroll position */
    String html = AiSummaryFormatter.toHtml(summary, newsId, true);
    StringBuilder js = new StringBuilder();
    js.append("var content = document.getElementById('").append(Dynamic.CONTENT.getId(newsId)).append("'); "); //$NON-NLS-1$ //$NON-NLS-2$
    js.append("if (content) { "); //$NON-NLS-1$
    js.append("var old = document.getElementById('aiSummary").append(newsId).append("'); "); //$NON-NLS-1$ //$NON-NLS-2$
    js.append("if (old && old.parentNode) old.parentNode.removeChild(old); "); //$NON-NLS-1$
    js.append("content.insertAdjacentHTML('afterbegin', '").append(escapeForJs(html)).append("'); "); //$NON-NLS-1$ //$NON-NLS-2$
    js.append("}"); //$NON-NLS-1$

    if (!fBrowser.execute(js.toString(), "showAiSummary")) //$NON-NLS-1$
      refresh();

    return true;
  }

  /**
   * Refreshes the article view if it currently displays the given news so that
   * a cached translation becomes visible.
   *
   * @param newsId the ID of the news.
   * @return <code>true</code> if the article view was refreshed.
   */
  public boolean showTranslation(long newsId) {
    if (!fViewModel.hasNews(newsId) || !fViewModel.isNewsVisible(newsId))
      return false;

    String url = fBrowser.getControl().getUrl();
    if (!fServer.isDisplayOperation(url))
      return false;

    if (resolve(newsId) == null)
      return false;

    refresh();
    return true;
  }

  private String escapeForJs(String str) {
    StringBuilder result = new StringBuilder(str.length() + 16);

    for (int i = 0; i < str.length(); i++) {
      char c = str.charAt(i);
      switch (c) {
        case '\\':
          result.append("\\\\"); //$NON-NLS-1$
          break;
        case '\'':
          result.append("\\'"); //$NON-NLS-1$
          break;
        case '"':
          result.append("\\\""); //$NON-NLS-1$
          break;
        case '\n':
          result.append("\\n"); //$NON-NLS-1$
          break;
        case '\r':
          break;
        case '\t':
          result.append("\\t"); //$NON-NLS-1$
          break;
        default:
          result.append(c);
      }
    }

    String escaped = result.toString();

    /* XULRunner decodes % sequences, so mask them */
    if (CBrowser.isMozillaRunningOnWindows())
      escaped = StringUtils.replaceAll(escaped, "%", "%25"); //$NON-NLS-1$ //$NON-NLS-2$

    return escaped;
  }

  private void copyToClipboard(String text) {
    Clipboard clipboard = new Clipboard(Display.getDefault());
    try {
      clipboard.setContents(new String[] { text }, new Transfer[] { TextTransfer.getInstance() });
    } finally {
      clipboard.dispose();
    }
  }

  /*
   * @see org.eclipse.jface.viewers.Viewer#refresh()
   */
  @Override
  public void refresh() {
    if (!fBlockRefresh) {
      fBrowser.refresh();
      onRefresh();
    }
  }

  /**
   * A special way of refreshing this viewer with additional options to control
   * the behavior.
   *
   * @param restoreInput if set to <code>true</code> will restore the initial
   * input that was set to the browser in case the user navigated to a different
   * URL.
   * @param moveToTop if <code>true</code> will scroll the browser to the top
   * position to reveal additional content.
   */
  public void refresh(boolean restoreInput, boolean moveToTop) {

    /* Browser not showing initial input anymore, so restore if asked for */
    if (restoreInput && !ApplicationServer.getDefault().isDisplayOperation(fBrowser.getControl().getUrl()))
      internalSetInput(fInput, true, false);

    /* Otherwise perform the normal refresh */
    else {

      /* Move scroll position to top if set */
      if (moveToTop)
        fBrowser.execute("scroll(0,0);", "refresh"); //$NON-NLS-1$ //$NON-NLS-2$

      /* Refresh */
      refresh();
    }
  }

  /**
   * Method is called whenever the viewer is refreshed. Subclasses my override
   * to do something.
   */
  protected void onRefresh() {
    //Do nothing here.
  }

  /*
   * @see org.eclipse.jface.viewers.ContentViewer#handleDispose(org.eclipse.swt.events.DisposeEvent)
   */
  @Override
  protected void handleDispose(DisposeEvent event) {
    fServer.unregister(fId);
    if (fKeyFunction != null && !fKeyFunction.isDisposed())
      fKeyFunction.dispose();
    if (fZoomFunction != null && !fZoomFunction.isDisposed())
      fZoomFunction.dispose();
    if (fClickFunction != null && !fClickFunction.isDisposed())
      fClickFunction.dispose();
    fCurrentSelection = null;
    OwlUI.safeDispose(fNewsContextMenu);
    OwlUI.safeDispose(fAttachmentsContextMenu);
    OwlUI.safeDispose(fLabelsContextMenu);
    OwlUI.safeDispose(fShareNewsContextMenu);
    OwlUI.safeDispose(fFindRelatedContextMenu);
    super.handleDispose(event);
  }

  /*
   * @see org.eclipse.jface.viewers.ContentViewer#setInput(java.lang.Object)
   */
  @Override
  public void setInput(Object input) {
    setInput(input, false);
  }

  /**
   * @param input the input to show in this news browser viewer.
   * @param blockExternalNavigation <code>true</code> to block any potential
   * external navigation when setting the input and <code>false</code> otherwise
   * (default).
   */
  public void setInput(Object input, boolean blockExternalNavigation) {
    internalSetInput(input, false, blockExternalNavigation);
  }

  /**
   * @param newLayout the new {@link Layout} to use in this viewer.
   */
  void onLayoutChanged(Layout newLayout) {
    if (fSite == null)
      return;

    /* Update Page Size */
    if (newLayout == Layout.HEADLINES || newLayout == Layout.NEWSPAPER)
      fPageSize = OwlUI.getPageSize(fSite.getInputPreferences());
    else
      fPageSize = 0;

    /* Update "Mark Read on Scrolling" */
    fMarkReadOnScrolling = (newLayout == Layout.NEWSPAPER) && fSite.getInputPreferences().getBoolean(DefaultPreferences.MARK_READ_ON_SCROLLING);
  }

  private void internalSetInput(Object input, boolean force, boolean blockExternalNavigation) {

    /* Ignore this Input if its already set */
    if (!force && sameInput(input))
      return;

    /* Remember Input */
    fInput = input;

    /* Clear Cache of news marked as unread by user */
    fMarkedUnreadByUserCache.clear();

    /* Allow automatic full content retrieval for the new input */
    fAutoTransformedNews.clear();

    /* Update Settings based on Input */
    if (fSite != null) {
      IPreferenceScope inputPreferences = fSite.getInputPreferences();
      fMarkReadOnExpand = inputPreferences.getBoolean(DefaultPreferences.MARK_READ_STATE);

      /* Update settings based on Layout */
      Layout layout = OwlUI.getLayout(inputPreferences);
      onLayoutChanged(layout);
    }

    /* Stop any other Website if required */
    String url = fBrowser.getControl().getUrl();
    if (!"".equals(url)) //$NON-NLS-1$
      fBrowser.getControl().stop();

    /* Input is a URL - display it */
    if (input instanceof String) {
      fBrowser.setUrl((String) input, !blockExternalNavigation);
      return;
    }

    /* Set URL if its not already showing and contains a display-operation */
    String inputUrl = fServer.toUrl(fId, input);
    if (fServer.isDisplayOperation(inputUrl) && !inputUrl.equals(url))
      fBrowser.setUrl(inputUrl);

    /* Hide the Browser as soon as the input is set to Null */
    if (input == null && fBrowser.getControl().getVisible())
      fBrowser.getControl().setVisible(false);
  }

  /* Checks wether the given Input is same to the existing one */
  private boolean sameInput(Object input) {
    if (fInput instanceof Object[])
      return input instanceof Object[] && Arrays.equals((Object[]) fInput, (Object[]) input);

    if (fInput != null)
      return fInput.equals(input);

    return false;
  }

  /*
   * @see org.eclipse.jface.viewers.ContentViewer#getInput()
   */
  @Override
  public Object getInput() {
    return fInput;
  }

  /**
   * Adds the given filter to this viewer.
   *
   * @param filter a viewer filter
   */
  public void addFilter(ViewerFilter filter) {
    if (fFilters == null)
      fFilters = new ArrayList<>();

    fFilters.add(filter);
    if (filter instanceof NewsFilter)
      fNewsFilter = (NewsFilter) filter;
  }

  /**
   * Removes the given filter from this viewer, and triggers refiltering and
   * resorting of the elements if required. Has no effect if the identical
   * filter is not registered.
   *
   * @param filter a viewer filter
   */
  public void removeFilter(ViewerFilter filter) {
    Assert.isNotNull(filter);
    if (fFilters != null) {
      for (Iterator<ViewerFilter> i = fFilters.iterator(); i.hasNext();) {
        Object o = i.next();
        if (o == filter) {
          i.remove();
          refresh();
          if (fFilters.size() == 0)
            fFilters = null;

          return;
        }
      }
    }

    if (filter == fNewsFilter)
      fNewsFilter = null;
  }

  /**
   * @param comparator
   */
  public void setComparator(ViewerComparator comparator) {
    if (fSorter != comparator)
      fSorter = comparator;
  }

  /*
   * @see org.eclipse.jface.viewers.Viewer#getControl()
   */
  @Override
  public Control getControl() {
    return fBrowser.getControl();
  }

  /**
   * @return The wrapped Browser (CBrowser).
   */
  public CBrowser getBrowser() {
    return fBrowser;
  }

  /*
   * @see org.eclipse.jface.viewers.Viewer#getSelection()
   */
  @Override
  public ISelection getSelection() {
    return fCurrentSelection;
  }

  /*
   * @see org.eclipse.jface.viewers.Viewer#setSelection(org.eclipse.jface.viewers.ISelection,
   * boolean)
   */
  @Override
  public void setSelection(ISelection selection, boolean reveal) {
    fCurrentSelection = (IStructuredSelection) selection;
    fireSelectionChanged(new SelectionChangedEvent(this, selection));
  }

  /* Find a news from the selection and scroll it into view using JavaScript */
  void showSelection(ISelection selection) {
    if (!(selection instanceof StructuredSelection) || selection.isEmpty())
      return;

    /* Find the News to Show */
    NewsReference newsToShow = null;
    Object firstElement = ((StructuredSelection) selection).getFirstElement();
    if (firstElement instanceof INews)
      newsToShow = ((INews) firstElement).toReference();
    else if (firstElement instanceof NewsReference)
      newsToShow = (NewsReference) firstElement;

    /* Scroll the News into View if present and expand as necessary */
    if (newsToShow != null) {

      /* First determine if there are hidden elements that need to be expanded */
      Pair<List<Long>, List<Long>> itemsToReveal = fViewModel.revealPage(newsToShow.getId(), fPageSize);
      revealItems(itemsToReveal.getFirst(), itemsToReveal.getSecond(), false);

      /* Headlines Layout */
      if (isHeadlinesLayout()) {
        INews news = resolve(newsToShow.getId());
        if (news != null)
          setNewsExpanded(news, true);
      }

      /* Newspaper Layout */
      else {
        INews news = resolve(newsToShow.getId());
        if (news != null)
          autoTransformNewsIfNecessary(news);

        StringBuilder js = new StringBuilder();
        js.append(getElementById(Dynamic.NEWS.getId(newsToShow))).append(".scrollIntoView(true);"); //$NON-NLS-1$
        fBrowser.execute(js.toString(), "showSelection"); //$NON-NLS-1$
      }
    }
  }

  void navigate(boolean next, boolean unread, boolean onInputSet) {

    /* Navigate in Headlines Layout based on expanded element */
    if (isHeadlinesLayout())
      navigateInHeadlines(next, unread);

    /* Navigate in Newspaper Layout based on scroll position */
    else
      navigateInNewspaper(next, unread, onInputSet);
  }

  private void navigateInNewspaper(boolean next, boolean unread, boolean onInputSet) {

    /* Check if the first news is already unread and in this case avoid navigation */
    if (unread && onInputSet && fViewModel.isFirstItemUnread())
      return;

    /* Otherwise need to navigate to a specific unread news */
    StringBuilder js = new StringBuilder();
    if (fBrowser.isIE())
      js.append("var scrollPosY = document.body.scrollTop; "); //$NON-NLS-1$
    else
      js.append("var scrollPosY = window.pageYOffset; "); //$NON-NLS-1$
    js.append("var body = ").append(getElementById(BODY_ELEMENT_ID)).append("; "); //$NON-NLS-1$ //$NON-NLS-2$
    js.append("var divs = body.childNodes; "); //$NON-NLS-1$

    /* Next News (need to fake Y position by some pixels to avoid the same news being selected over and over) */
    if (next) {
      js.append("  for (var i = 1; i < divs.length; i++) { "); //$NON-NLS-1$
      js.append("    if (divs[i].nodeType != 1) { "); //$NON-NLS-1$
      js.append("      continue; "); //$NON-NLS-1$
      js.append("    } "); //$NON-NLS-1$
      js.append("    var divPosY = divs[i].offsetTop; "); //$NON-NLS-1$
      if (unread) {
        js.append("  if (divPosY > scrollPosY + 15 && divs[i].className == \"newsitemUnread\") { "); //$NON-NLS-1$
      } else
        js.append("  if (divPosY > scrollPosY + 15 && (divs[i].className == \"newsitemUnread\" || divs[i].className == \"newsitemRead\")) { "); //$NON-NLS-1$
      js.append("      divs[i].scrollIntoView(true); "); //$NON-NLS-1$
      js.append("      break; "); //$NON-NLS-1$
      js.append("    } "); //$NON-NLS-1$
      js.append("  } "); //$NON-NLS-1$
    }

    /* Previous News (need to fake Y position by some pixels to avoid the same news being selected over and over) */
    else {
      js.append("  for (var i = divs.length - 1; i >= 0; i--) { "); //$NON-NLS-1$
      js.append("    if (divs[i].nodeType != 1) { "); //$NON-NLS-1$
      js.append("      continue; "); //$NON-NLS-1$
      js.append("    } "); //$NON-NLS-1$
      js.append("    var divPosY = divs[i].offsetTop; "); //$NON-NLS-1$
      if (unread) {
        js.append("  if (divPosY < scrollPosY - 15 && divs[i].className == \"newsitemUnread\") { "); //$NON-NLS-1$
      } else
        js.append("  if (divPosY < scrollPosY - 15 && (divs[i].className == \"newsitemUnread\" || divs[i].className == \"newsitemRead\")) { "); //$NON-NLS-1$
      js.append("      divs[i].scrollIntoView(true); "); //$NON-NLS-1$
      js.append("      break; "); //$NON-NLS-1$
      js.append("    } "); //$NON-NLS-1$
      js.append("  } "); //$NON-NLS-1$
    }

    /* See if the Scroll Position Changed at all and handle */
    if (fBrowser.isIE())
      js.append("var newScrollPosY = document.body.scrollTop; "); //$NON-NLS-1$
    else
      js.append("var newScrollPosY = window.pageYOffset; "); //$NON-NLS-1$

    if (unread || fViewModel.hasItems()) { //Workaround for a Bug that would cause endless navigation if viewer contains no news otherwise
      js.append("if (scrollPosY == newScrollPosY) { "); //$NON-NLS-1$
      js.append("  window.location.href = '").append(ILinkHandler.HANDLER_PROTOCOL + getNavigationActionId(next, unread)).append("'; "); //$NON-NLS-1$ //$NON-NLS-2$
      js.append("} "); //$NON-NLS-1$
    }

    /* Execute in Browser */
    fBrowser.execute(js.toString(), "navigateInNewspaper"); //$NON-NLS-1$

    /* If we are at the end of the page, reveal more items if possible */
    onUserInteraction();
  }

  private void navigateInHeadlines(boolean next, boolean unread) {
    long targetNews = -1L;
    long offset = fViewModel.getExpandedNews();

    /* Navigate to Next News */
    if (next)
      targetNews = fViewModel.nextNews(unread, offset);

    /* Navigate to Previous News */
    else
      targetNews = fViewModel.previousNews(unread, offset);

    /* Expand target and the parent group if necessary */
    if (targetNews != -1) {

      /* First determine if there are hidden elements that need to be expanded */
      Pair<List<Long>, List<Long>> itemsToReveal = fViewModel.revealPage(targetNews, fPageSize);
      revealItems(itemsToReveal.getFirst(), itemsToReveal.getSecond(), false);

      /* Group */
      long groupId = fViewModel.findGroup(targetNews);
      if (groupId != -1 && !fViewModel.isGroupExpanded(groupId)) {
        List<Long> newsIds = fViewModel.getNewsIds(groupId);
        if (!newsIds.isEmpty())
          setGroupExpanded(groupId, newsIds, true, false);
      }

      /* News */
      setNewsExpanded(resolve(targetNews), true, false);
      StringBuilder js = new StringBuilder();
      js.append(getElementById(Dynamic.NEWS.getId(targetNews))).append(".scrollIntoView(true); "); //$NON-NLS-1$
      fBrowser.execute(js.toString(), "navigateInHeadlines#0"); //$NON-NLS-1$

      /* If we are at the end of the page, reveal more items if possible */
      onUserInteraction();
    }

    /* If navigation did not find a suitable target, call the outer navigation function */
    else if (unread || fViewModel.hasItems()) { //Workaround for a Bug that would cause endless navigation if viewer contains no news otherwise
      StringBuilder js = new StringBuilder();
      js.append("window.location.href = '").append(ILinkHandler.HANDLER_PROTOCOL + getNavigationActionId(next, unread)).append("'; "); //$NON-NLS-1$ //$NON-NLS-2$
      fBrowser.execute(js.toString(), "navigateInHeadlines#1"); //$NON-NLS-1$
    }
  }

  private String getNavigationActionId(boolean next, boolean unread) {
    if (next) {
      if (unread)
        return NewsBrowserViewer.NEXT_UNREAD_NEWS_HANDLER_ID;

      return NewsBrowserViewer.NEXT_NEWS_HANDLER_ID;
    }

    if (unread)
      return NewsBrowserViewer.PREVIOUS_UNREAD_NEWS_HANDLER_ID;

    return NewsBrowserViewer.PREVIOUS_NEWS_HANDLER_ID;
  }

  /**
   * Shows the intial Input in the Browser.
   */
  public void home() {
    internalSetInput(fInput, true, false);
  }

  /**
   * @return the {@link ViewerComparator} used for sorting news.
   */
  ViewerComparator getComparator() {
    return fSorter;
  }

  private Object[] getSortedChildren(Object parent) {
    Object[] result = getFilteredChildren(parent);
    if (fSorter != null) {

      /* Avoid modifying the original array from the model */
      result = result.clone();
      fSorter.sort(this, result);
    }

    return result;
  }

  private Object[] getFilteredChildren(Object parent) {
    Object[] result = getRawChildren(parent);

    /* Never filter a selected News, thereby return here */
    if (fInput instanceof INews)
      return result;

    /* Run Filters over result */
    if (fFilters != null) {
      for (Object filter : fFilters) {
        ViewerFilter f = (ViewerFilter) filter;
        result = f.filter(this, parent, result);
      }
    }
    return result;
  }

  private Object[] getRawChildren(Object parent) {
    Object[] result = null;
    if (parent != null) {
      IStructuredContentProvider cp = (IStructuredContentProvider) getContentProvider();
      if (cp != null)
        result = cp.getElements(parent);
    }
    return (result != null) ? result : new Object[0];
  }

  /**
   * Asks the NewsViewModel to update based on the given input.
   *
   * @param input the list of elements that becomes visible in the browser
   * viewer.
   */
  public void updateViewModel(Object[] input) {
    fViewModel.setInput(input, fPageSize);
  }

  /**
   * @param input Can either be an Array of Feeds or News
   * @return An flattend array of Objects.
   */
  public Object[] getFlattendChildren(Object input) {
    return getFlattendChildren(input, true);
  }

  /**
   * @param input Can either be an Array of Feeds or News
   * @param withGroups if <code>true</code> also return groups if present.
   * @return An flattend array of Objects.
   */
  public Object[] getFlattendChildren(Object input, boolean withGroups) {

    /* Using NewsContentProvider */
    if (input != null && getContentProvider() instanceof NewsContentProvider) {
      NewsContentProvider cp = (NewsContentProvider) getContentProvider();

      /*
       * Flatten Children since Grouping is Enabled and the Parent is not
       * containing just News (so either Feed or ViewerGroups).
       */
      if (cp.isGroupingEnabled() && !isNews(input)) {
        List<Object> flatList = new ArrayList<>();

        /* Wrap into Object-Array */
        if (!(input instanceof Object[]))
          input = new Object[] { input };

        /* For each Group retrieve Children (sorted and filtered) */
        int newsCount = 0;
        Object groups[] = (Object[]) input;
        for (Object group : groups) {

          /* Make sure this child has children */
          if (cp.hasChildren(group)) {
            Object sortedChilds[] = getSortedChildren(group);

            /* Only add if there are Childs */
            if (sortedChilds.length > 0) {

              /* Add the Group itself */
              if (withGroups)
                flatList.add(group);

              /* Store the actual number of news of the group too */
              if (group instanceof EntityGroup)
                ((EntityGroup) group).setSizeHint(sortedChilds.length);

              /* Add childs of group to the list */
              flatList.addAll(Arrays.asList(sortedChilds));
              newsCount += sortedChilds.length;
            }
          }

          /* Otherwise just add */
          else {
            if (withGroups)
              flatList.add(group);
          }
        }

        return fillPagingIfNecessary(flatList.toArray(), newsCount);
      }

      /* Grouping is not enabled, just return sorted Children */
      return fillPagingIfNecessary(getSortedChildren(input));
    }

    /* Structured ContentProvider */
    else if (input != null && getContentProvider() instanceof IStructuredContentProvider)
      return getSortedChildren(input);

    /* No Element to show */
    return new Object[0];
  }

  private Object[] fillPagingIfNecessary(Object[] elements) {
    return fillPagingIfNecessary(elements, elements.length);
  }

  private Object[] fillPagingIfNecessary(Object[] elements, int newsCount) {
    if (fPageSize == 0 || newsCount <= fPageSize)
      return elements;

    Object[] elementsWithPaging = new Object[elements.length + 1];
    System.arraycopy(elements, 0, elementsWithPaging, 0, elements.length);
    elementsWithPaging[elements.length] = new PageLatch();

    return elementsWithPaging;
  }

  /* Returns TRUE if the Input consists only of INews */
  private boolean isNews(Object input) {
    if (input instanceof Object[]) {
      Object elements[] = (Object[]) input;
      for (Object element : elements) {
        if (!(element instanceof INews))
          return false;
      }
    } else if (!(input instanceof INews))
      return false;

    return true;
  }

  /**
   * @param parentElement
   * @param childElements
   */
  public void add(Object parentElement, Object[] childElements) {
    Assert.isNotNull(parentElement);
    assertElementsNotNull(childElements);

    if (childElements.length > 0)
      refresh(); // TODO Optimize
  }

  /**
   * @param news
   */
  public void update(Collection<NewsEvent> news) {

    /*
     * The update-event could have been sent out a lot faster than the Browser
     * having a chance to react. In this case, rather then refreshing a possible
     * blank page (or wrong page), re-set the input.
     */
    String inputUrl = fServer.toUrl(fId, fInput);
    String browserUrl = fBrowser.getControl().getUrl();
    boolean resetInput = browserUrl.length() == 0 || URIUtils.ABOUT_BLANK.equals(browserUrl);
    if (inputUrl.equals(browserUrl)) {
      if (!internalUpdate(news))
        refresh(); // Refresh if dynamic update failed
    } else if (fServer.isDisplayOperation(inputUrl) && resetInput)
      fBrowser.setUrl(inputUrl);
  }

  /**
   * @param objects
   */
  public void remove(Object[] objects) {
    assertElementsNotNull(objects);

    /* Refresh if dynamic removal failed */
    if (!internalRemove(objects))
      refresh();
  }

  /**
   * @param element
   */
  public void remove(Object element) {
    Assert.isNotNull(element);

    /* Refresh if dynamic removal failed */
    if (!internalRemove(new Object[] { element }))
      refresh();
  }

  private boolean internalUpdate(Collection<NewsEvent> newsEvents) {
    boolean toggleJS = fBrowser.shouldDisableScript();
    try {
      if (toggleJS)
        fBrowser.setScriptDisabled(false);

      /* Update for each Event */
      for (NewsEvent newsEvent : newsEvents) {
        INews news = newsEvent.getEntity();
        if (!fViewModel.isNewsVisible(news) || news.getId() == null || !fViewModel.hasNews(news.getId()))
          continue; //Do not update if news not visible at all or not part of the browsers content

        StringBuilder js = new StringBuilder();

        /* State (Bold/Plain Title, Mark Read Tooltip) */
        if (CoreUtils.isStateChange(newsEvent)) {
          String markRead = Messages.NewsBrowserViewer_MARK_READ;
          String markUnread = Messages.NewsBrowserViewer_MARK_UNREAD;

          boolean isRead = (INews.State.READ == news.getState());
          js.append(getElementById(Dynamic.NEWS.getId(news)).append(isRead ? ".className='newsitemRead'; " : ".className='newsitemUnread'; ")); //$NON-NLS-1$ //$NON-NLS-2$
          js.append(getElementById(Dynamic.TITLE_LINK.getId(news)).append(isRead ? ".className='read'; " : ".className='unread'; ")); //$NON-NLS-1$ //$NON-NLS-2$
          js.append(getElementById(Dynamic.TOGGLE_READ_LINK.getId(news)).append(isRead ? ".title='" + markUnread + "'; " : ".title='" + markRead + "'; ")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
          js.append(getElementById(Dynamic.TOGGLE_READ_IMG.getId(news)).append(isRead ? ".alt='" + markUnread + "'; " : ".alt='" + markRead + "'; ")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }

        /* Sticky (Title Background, Footer Background, Mark Sticky Image) */
        if (CoreUtils.isStickyStateChange(newsEvent)) {
          boolean isSticky = news.isFlagged();
          js.append(getElementById(Dynamic.HEADER.getId(news)).append(isSticky ? ".className='headerSticky'; " : ".className='header'; ")); //$NON-NLS-1$ //$NON-NLS-2$

          js.append("var footer = ").append(getElementById(Dynamic.FOOTER.getId(news))).append("; "); //$NON-NLS-1$ //$NON-NLS-2$
          js.append("if (footer) {"); //$NON-NLS-1$
          js.append("  footer").append(isSticky ? ".className='footerSticky'; " : ".className='footer'; "); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
          js.append("}"); //$NON-NLS-1$

          String stickyImgUri;
          if (fBrowser.isIE())
            stickyImgUri = isSticky ? OwlUI.getImageUri("/icons/obj16/news_pinned_light.gif", "news_pinned_light.gif") : OwlUI.getImageUri("/icons/obj16/news_pin_light.gif", "news_pin_light.gif"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
          else
            stickyImgUri = isSticky ? ApplicationServer.getDefault().toResourceUrl("/icons/obj16/news_pinned_light.gif") : ApplicationServer.getDefault().toResourceUrl("/icons/obj16/news_pin_light.gif"); //$NON-NLS-1$ //$NON-NLS-2$

          js.append(getElementById(Dynamic.TOGGLE_STICKY_IMG.getId(news)).append(".src='").append(stickyImgUri).append("'; ")); //$NON-NLS-1$ //$NON-NLS-2$
        }

        /* Label (Title Foreground, Label List) */
        if (CoreUtils.isLabelChange(newsEvent)) {
          Set<ILabel> labels = CoreUtils.getSortedLabels(news);
          String defaultColor = (CoreUtils.getLink(news) != null && !isHeadlinesLayout()) ? "#009" : "rgb(0,0,0)"; //$NON-NLS-1$ //$NON-NLS-2$
          String color = (labels.isEmpty()) ? defaultColor : "rgb(" + OwlUI.toString(OwlUI.getRGB(labels.iterator().next())) + ")"; //$NON-NLS-1$ //$NON-NLS-2$
          if ("rgb(0,0,0)".equals(color)) //Don't let black override link color //$NON-NLS-1$
            color = defaultColor;
          js.append(getElementById(Dynamic.TITLE_LINK.getId(news)).append(".style.color='").append(color).append("'; ")); //$NON-NLS-1$ //$NON-NLS-2$

          /* Remove Labels */
          if (labels.isEmpty()) {
            js.append(getElementById(Dynamic.LABELS_SEPARATOR.getId(news)).append(".style.display='none'; ")); //$NON-NLS-1$
            js.append(getElementById(Dynamic.LABELS.getId(news)).append(".innerHTML=''; ")); //$NON-NLS-1$
          }

          /* Show Labels */
          else {
            js.append(getElementById(Dynamic.LABELS_SEPARATOR.getId(news)).append(".style.display='inline'; ")); //$NON-NLS-1$

            StringBuilder labelsHtml = new StringBuilder(Messages.NewsBrowserViewer_LABELS);
            labelsHtml.append(" "); //$NON-NLS-1$
            int c = 0;
            for (ILabel label : labels) {
              c++;
              if (c < labels.size())
                span(labelsHtml, StringUtils.htmlEscape(label.getName()) + ", ", label.getColor()); //$NON-NLS-1$
              else
                span(labelsHtml, StringUtils.htmlEscape(label.getName()), label.getColor());
            }

            js.append(getElementById(Dynamic.LABELS.getId(news)).append(".innerHTML='").append(escapeForInnerHtml(labelsHtml.toString())).append("'; ")); //$NON-NLS-1$ //$NON-NLS-2$
          }

          /* Make sure to also update collapsed subtitles if present */
          if (isHeadlinesLayout() && !fViewModel.isNewsExpanded(news)) {
            StringBuilder subtitleContent = new StringBuilder();
            IBaseLabelProvider lp = getLabelProvider();
            if (lp instanceof NewsBrowserLabelProvider)
              ((NewsBrowserLabelProvider) lp).fillSubtitle(subtitleContent, news, labels, false);
            if (subtitleContent.length() > 0)
              js.append(getElementById(Dynamic.SUBTITLE_LINK.getId(news))).append(".innerHTML='").append(escapeForInnerHtml(subtitleContent.toString())).append("'; "); //$NON-NLS-1$ //$NON-NLS-2$
          }
        }

        /* Execute */
        if (js.length() > 0) {
          boolean res = fBrowser.execute(js.toString(), false, "internalUpdate"); //$NON-NLS-1$
          if (!res)
            return false;
        }
      }
    } finally {
      if (toggleJS)
        fBrowser.setScriptDisabled(true);
    }

    return true;
  }

  private void span(StringBuilder builder, String content, String color) {
    builder.append("<span style=\"color: rgb(").append(color).append(");\""); //$NON-NLS-1$ //$NON-NLS-2$
    builder.append(">").append(content).append("</span>"); //$NON-NLS-1$ //$NON-NLS-2$
  }

  private StringBuilder getElementById(String id) {
    return new StringBuilder("document.getElementById('" + id + "')"); //$NON-NLS-1$ //$NON-NLS-2$
  }

  private boolean internalRemove(Object[] elements) {
    StringBuilder js = new StringBuilder();
    js.append("var body = ").append(getElementById(BODY_ELEMENT_ID)).append("; "); //$NON-NLS-1$ //$NON-NLS-2$

    boolean varDefined = false;
    Set<Long> groupsToUpdate = new HashSet<>();
    for (Object element : elements) {
      if (element instanceof INews) {
        INews news = (INews) element;
        if (news.getId() == null || !fViewModel.hasNews(news.getId()))
          continue; //Do not update if news not part of the browsers content at all

        /* Remove from View Model */
        long groupToUpdate = fViewModel.removeNews(news);
        if (groupToUpdate != -1)
          groupsToUpdate.add(groupToUpdate);

        /* Remove News from DOM */
        if (!varDefined) {
          js.append("var "); //$NON-NLS-1$
          varDefined = true;
        }

        js.append("node = ").append(getElementById(Dynamic.NEWS.getId(news))).append("; "); //$NON-NLS-1$ //$NON-NLS-2$
        js.append("if (node && node.parentNode == body) { "); //$NON-NLS-1$
        js.append("  body.removeChild(node); "); //$NON-NLS-1$
        js.append("} else if (node) { "); //$NON-NLS-1$
        js.append("  node.className='hidden';"); //$NON-NLS-1$
        js.append("} "); //$NON-NLS-1$

        /* Hide Separator if using headlines layout */
        if (isHeadlinesLayout()) {
          js.append("node = ").append(getElementById(Dynamic.HEADLINE_SEPARATOR.getId(news))).append("; "); //$NON-NLS-1$ //$NON-NLS-2$
          js.append("if (node && node.parentNode == body) { "); //$NON-NLS-1$
          js.append("  body.removeChild(node); "); //$NON-NLS-1$
          js.append("} else if (node) {"); //$NON-NLS-1$
          js.append("  node.className='hidden';"); //$NON-NLS-1$
          js.append("} "); //$NON-NLS-1$
        }
      }
    }

    /* Update Groups */
    IBaseLabelProvider labelProvider = getLabelProvider();
    for (Long groupId : groupsToUpdate) {

      /* Remove Groups from DOM or update it */
      if (!varDefined) {
        js.append("var "); //$NON-NLS-1$
        varDefined = true;
      }

      /* Group is empty now: Remove it from DOM */
      if (!fViewModel.hasGroup(groupId)) {
        js.append("node = ").append(getElementById(Dynamic.GROUP.getId(groupId))).append("; "); //$NON-NLS-1$ //$NON-NLS-2$
        js.append("if (node && node.parentNode == body) { "); //$NON-NLS-1$
        js.append("  body.removeChild(node); "); //$NON-NLS-1$
        js.append("} else if (node) { "); //$NON-NLS-1$
        js.append("  node.className='hidden';"); //$NON-NLS-1$
        js.append("} "); //$NON-NLS-1$
      }

      /* Group has a new Element count: Update it */
      else if (labelProvider instanceof NewsBrowserLabelProvider) {
        int count = fViewModel.getGroupSize(groupId);
        NewsBrowserLabelProvider browserLabelProvider = (NewsBrowserLabelProvider) labelProvider;
        String groupNote = browserLabelProvider.getGroupNote(count, count);

        js.append("node = ").append(getElementById(Dynamic.GROUP_NOTE.getId(groupId))).append("; "); //$NON-NLS-1$ //$NON-NLS-2$
        js.append("if (node) { "); //$NON-NLS-1$
        js.append("  node.innerHTML = '").append(escapeForInnerHtml(groupNote)).append("'; "); //$NON-NLS-1$ //$NON-NLS-2$
        js.append("} "); //$NON-NLS-1$
      }
    }

    /* Update Latch as necessary */
    updateLatchIfNecessary(js);

    return fBrowser.execute(js.toString(), "internalRemove"); //$NON-NLS-1$
  }

  private void assertElementsNotNull(Object[] elements) {
    Assert.isNotNull(elements);
    for (Object element : elements) {
      Assert.isNotNull(element);
    }
  }

  /**
   * @return Returns a List of Strings that should get highlighted per News that
   * is displayed.
   */
  protected Collection<String> getHighlightedWords() {
    if (getContentProvider() instanceof NewsContentProvider && fPreferences.getBoolean(DefaultPreferences.FV_HIGHLIGHT_SEARCH_RESULTS)) {
      INewsMark mark = ((NewsContentProvider) getContentProvider()).getInput();
      Set<String> extractedWords;

      /* Extract from Conditions if any */
      if (mark instanceof ISearch) {
        List<ISearchCondition> conditions = ((ISearch) mark).getSearchConditions();
        extractedWords = CoreUtils.extractWords(conditions);
      } else
        extractedWords = new HashSet<>(1);

      /* Fill Pattern if set */
      if (fNewsFilter != null && StringUtils.isSet(fNewsFilter.getPatternString())) {
        String pattern = fNewsFilter.getPatternString();

        /* News Filter sometimes converts to wildcard query */
        if (StringUtils.supportsTrailingWildcards(pattern))
          pattern = pattern + "*"; //$NON-NLS-1$

        /* Extract Words */
        extractedWords.addAll(CoreUtils.extractWords(pattern));
      }

      return extractedWords;
    }

    return Collections.emptyList();
  }

  NewsBrowserViewModel getViewModel() {
    return fViewModel;
  }

  private boolean isGroupingEnabled() {
    IContentProvider cp = getContentProvider();
    if (cp instanceof NewsContentProvider)
      return ((NewsContentProvider) cp).isGroupingEnabled();

    return false;
  }

  private boolean isGroupingByState() {
    IContentProvider cp = getContentProvider();
    if (cp instanceof NewsContentProvider)
      return ((NewsContentProvider) cp).isGroupingByState();

    return false;
  }

  private boolean isHeadlinesLayout() {
    IBaseLabelProvider lp = getLabelProvider();
    if (lp instanceof NewsBrowserLabelProvider)
      return ((NewsBrowserLabelProvider) lp).isHeadlinesOnly();

    return false;
  }

  INews resolve(long newsId) {
    INews news = null;

    /* First Ask ContentProvider Cache */
    if (getContentProvider() instanceof NewsContentProvider)
      news = ((NewsContentProvider) getContentProvider()).obtainFromCache(newsId);

    /* Then fallback to resolve from DB */
    if (news == null)
      return fNewsDao.load(newsId);

    return news;
  }
}
