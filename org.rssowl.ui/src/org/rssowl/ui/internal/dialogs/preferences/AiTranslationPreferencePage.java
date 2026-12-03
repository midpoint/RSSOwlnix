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

package org.rssowl.ui.internal.dialogs.preferences;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.operation.IRunnableWithProgress;
import org.eclipse.jface.preference.PreferencePage;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.ModifyEvent;
import org.eclipse.swt.events.ModifyListener;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.rssowl.core.Owl;
import org.rssowl.core.internal.persist.pref.DefaultPreferences;
import org.rssowl.core.persist.pref.IPreferenceScope;
import org.rssowl.core.util.StringUtils;
import org.rssowl.ui.internal.OwlUI;
import org.rssowl.ui.internal.ai.AiSummaryService.AiSummaryException;
import org.rssowl.ui.internal.ai.AiTranslationService;
import org.rssowl.ui.internal.ai.AiTranslationService.Config;
import org.rssowl.ui.internal.util.LayoutUtils;

import java.lang.reflect.InvocationTargetException;
import java.net.URI;
import java.net.URISyntaxException;

/**
 * A {@link PreferencePage} to configure the service used to translate news
 * articles and how the translation is displayed.
 *
 * @author RSSOwl Development Team
 */
public class AiTranslationPreferencePage extends PreferencePage implements IWorkbenchPreferencePage {

  /** ID of the Page */
  public static final String ID = "org.rssowl.ui.AiTranslationPreferences"; //$NON-NLS-1$

  private Button fEnabled;
  private Button fEngineAi;
  private Button fEngineDeepLX;
  private Text fLanguage;
  private Button fDisplayBelow;
  private Button fDisplayOnly;
  private Button fUseSummaryApi;
  private Text fBaseUrl;
  private Text fApiKey;
  private Text fModel;
  private Composite fCustomApiContainer;
  private Text fDeepLXUrl;
  private Text fDeepLXKey;
  private Composite fDeepLXContainer;
  private Spinner fTimeout;
  private Button fTestButton;

  /** Leave for reflection */
  public AiTranslationPreferencePage() {
    setImageDescriptor(OwlUI.getImageDescriptor("icons/elcl16/preferences.gif")); //$NON-NLS-1$
  }

  /*
   * @see org.eclipse.ui.IWorkbenchPreferencePage#init(org.eclipse.ui.IWorkbench)
   */
  @Override
  public void init(IWorkbench workbench) {
    // Nothing to initialize
  }

  /*
   * @see org.eclipse.jface.preference.PreferencePage#createContents(org.eclipse.swt.widgets.Composite)
   */
  @Override
  protected Control createContents(Composite parent) {
    Composite container = new Composite(parent, SWT.NONE);
    container.setLayout(LayoutUtils.createGridLayout(2, 0, 0));
    container.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
    container.setFont(parent.getFont());

    Label description = new Label(container, SWT.WRAP);
    GridData descriptionData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
    descriptionData.widthHint = 440;
    description.setLayoutData(descriptionData);
    description.setText(Messages.AiTranslationPreferencePage_DESCRIPTION);

    fEnabled = new Button(container, SWT.CHECK);
    fEnabled.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false, 2, 1));
    fEnabled.setText(Messages.AiTranslationPreferencePage_ENABLED);

    fLanguage = createText(container, Messages.AiTranslationPreferencePage_LANGUAGE);
    fLanguage.setMessage(Messages.AiTranslationPreferencePage_LANGUAGE_HINT);

    /* Engine */
    Group engineGroup = createGroup(container, Messages.AiTranslationPreferencePage_ENGINE_GROUP, 2);
    fEngineAi = createRadio(engineGroup, Messages.AiTranslationPreferencePage_ENGINE_AI);
    fEngineDeepLX = createRadio(engineGroup, Messages.AiTranslationPreferencePage_ENGINE_DEEPLX);

    /* AI settings */
    fUseSummaryApi = new Button(container, SWT.CHECK);
    fUseSummaryApi.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false, 2, 1));
    fUseSummaryApi.setText(Messages.AiTranslationPreferencePage_USE_SUMMARY_API);

    fCustomApiContainer = new Composite(container, SWT.NONE);
    fCustomApiContainer.setLayout(LayoutUtils.createGridLayout(2, 0, 0));
    fCustomApiContainer.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, false, 2, 1));

    fBaseUrl = createText(fCustomApiContainer, Messages.AiTranslationPreferencePage_BASE_URL);
    fApiKey = createText(fCustomApiContainer, Messages.AiTranslationPreferencePage_API_KEY);
    fApiKey.setEchoChar('*');
    fModel = createText(fCustomApiContainer, Messages.AiTranslationPreferencePage_MODEL);

    /* DeepLX settings */
    fDeepLXContainer = new Composite(container, SWT.NONE);
    fDeepLXContainer.setLayout(LayoutUtils.createGridLayout(2, 0, 0));
    fDeepLXContainer.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, false, 2, 1));

    fDeepLXUrl = createText(fDeepLXContainer, Messages.AiTranslationPreferencePage_DEEPLX_URL);
    fDeepLXUrl.setMessage(Messages.AiTranslationPreferencePage_DEEPLX_URL_HINT);
    fDeepLXKey = createText(fDeepLXContainer, Messages.AiTranslationPreferencePage_DEEPLX_KEY);
    fDeepLXKey.setEchoChar('*');

    fTimeout = createSpinner(container, Messages.AiTranslationPreferencePage_TIMEOUT, 5, 600, 5);

    /* Display */
    Group displayGroup = createGroup(container, Messages.AiTranslationPreferencePage_DISPLAY_GROUP, 2);
    fDisplayBelow = createRadio(displayGroup, Messages.AiTranslationPreferencePage_DISPLAY_BELOW);
    fDisplayOnly = createRadio(displayGroup, Messages.AiTranslationPreferencePage_DISPLAY_ONLY);

    fTestButton = new Button(container, SWT.PUSH);
    GridData testData = new GridData(SWT.BEGINNING, SWT.CENTER, false, false, 2, 1);
    fTestButton.setLayoutData(testData);
    fTestButton.setText(Messages.AiTranslationPreferencePage_TEST);
    fTestButton.addSelectionListener(new SelectionAdapter() {
      @Override
      public void widgetSelected(SelectionEvent e) {
        testConnection();
      }
    });

    SelectionAdapter enablementListener = new SelectionAdapter() {
      @Override
      public void widgetSelected(SelectionEvent e) {
        updateEnablement();
        validate();
      }
    };
    fUseSummaryApi.addSelectionListener(enablementListener);
    fEngineAi.addSelectionListener(enablementListener);
    fEngineDeepLX.addSelectionListener(enablementListener);
    fEnabled.addSelectionListener(enablementListener);

    ModifyListener modifyListener = new ModifyListener() {
      @Override
      public void modifyText(ModifyEvent e) {
        validate();
      }
    };
    fLanguage.addModifyListener(modifyListener);
    fBaseUrl.addModifyListener(modifyListener);
    fModel.addModifyListener(modifyListener);
    fDeepLXUrl.addModifyListener(modifyListener);

    load();
    updateEnablement();

    applyDialogFont(container);
    validate();

    return container;
  }

  private Group createGroup(Composite parent, String labelText, int columns) {
    Group group = new Group(parent, SWT.NONE);
    group.setText(labelText);
    group.setLayout(new GridLayout(columns, false));
    group.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
    return group;
  }

  private Button createRadio(Composite parent, String labelText) {
    Button button = new Button(parent, SWT.RADIO);
    button.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false));
    button.setText(labelText);
    return button;
  }

  private Text createText(Composite parent, String labelText) {
    Label label = new Label(parent, SWT.NONE);
    label.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false));
    label.setText(labelText);

    Text text = new Text(parent, SWT.BORDER | SWT.SINGLE);
    text.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
    return text;
  }

  private Spinner createSpinner(Composite parent, String labelText, int min, int max, int increment) {
    Label label = new Label(parent, SWT.NONE);
    label.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false));
    label.setText(labelText);

    Spinner spinner = new Spinner(parent, SWT.BORDER);
    spinner.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false));
    spinner.setMinimum(min);
    spinner.setMaximum(max);
    spinner.setIncrement(increment);
    spinner.setPageIncrement(increment * 10);
    return spinner;
  }

  private boolean isDeepLX() {
    return fEngineDeepLX.getSelection();
  }

  private void updateEnablement() {
    boolean deepLX = isDeepLX();
    setChildEnablement(fDeepLXContainer, deepLX && fEnabled.getSelection());
    setChildEnablement(fCustomApiContainer, !deepLX && !fUseSummaryApi.getSelection() && fEnabled.getSelection());
    fUseSummaryApi.setEnabled(!deepLX && fEnabled.getSelection());
    fEngineAi.setEnabled(fEnabled.getSelection());
    fEngineDeepLX.setEnabled(fEnabled.getSelection());
    fLanguage.setEnabled(fEnabled.getSelection());
    fDisplayBelow.setEnabled(fEnabled.getSelection());
    fDisplayOnly.setEnabled(fEnabled.getSelection());
    fTimeout.setEnabled(fEnabled.getSelection());
  }

  private static void setChildEnablement(Composite container, boolean enabled) {
    if (container != null && !container.isDisposed()) {
      for (Control child : container.getChildren())
        child.setEnabled(enabled);
    }
  }

  private void load() {
    IPreferenceScope preferences = Owl.getPreferenceService().getGlobalScope();

    fEnabled.setSelection(preferences.getBoolean(DefaultPreferences.AI_TRANSLATE_ENABLED));
    fLanguage.setText(value(preferences.getString(DefaultPreferences.AI_TRANSLATE_LANGUAGE)));

    if (preferences.getInteger(DefaultPreferences.AI_TRANSLATE_ENGINE) == AiTranslationService.ENGINE_DEEPLX)
      fEngineDeepLX.setSelection(true);
    else
      fEngineAi.setSelection(true);

    fUseSummaryApi.setSelection(preferences.getBoolean(DefaultPreferences.AI_TRANSLATE_USE_SUMMARY_API));
    fBaseUrl.setText(value(preferences.getString(DefaultPreferences.AI_TRANSLATE_BASE_URL)));
    fApiKey.setText(value(preferences.getString(DefaultPreferences.AI_TRANSLATE_API_KEY)));
    fModel.setText(value(preferences.getString(DefaultPreferences.AI_TRANSLATE_MODEL)));
    fDeepLXUrl.setText(value(preferences.getString(DefaultPreferences.AI_TRANSLATE_DEEPLX_URL)));
    fDeepLXKey.setText(value(preferences.getString(DefaultPreferences.AI_TRANSLATE_DEEPLX_KEY)));
    fTimeout.setSelection(preferences.getInteger(DefaultPreferences.AI_TRANSLATE_TIMEOUT));

    if (preferences.getInteger(DefaultPreferences.AI_TRANSLATE_DISPLAY) == AiTranslationService.DISPLAY_TRANSLATION_ONLY)
      fDisplayOnly.setSelection(true);
    else
      fDisplayBelow.setSelection(true);
  }

  private static String value(String value) {
    return value != null ? value : ""; //$NON-NLS-1$
  }

  private boolean computeValid() {
    if (!fEnabled.getSelection())
      return true;

    if (!StringUtils.isSet(fLanguage.getText())) {
      setErrorMessage(Messages.AiTranslationPreferencePage_INVALID_LANGUAGE);
      return false;
    }

    if (isDeepLX()) {
      if (!isValidUrl(fDeepLXUrl.getText())) {
        setErrorMessage(Messages.AiSummaryPreferencePage_INVALID_URL);
        return false;
      }
    } else if (!fUseSummaryApi.getSelection()) {
      if (!isValidUrl(fBaseUrl.getText())) {
        setErrorMessage(Messages.AiSummaryPreferencePage_INVALID_URL);
        return false;
      }

      if (!StringUtils.isSet(fModel.getText())) {
        setErrorMessage(Messages.AiSummaryPreferencePage_INVALID_MODEL);
        return false;
      }
    }

    setErrorMessage(null);
    return true;
  }

  private void validate() {
    setValid(computeValid());
  }

  private static boolean isValidUrl(String value) {
    if (!StringUtils.isSet(value))
      return false;

    try {
      URI uri = new URI(value.trim());
      String scheme = uri.getScheme();
      return uri.isAbsolute() && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) && StringUtils.isSet(uri.getHost()); //$NON-NLS-1$ //$NON-NLS-2$
    } catch (URISyntaxException e) {
      return false;
    }
  }

  /*
   * @see org.eclipse.jface.preference.PreferencePage#performOk()
   */
  @Override
  public boolean performOk() {
    if (!computeValid())
      return false;

    save();
    return super.performOk();
  }

  /*
   * @see org.eclipse.jface.preference.PreferencePage#performApply()
   */
  @Override
  protected void performApply() {
    if (computeValid()) {
      save();
      super.performApply();
    }
  }

  /*
   * @see org.eclipse.jface.preference.PreferencePage#performDefaults()
   */
  @Override
  protected void performDefaults() {
    IPreferenceScope defaultScope = Owl.getPreferenceService().getDefaultScope();

    fEnabled.setSelection(defaultScope.getBoolean(DefaultPreferences.AI_TRANSLATE_ENABLED));
    fLanguage.setText(value(defaultScope.getString(DefaultPreferences.AI_TRANSLATE_LANGUAGE)));

    if (defaultScope.getInteger(DefaultPreferences.AI_TRANSLATE_ENGINE) == AiTranslationService.ENGINE_DEEPLX)
      fEngineDeepLX.setSelection(true);
    else
      fEngineAi.setSelection(true);

    fUseSummaryApi.setSelection(defaultScope.getBoolean(DefaultPreferences.AI_TRANSLATE_USE_SUMMARY_API));
    fBaseUrl.setText(value(defaultScope.getString(DefaultPreferences.AI_TRANSLATE_BASE_URL)));
    fApiKey.setText(value(defaultScope.getString(DefaultPreferences.AI_TRANSLATE_API_KEY)));
    fModel.setText(value(defaultScope.getString(DefaultPreferences.AI_TRANSLATE_MODEL)));
    fDeepLXUrl.setText(value(defaultScope.getString(DefaultPreferences.AI_TRANSLATE_DEEPLX_URL)));
    fDeepLXKey.setText(value(defaultScope.getString(DefaultPreferences.AI_TRANSLATE_DEEPLX_KEY)));
    fTimeout.setSelection(defaultScope.getInteger(DefaultPreferences.AI_TRANSLATE_TIMEOUT));

    if (defaultScope.getInteger(DefaultPreferences.AI_TRANSLATE_DISPLAY) == AiTranslationService.DISPLAY_TRANSLATION_ONLY)
      fDisplayOnly.setSelection(true);
    else
      fDisplayBelow.setSelection(true);

    updateEnablement();
    validate();
    super.performDefaults();
  }

  private void save() {
    IPreferenceScope preferences = Owl.getPreferenceService().getGlobalScope();

    preferences.putBoolean(DefaultPreferences.AI_TRANSLATE_ENABLED, fEnabled.getSelection());
    preferences.putString(DefaultPreferences.AI_TRANSLATE_LANGUAGE, fLanguage.getText().trim());
    preferences.putInteger(DefaultPreferences.AI_TRANSLATE_ENGINE, isDeepLX() ? AiTranslationService.ENGINE_DEEPLX : AiTranslationService.ENGINE_AI);
    preferences.putBoolean(DefaultPreferences.AI_TRANSLATE_USE_SUMMARY_API, fUseSummaryApi.getSelection());
    preferences.putString(DefaultPreferences.AI_TRANSLATE_BASE_URL, fBaseUrl.getText().trim());
    preferences.putString(DefaultPreferences.AI_TRANSLATE_API_KEY, fApiKey.getText().trim());
    preferences.putString(DefaultPreferences.AI_TRANSLATE_MODEL, fModel.getText().trim());
    preferences.putString(DefaultPreferences.AI_TRANSLATE_DEEPLX_URL, fDeepLXUrl.getText().trim());
    preferences.putString(DefaultPreferences.AI_TRANSLATE_DEEPLX_KEY, fDeepLXKey.getText().trim());
    preferences.putInteger(DefaultPreferences.AI_TRANSLATE_TIMEOUT, fTimeout.getSelection());
    preferences.putInteger(DefaultPreferences.AI_TRANSLATE_DISPLAY,
        fDisplayOnly.getSelection() ? AiTranslationService.DISPLAY_TRANSLATION_ONLY : AiTranslationService.DISPLAY_BELOW_ORIGINAL);
  }

  private void testConnection() {
    if (!computeValid()) {
      MessageDialog.openError(getShell(), Messages.AiTranslationPreferencePage_TEST, getErrorMessage());
      return;
    }

    final Config translationConfig = createConfig();
    final Throwable[] error = new Throwable[1];

    ProgressMonitorDialog dialog = new ProgressMonitorDialog(getShell());
    try {
      dialog.run(true, true, new IRunnableWithProgress() {
        @Override
        public void run(IProgressMonitor monitor) {
          monitor.beginTask(Messages.AiTranslationPreferencePage_TESTING, IProgressMonitor.UNKNOWN);
          try {
            AiTranslationService.test(translationConfig, monitor);
          } catch (AiSummaryException e) {
            error[0] = e;
          } catch (RuntimeException e) {
            error[0] = e;
          } finally {
            monitor.done();
          }
        }
      });
    } catch (InvocationTargetException e) {
      error[0] = e.getCause() != null ? e.getCause() : e;
    } catch (InterruptedException e) {
      return;
    }

    if (error[0] != null)
      MessageDialog.openError(getShell(), Messages.AiTranslationPreferencePage_TEST, NLS.bind(Messages.AiSummaryPreferencePage_TEST_FAILED, error[0].getMessage()));
    else
      MessageDialog.openInformation(getShell(), Messages.AiTranslationPreferencePage_TEST, Messages.AiSummaryPreferencePage_TEST_SUCCESS);
  }

  private Config createConfig() {
    Config config = new Config();
    config.enabled = true;
    config.engine = isDeepLX() ? AiTranslationService.ENGINE_DEEPLX : AiTranslationService.ENGINE_AI;
    config.language = fLanguage.getText().trim();
    config.useSummaryApi = fUseSummaryApi.getSelection();
    config.baseUrl = isDeepLX() ? fDeepLXUrl.getText().trim() : fBaseUrl.getText().trim();
    config.apiKey = isDeepLX() ? fDeepLXKey.getText().trim() : fApiKey.getText().trim();
    config.model = fModel.getText().trim();
    config.timeoutSeconds = fTimeout.getSelection();
    return config;
  }
}
