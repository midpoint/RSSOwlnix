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
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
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
import org.rssowl.ui.internal.ai.AiSummaryService;
import org.rssowl.ui.internal.ai.AiSummaryService.AiSummaryException;
import org.rssowl.ui.internal.ai.AiTranslationService;
import org.rssowl.ui.internal.ai.AiTranslationService.Config;
import org.rssowl.ui.internal.util.LayoutUtils;

import java.lang.reflect.InvocationTargetException;
import java.net.URI;
import java.net.URISyntaxException;

/**
 * A {@link PreferencePage} to configure the AI service used to translate news
 * articles.
 *
 * @author RSSOwl Development Team
 */
public class AiTranslationPreferencePage extends PreferencePage implements IWorkbenchPreferencePage {

  /** ID of the Page */
  public static final String ID = "org.rssowl.ui.AiTranslationPreferences"; //$NON-NLS-1$

  private Button fEnabled;
  private Text fLanguage;
  private Button fUseSummaryApi;
  private Text fBaseUrl;
  private Text fApiKey;
  private Text fModel;
  private Spinner fTimeout;
  private Composite fCustomApiContainer;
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
    fTimeout = createSpinner(container, Messages.AiTranslationPreferencePage_TIMEOUT, 5, 600, 5);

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

    fUseSummaryApi.addSelectionListener(new SelectionAdapter() {
      @Override
      public void widgetSelected(SelectionEvent e) {
        updateCustomApiEnablement();
        validate();
      }
    });

    ModifyListener modifyListener = new ModifyListener() {
      @Override
      public void modifyText(ModifyEvent e) {
        validate();
      }
    };
    fLanguage.addModifyListener(modifyListener);
    fBaseUrl.addModifyListener(modifyListener);
    fModel.addModifyListener(modifyListener);
    fEnabled.addSelectionListener(new SelectionAdapter() {
      @Override
      public void widgetSelected(SelectionEvent e) {
        validate();
      }
    });

    load();
    updateCustomApiEnablement();

    applyDialogFont(container);
    validate();

    return container;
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

  private void updateCustomApiEnablement() {
    boolean enabled = !fUseSummaryApi.getSelection();
    if (fCustomApiContainer != null && !fCustomApiContainer.isDisposed()) {
      for (Control child : fCustomApiContainer.getChildren())
        child.setEnabled(enabled);
    }
  }

  private void load() {
    IPreferenceScope preferences = Owl.getPreferenceService().getGlobalScope();

    fEnabled.setSelection(preferences.getBoolean(DefaultPreferences.AI_TRANSLATE_ENABLED));
    fLanguage.setText(value(preferences.getString(DefaultPreferences.AI_TRANSLATE_LANGUAGE)));
    fUseSummaryApi.setSelection(preferences.getBoolean(DefaultPreferences.AI_TRANSLATE_USE_SUMMARY_API));
    fBaseUrl.setText(value(preferences.getString(DefaultPreferences.AI_TRANSLATE_BASE_URL)));
    fApiKey.setText(value(preferences.getString(DefaultPreferences.AI_TRANSLATE_API_KEY)));
    fModel.setText(value(preferences.getString(DefaultPreferences.AI_TRANSLATE_MODEL)));
    fTimeout.setSelection(preferences.getInteger(DefaultPreferences.AI_TRANSLATE_TIMEOUT));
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

    if (!fUseSummaryApi.getSelection()) {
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
    fUseSummaryApi.setSelection(defaultScope.getBoolean(DefaultPreferences.AI_TRANSLATE_USE_SUMMARY_API));
    fBaseUrl.setText(value(defaultScope.getString(DefaultPreferences.AI_TRANSLATE_BASE_URL)));
    fApiKey.setText(value(defaultScope.getString(DefaultPreferences.AI_TRANSLATE_API_KEY)));
    fModel.setText(value(defaultScope.getString(DefaultPreferences.AI_TRANSLATE_MODEL)));
    fTimeout.setSelection(defaultScope.getInteger(DefaultPreferences.AI_TRANSLATE_TIMEOUT));

    updateCustomApiEnablement();
    validate();
    super.performDefaults();
  }

  private void save() {
    IPreferenceScope preferences = Owl.getPreferenceService().getGlobalScope();

    preferences.putBoolean(DefaultPreferences.AI_TRANSLATE_ENABLED, fEnabled.getSelection());
    preferences.putString(DefaultPreferences.AI_TRANSLATE_LANGUAGE, fLanguage.getText().trim());
    preferences.putBoolean(DefaultPreferences.AI_TRANSLATE_USE_SUMMARY_API, fUseSummaryApi.getSelection());
    preferences.putString(DefaultPreferences.AI_TRANSLATE_BASE_URL, fBaseUrl.getText().trim());
    preferences.putString(DefaultPreferences.AI_TRANSLATE_API_KEY, fApiKey.getText().trim());
    preferences.putString(DefaultPreferences.AI_TRANSLATE_MODEL, fModel.getText().trim());
    preferences.putInteger(DefaultPreferences.AI_TRANSLATE_TIMEOUT, fTimeout.getSelection());
  }

  private void testConnection() {
    if (!computeValid()) {
      MessageDialog.openError(getShell(), Messages.AiTranslationPreferencePage_TEST, getErrorMessage());
      return;
    }

    final Config translationConfig = createConfig();
    final AiSummaryService.Config aiConfig = AiTranslationService.toAiConfig(translationConfig);
    final Throwable[] error = new Throwable[1];

    ProgressMonitorDialog dialog = new ProgressMonitorDialog(getShell());
    try {
      dialog.run(true, true, new IRunnableWithProgress() {
        @Override
        public void run(IProgressMonitor monitor) {
          monitor.beginTask(Messages.AiTranslationPreferencePage_TESTING, IProgressMonitor.UNKNOWN);
          try {
            AiSummaryService.test(aiConfig, monitor);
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
    config.language = fLanguage.getText().trim();
    config.useSummaryApi = fUseSummaryApi.getSelection();
    config.baseUrl = fBaseUrl.getText().trim();
    config.apiKey = fApiKey.getText().trim();
    config.model = fModel.getText().trim();
    config.timeoutSeconds = fTimeout.getSelection();
    return config;
  }
}
