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

package org.rssowl.ui.internal;

import org.eclipse.core.net.proxy.IProxyData;
import org.eclipse.core.net.proxy.IProxyService;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.SubMonitor;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.equinox.p2.core.IAgentLocation;
import org.eclipse.equinox.p2.core.IProvisioningAgent;
import org.eclipse.equinox.p2.engine.IProfile;
import org.eclipse.equinox.p2.engine.IProfileRegistry;
import org.eclipse.equinox.p2.engine.ProfileScope;
import org.eclipse.equinox.p2.engine.ProvisioningContext;
import org.eclipse.equinox.p2.metadata.IInstallableUnit;
import org.eclipse.equinox.p2.operations.ProvisioningJob;
import org.eclipse.equinox.p2.operations.ProvisioningSession;
import org.eclipse.equinox.p2.operations.UninstallOperation;
import org.eclipse.equinox.p2.operations.Update;
import org.eclipse.equinox.p2.operations.UpdateOperation;
import org.eclipse.equinox.p2.query.QueryUtil;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PlatformUI;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceReference;
import org.osgi.service.prefs.BackingStoreException;
import org.rssowl.core.Owl;
import org.rssowl.ui.internal.util.UpdateUtils;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Checks for new releases and installs them through p2. The update repository
 * is taken from the p2 repository that is published with every release.
 *
 * @author RSSOwl Development Team
 */
public class UpdateService {

  /* Allows pointing the updater at a mirror or at a test server. */
  private static final String BASE_URL = System.getProperty("rssowl.update.baseUrl", "https://github.com/midpoint/RSSOwlnix"); //$NON-NLS-1$ //$NON-NLS-2$

  private static final String RELEASES_LATEST_URL = BASE_URL + "/releases/latest"; //$NON-NLS-1$

  private static final String RELEASE_DOWNLOAD_URL = BASE_URL + "/releases/download/"; //$NON-NLS-1$

  private static final String REPOSITORY_ASSET = "rssowlnix-p2-repository.zip"; //$NON-NLS-1$

  private static final String P2_CORE_BUNDLE_ID = "org.eclipse.equinox.p2.core"; //$NON-NLS-1$

  private static final String PROFILE_INSTALL_FOLDER = "org.eclipse.equinox.p2.installFolder"; //$NON-NLS-1$

  private static final String DEFAULT_PROFILE_ID = "DefaultProfile"; //$NON-NLS-1$

  private static final String ENGINE_PREFERENCE_NODE = "org.eclipse.equinox.p2.engine"; //$NON-NLS-1$

  private static final String TRUST_ALWAYS_PREFERENCE = "trustAlways"; //$NON-NLS-1$

  /* The p2 UI bundles that older versions shipped with their own update menu. */
  private static final String[] LEGACY_UPDATE_UI_IDS = {
      "org.eclipse.equinox.p2.ui", //$NON-NLS-1$
      "org.eclipse.equinox.p2.ui.sdk", //$NON-NLS-1$
      "org.eclipse.equinox.p2.ui.sdk.scheduler", //$NON-NLS-1$
      "org.eclipse.equinox.p2.ui.importexport", //$NON-NLS-1$
      "org.eclipse.equinox.p2.updatechecker" //$NON-NLS-1$
  };

  private static final int CONNECT_TIMEOUT = 20000;

  private static final int READ_TIMEOUT = 60000;

  private static UpdateService fgInstance;

  private volatile boolean fChecking;

  /**
   * @return the shared instance of this service.
   */
  public static synchronized UpdateService getDefault() {
    if (fgInstance == null)
      fgInstance = new UpdateService();

    return fgInstance;
  }

  private UpdateService() {}

  /**
   * Checks for a new release in the background. When a new release is found it
   * is downloaded and installed right away. The user is asked before the
   * application restarts to finish the update.
   *
   * @param shell the shell to use for dialogs, may be <code>null</code>.
   * @param manual whether the check was started by the user. Failures and the
   * "up to date" message are only shown for manual checks.
   */
  public void checkForUpdates(final Shell shell, final boolean manual) {
    synchronized (this) {
      if (fChecking) {
        if (manual)
          showMessage(MessageDialog.INFORMATION, shell, Messages.UpdateService_TITLE, Messages.UpdateService_ALREADY_RUNNING);
        return;
      }
      fChecking = true;
    }

    Job job = new Job(Messages.UpdateService_CHECKING) {
      @Override
      protected IStatus run(IProgressMonitor monitor) {
        try {
          doCheckForUpdates(shell, manual, monitor);
        } catch (Exception e) {
          logError(e);
          if (manual)
            showMessage(MessageDialog.ERROR, shell, Messages.UpdateService_TITLE, NLS.bind(Messages.UpdateService_CHECK_FAILED, getMessage(e)));
        } finally {
          fChecking = false;
        }

        return Status.OK_STATUS;
      }
    };
    job.setUser(manual);
    job.setPriority(Job.LONG);
    job.schedule();
  }

  private void doCheckForUpdates(Shell shell, boolean manual, IProgressMonitor rawMonitor) throws Exception {
    SubMonitor monitor = SubMonitor.convert(rawMonitor, Messages.UpdateService_TITLE, 100);

    /* Find the latest release */
    monitor.subTask(Messages.UpdateService_CHECKING);
    String latestVersion = findLatestVersion();
    if (latestVersion == null)
      throw new IOException(Messages.UpdateService_NO_RELEASE_INFO);

    /* Compare with the installed version */
    String currentVersion = Owl.SPLASH_VERSION;
    if (!UpdateUtils.isNewer(currentVersion, latestVersion)) {
      if (manual)
        showMessage(MessageDialog.INFORMATION, shell, Messages.UpdateService_TITLE, NLS.bind(Messages.UpdateService_UP_TO_DATE, currentVersion));
      return;
    }

    IProvisioningAgent agent = getProvisioningAgent();
    if (agent == null)
      throw new IOException(Messages.UpdateService_P2_UNAVAILABLE);

    /* Download the repository and install the update */
    File repository = downloadRepository(latestVersion, monitor.newChild(75));
    boolean updated = installUpdate(agent, repository, monitor.newChild(20));

    if (updated) {
      final String version = latestVersion;
      runInUIThread(new Runnable() {
        @Override
        public void run() {
          Shell activeShell = OwlUI.getPrimaryShell();
          boolean restart = MessageDialog.openQuestion(activeShell, Messages.UpdateService_TITLE, NLS.bind(Messages.UpdateService_NEW_VERSION_INSTALLED, version) + "\n\n" + Messages.UpdateService_RESTART_NOW); //$NON-NLS-1$
          if (restart)
            PlatformUI.getWorkbench().restart();
        }
      });
    } else if (manual) {
      showMessage(MessageDialog.INFORMATION, shell, Messages.UpdateService_TITLE, NLS.bind(Messages.UpdateService_UP_TO_DATE, currentVersion));
    }
  }

  private String findLatestVersion() throws IOException {
    URLConnection connection = openConnection(new URL(RELEASES_LATEST_URL));
    if (!(connection instanceof HttpURLConnection))
      return null;

    HttpURLConnection httpConnection = (HttpURLConnection) connection;
    try {
      int responseCode = httpConnection.getResponseCode();
      if (responseCode != HttpURLConnection.HTTP_OK)
        throw new IOException("HTTP " + responseCode); //$NON-NLS-1$

      return UpdateUtils.releaseVersionFromUrl(httpConnection.getURL().toString());
    } finally {
      httpConnection.disconnect();
    }
  }

  private boolean installUpdate(IProvisioningAgent agent, File repository, SubMonitor monitor) throws Exception {
    IProfile profile = getProfile(agent);
    if (profile == null)
      return false;

    monitor.subTask(Messages.UpdateService_INSTALLING);

    /* The release artifacts are not signed; answer p2's trust question up front so the update runs unattended. */
    setTrustAlways(agent, profile.getProfileId());

    URI repositoryUri = repository.toURI();
    ProvisioningSession session = new ProvisioningSession(agent);
    UpdateOperation operation = new UpdateOperation(session);
    operation.setProfileId(profile.getProfileId());

    ProvisioningContext context = new ProvisioningContext(agent);
    context.setMetadataRepositories(new URI[] { repositoryUri });
    context.setArtifactRepositories(new URI[] { repositoryUri });
    operation.setProvisioningContext(context);

    IStatus resolution = operation.resolveModal(monitor.newChild(20));
    if (resolution.matches(IStatus.ERROR))
      throw new CoreException(resolution);

    Update[] updates = operation.getPossibleUpdates();
    if (updates == null || updates.length == 0)
      return false;

    ProvisioningJob job = operation.getProvisioningJob(monitor.newChild(5));
    if (job == null)
      return false;

    IStatus result = job.run(monitor.newChild(75));
    if (!result.isOK())
      throw new CoreException(result);

    removeLegacyUpdateUi(agent, profile.getProfileId(), monitor.newChild(10));

    return true;
  }

  private void setTrustAlways(IProvisioningAgent agent, String profileId) {
    IAgentLocation location = (IAgentLocation) agent.getService(IAgentLocation.class);
    if (location == null)
      return;

    IEclipsePreferences node = new ProfileScope(location, profileId).getNode(ENGINE_PREFERENCE_NODE);
    node.putBoolean(TRUST_ALWAYS_PREFERENCE, true);

    try {
      node.flush();
    } catch (BackingStoreException e) {
      logError(e);
    }
  }

  /*
   * Older versions shipped the provisioning UI bundle, which adds a second
   * "Check for Updates" entry to the Help menu. Once the update has been
   * installed the bundle is no longer part of the product, but p2 keeps it
   * installed unless it is removed explicitly.
   */
  private void removeLegacyUpdateUi(IProvisioningAgent agent, String profileId, SubMonitor monitor) {
    IProfileRegistry profileRegistry = (IProfileRegistry) agent.getService(IProfileRegistry.SERVICE_NAME);
    if (profileRegistry == null)
      return;

    IProfile profile = profileRegistry.getProfile(profileId);
    if (profile == null)
      return;

    List<IInstallableUnit> legacyUnits = new ArrayList<IInstallableUnit>();
    for (IInstallableUnit unit : profile.query(QueryUtil.createIUAnyQuery(), monitor.newChild(5))) {
      if (isLegacyUpdateUi(unit.getId()))
        legacyUnits.add(unit);
    }

    if (legacyUnits.isEmpty())
      return;

    try {
      UninstallOperation operation = new UninstallOperation(new ProvisioningSession(agent), legacyUnits);
      operation.setProfileId(profileId);

      IStatus resolution = operation.resolveModal(monitor.newChild(20));
      if (resolution.matches(IStatus.ERROR)) {
        logError(new CoreException(resolution));
        return;
      }

      ProvisioningJob job = operation.getProvisioningJob(monitor.newChild(5));
      if (job == null)
        return;

      IStatus result = job.run(monitor.newChild(70));
      if (!result.isOK())
        logError(new CoreException(result));
    } catch (Exception e) {
      logError(e);
    }
  }

  private boolean isLegacyUpdateUi(String id) {
    for (String legacyId : LEGACY_UPDATE_UI_IDS) {
      if (legacyId.equals(id))
        return true;
    }

    return false;
  }

  private IProfile getProfile(IProvisioningAgent agent) {
    IProfileRegistry profileRegistry = (IProfileRegistry) agent.getService(IProfileRegistry.SERVICE_NAME);
    if (profileRegistry == null)
      return null;

    IProfile profile = profileRegistry.getProfile(IProfileRegistry.SELF);
    if (profile != null)
      return profile;

    /* Fall back to the profile that belongs to the running installation */
    String installFolder = getCanonicalPath(Platform.getInstallLocation().getURL().getPath());
    for (IProfile candidate : profileRegistry.getProfiles()) {
      String folder = candidate.getProperty(PROFILE_INSTALL_FOLDER);
      if (folder != null && installFolder != null && installFolder.equals(getCanonicalPath(folder)))
        return candidate;
    }

    return profileRegistry.getProfile(DEFAULT_PROFILE_ID);
  }

  private String getCanonicalPath(String path) {
    try {
      return new File(path).getCanonicalPath();
    } catch (IOException e) {
      return path;
    }
  }

  private File downloadRepository(String version, SubMonitor monitor) throws IOException {
    monitor.subTask(Messages.UpdateService_DOWNLOADING);

    File updateDir = new File(Platform.getLocation().toFile(), "updates"); //$NON-NLS-1$
    delete(updateDir);

    if (!updateDir.mkdirs() && !updateDir.isDirectory())
      throw new IOException("Cannot create " + updateDir.getAbsolutePath()); //$NON-NLS-1$

    File archive = new File(updateDir, REPOSITORY_ASSET);
    URL url = new URL(RELEASE_DOWNLOAD_URL + "v" + version + "/" + REPOSITORY_ASSET); //$NON-NLS-1$ //$NON-NLS-2$
    URLConnection connection = openConnection(url);

    SubMonitor progress = monitor.newChild(100);
    int contentLength = connection.getContentLength();
    int lastPercent = 0;
    long total = 0;

    try (InputStream in = connection.getInputStream(); OutputStream out = new FileOutputStream(archive)) {
      byte[] buffer = new byte[64 * 1024];
      int read;
      while ((read = in.read(buffer)) != -1) {
        out.write(buffer, 0, read);
        total += read;

        if (contentLength > 0) {
          int percent = (int) (total * 100 / contentLength);
          if (percent > lastPercent) {
            progress.worked(percent - lastPercent);
            lastPercent = percent;
          }
        }
      }

      progress.done();
    }

    monitor.subTask(Messages.UpdateService_INSTALLING);
    File repository = new File(updateDir, "repository"); //$NON-NLS-1$
    extract(archive, repository);

    return repository;
  }

  private void extract(File archive, File targetDir) throws IOException {
    File canonicalTarget = targetDir.getCanonicalFile();
    if (!canonicalTarget.mkdirs() && !canonicalTarget.isDirectory())
      throw new IOException("Cannot create " + canonicalTarget.getAbsolutePath()); //$NON-NLS-1$

    String targetPath = canonicalTarget.getPath() + File.separator;

    try (ZipInputStream in = new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))) {
      ZipEntry entry;
      while ((entry = in.getNextEntry()) != null) {
        File file = new File(canonicalTarget, entry.getName());
        if (!file.getCanonicalPath().startsWith(targetPath))
          throw new IOException("Invalid entry " + entry.getName()); //$NON-NLS-1$

        if (entry.isDirectory()) {
          if (!file.mkdirs() && !file.isDirectory())
            throw new IOException("Cannot create " + file.getAbsolutePath()); //$NON-NLS-1$
        } else {
          File parent = file.getParentFile();
          if (parent != null && !parent.mkdirs() && !parent.isDirectory())
            throw new IOException("Cannot create " + parent.getAbsolutePath()); //$NON-NLS-1$

          try (OutputStream out = new FileOutputStream(file)) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1)
              out.write(buffer, 0, read);
          }
        }
      }
    }
  }

  private URLConnection openConnection(URL url) throws IOException {
    Proxy proxy = null;
    String proxyUser = null;
    String proxyPassword = null;

    try {
      IProxyService proxyService = PlatformUI.getWorkbench().getService(IProxyService.class);
      if (proxyService != null && proxyService.isProxiesEnabled()) {
        IProxyData[] proxyData = proxyService.getProxyDataForHost(url.getHost());
        for (IProxyData data : proxyData) {
          if (data != null && data.getHost() != null && data.getPort() > 0) {
            proxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress(data.getHost(), data.getPort()));
            proxyUser = data.getUserId();
            proxyPassword = data.getPassword();
            break;
          }
        }
      }
    } catch (Exception e) {
      /* Fall back to a direct connection */
    }

    URLConnection connection = proxy != null ? url.openConnection(proxy) : url.openConnection();
    connection.setConnectTimeout(CONNECT_TIMEOUT);
    connection.setReadTimeout(READ_TIMEOUT);
    connection.setRequestProperty("User-Agent", Owl.APPLICATION_NAME); //$NON-NLS-1$

    if (proxyUser != null) {
      String credentials = proxyUser + ":" + (proxyPassword != null ? proxyPassword : ""); //$NON-NLS-1$ //$NON-NLS-2$
      connection.setRequestProperty("Proxy-Authorization", "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8))); //$NON-NLS-1$ //$NON-NLS-2$
    }

    return connection;
  }

  private IProvisioningAgent getProvisioningAgent() {
    Bundle bundle = Platform.getBundle(P2_CORE_BUNDLE_ID);
    if (bundle == null)
      return null;

    try {
      if ((bundle.getState() & (Bundle.STARTING | Bundle.ACTIVE)) == 0)
        bundle.start();
    } catch (Exception e) {
      logError(e);
      return null;
    }

    BundleContext context = bundle.getBundleContext();
    if (context == null)
      return null;

    ServiceReference<?> reference = context.getServiceReference(IProvisioningAgent.SERVICE_NAME);
    if (reference == null)
      return null;

    return (IProvisioningAgent) context.getService(reference);
  }

  private void delete(File file) {
    if (file == null || !file.exists())
      return;

    File[] children = file.listFiles();
    if (children != null) {
      for (File child : children)
        delete(child);
    }

    file.delete();
  }

  private String getMessage(Throwable e) {
    if (e instanceof CoreException)
      return getMessage(((CoreException) e).getStatus());

    String message = e.getMessage();
    return message != null ? message : e.getClass().getSimpleName();
  }

  private String getMessage(IStatus status) {
    StringBuilder buffer = new StringBuilder();
    appendStatus(buffer, status);
    return buffer.toString();
  }

  private void appendStatus(StringBuilder buffer, IStatus status) {
    if (status == null || buffer.length() > 2000)
      return;

    String message = status.getMessage();
    if (message != null) {
      if (buffer.length() > 0)
        buffer.append('\n');
      buffer.append(message);
    }

    for (IStatus child : status.getChildren())
      appendStatus(buffer, child);
  }

  private void logError(Throwable e) {
    Activator activator = Activator.getDefault();
    if (activator != null)
      activator.getLog().log(new Status(IStatus.ERROR, Activator.PLUGIN_ID, Messages.UpdateService_UPDATE_ERROR, e));
  }

  private void showMessage(final int kind, final Shell shell, final String title, final String message) {
    runInUIThread(new Runnable() {
      @Override
      public void run() {
        Shell activeShell = shell != null && !shell.isDisposed() ? shell : OwlUI.getPrimaryShell();
        MessageDialog.open(kind, activeShell, title, message, 0);
      }
    });
  }

  private void runInUIThread(Runnable runnable) {
    Display display = Display.getDefault();
    if (display != null && !display.isDisposed())
      display.asyncExec(runnable);
  }
}
