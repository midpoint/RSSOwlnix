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
import org.rssowl.ui.internal.ai.AiSummaryService.Config;
import org.rssowl.ui.internal.util.LayoutUtils;

import java.lang.reflect.InvocationTargetException;
import java.net.URI;
import java.net.URISyntaxException;

/**
 * A {@link PreferencePage} to configure the AI service used to generate news
 * summaries.
 *
 * @author RSSOwl Development Team
 */
public class AiSummaryPreferencePage extends PreferencePage implements IWorkbenchPreferencePage {

  /** ID of the Page */
  public static final String ID = "org.rssowl.ui.AiSummaryPreferences"; //$NON-NLS-1$

  private Button fEnabled;
  private Text fBaseUrl;
  private Text fApiKey;
  private Text fModel;
  private Text fLanguage;
  private Spinner fMaxChars;
  private Spinner fTimeout;
  private Text fTemperature;
  private Button fFetchFullText;
  private Text fInstructions;
  private Button fTestButton;

  /** Leave for reflection */
  public AiSummaryPreferencePage() {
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
    description.setText(Messages.AiSummaryPreferencePage_DESCRIPTION);

    fEnabled = new Button(container, SWT.CHECK);
    fEnabled.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false, 2, 1));
    fEnabled.setText(Messages.AiSummaryPreferencePage_ENABLED);

    fBaseUrl = createText(container, Messages.AiSummaryPreferencePage_BASE_URL);
    fApiKey = createText(container, Messages.AiSummaryPreferencePage_API_KEY);
    fApiKey.setEchoChar('*');
    fModel = createText(container, Messages.AiSummaryPreferencePage_MODEL);
    fLanguage = createText(container, Messages.AiSummaryPreferencePage_LANGUAGE);

    fMaxChars = createSpinner(container, Messages.AiSummaryPreferencePage_MAX_CHARS, 500, 100000, 500);
    fTimeout = createSpinner(container, Messages.AiSummaryPreferencePage_TIMEOUT, 5, 600, 5);
    fTemperature = createText(container, Messages.AiSummaryPreferencePage_TEMPERATURE);

    fFetchFullText = new Button(container, SWT.CHECK);
    fFetchFullText.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false, 2, 1));
    fFetchFullText.setText(Messages.AiSummaryPreferencePage_FETCH_FULL_TEXT);

    Label instructionsLabel = new Label(container, SWT.NONE);
    instructionsLabel.setLayoutData(new GridData(SWT.BEGINNING, SWT.BEGINNING, false, false));
    instructionsLabel.setText(Messages.AiSummaryPreferencePage_INSTRUCTIONS);

    fInstructions = new Text(container, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.V_SCROLL);
    GridData instructionsData = new GridData(SWT.FILL, SWT.FILL, true, true);
    instructionsData.heightHint = 60;
    fInstructions.setLayoutData(instructionsData);

    fTestButton = new Button(container, SWT.PUSH);
    GridData testData = new GridData(SWT.BEGINNING, SWT.CENTER, false, false, 2, 1);
    fTestButton.setLayoutData(testData);
    fTestButton.setText(Messages.AiSummaryPreferencePage_TEST);
    fTestButton.addSelectionListener(new SelectionAdapter() {
      @Override
      public void widgetSelected(SelectionEvent e) {
        testConnection();
      }
    });

    ModifyListener modifyListener = new ModifyListener() {
      @Override
      public void modifyText(ModifyEvent e) {
        validate();
      }
    };
    fBaseUrl.addModifyListener(modifyListener);
    fApiKey.addModifyListener(modifyListener);
    fModel.addModifyListener(modifyListener);
    fTemperature.addModifyListener(modifyListener);
    fEnabled.addSelectionListener(new SelectionAdapter() {
      @Override
      public void widgetSelected(SelectionEvent e) {
        validate();
      }
    });

    load();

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

  private void load() {
    IPreferenceScope preferences = Owl.getPreferenceService().getGlobalScope();

    fEnabled.setSelection(preferences.getBoolean(DefaultPreferences.AI_SUMMARY_ENABLED));
    fBaseUrl.setText(value(preferences.getString(DefaultPreferences.AI_SUMMARY_BASE_URL)));
    fApiKey.setText(value(preferences.getString(DefaultPreferences.AI_SUMMARY_API_KEY)));
    fModel.setText(value(preferences.getString(DefaultPreferences.AI_SUMMARY_MODEL)));
    fLanguage.setText(value(preferences.getString(DefaultPreferences.AI_SUMMARY_LANGUAGE)));
    fMaxChars.setSelection(preferences.getInteger(DefaultPreferences.AI_SUMMARY_MAX_CHARS));
    fTimeout.setSelection(preferences.getInteger(DefaultPreferences.AI_SUMMARY_TIMEOUT));
    fTemperature.setText(value(preferences.getString(DefaultPreferences.AI_SUMMARY_TEMPERATURE)));
    fFetchFullText.setSelection(preferences.getBoolean(DefaultPreferences.AI_SUMMARY_FETCH_FULL_TEXT));
    fInstructions.setText(value(preferences.getString(DefaultPreferences.AI_SUMMARY_PROMPT)));
  }

  private static String value(String value) {
    return value != null ? value : ""; //$NON-NLS-1$
  }

  private boolean computeValid() {
    if (!fEnabled.getSelection())
      return true;

    if (!isValidUrl(fBaseUrl.getText())) {
      setErrorMessage(Messages.AiSummaryPreferencePage_INVALID_URL);
      return false;
    }

    if (!StringUtils.isSet(fModel.getText())) {
      setErrorMessage(Messages.AiSummaryPreferencePage_INVALID_MODEL);
      return false;
    }

    if (!isValidTemperature(fTemperature.getText())) {
      setErrorMessage(Messages.AiSummaryPreferencePage_INVALID_TEMPERATURE);
      return false;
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

  private static boolean isValidTemperature(String value) {
    try {
      double temperature = Double.parseDouble(value.trim());
      return temperature >= 0 && temperature <= 2;
    } catch (NumberFormatException e) {
      return false;
    }
  }

  private void save() {
    IPreferenceScope preferences = Owl.getPreferenceService().getGlobalScope();

    preferences.putBoolean(DefaultPreferences.AI_SUMMARY_ENABLED, fEnabled.getSelection());
    preferences.putString(DefaultPreferences.AI_SUMMARY_BASE_URL, fBaseUrl.getText().trim());
    preferences.putString(DefaultPreferences.AI_SUMMARY_API_KEY, fApiKey.getText().trim());
    preferences.putString(DefaultPreferences.AI_SUMMARY_MODEL, fModel.getText().trim());
    preferences.putString(DefaultPreferences.AI_SUMMARY_LANGUAGE, fLanguage.getText().trim());
    preferences.putInteger(DefaultPreferences.AI_SUMMARY_MAX_CHARS, fMaxChars.getSelection());
    preferences.putInteger(DefaultPreferences.AI_SUMMARY_TIMEOUT, fTimeout.getSelection());
    preferences.putString(DefaultPreferences.AI_SUMMARY_TEMPERATURE, normalizeTemperature(fTemperature.getText()));
    preferences.putBoolean(DefaultPreferences.AI_SUMMARY_FETCH_FULL_TEXT, fFetchFullText.getSelection());
    preferences.putString(DefaultPreferences.AI_SUMMARY_PROMPT, fInstructions.getText().trim());
  }

  private static String normalizeTemperature(String value) {
    try {
      return String.valueOf(Double.parseDouble(value.trim()));
    } catch (NumberFormatException e) {
      return "0.3"; //$NON-NLS-1$
    }
  }

  private void testConnection() {
    if (!computeValid()) {
      MessageDialog.openError(getShell(), Messages.AiSummaryPreferencePage_TEST, getErrorMessage());
      return;
    }

    final Config config = createConfig();
    final Throwable[] error = new Throwable[1];

    ProgressMonitorDialog dialog = new ProgressMonitorDialog(getShell());
    try {
      dialog.run(true, true, new IRunnableWithProgress() {
        @Override
        public void run(IProgressMonitor monitor) {
          monitor.beginTask(Messages.AiSummaryPreferencePage_TESTING, IProgressMonitor.UNKNOWN);
          try {
            AiSummaryService.test(config, monitor);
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
      MessageDialog.openError(getShell(), Messages.AiSummaryPreferencePage_TEST, NLS.bind(Messages.AiSummaryPreferencePage_TEST_FAILED, error[0].getMessage()));
    else
      MessageDialog.openInformation(getShell(), Messages.AiSummaryPreferencePage_TEST, Messages.AiSummaryPreferencePage_TEST_SUCCESS);
  }

  private Config createConfig() {
    Config config = new Config();
    config.enabled = true;
    config.baseUrl = fBaseUrl.getText().trim();
    config.apiKey = fApiKey.getText().trim();
    config.model = fModel.getText().trim();
    config.language = fLanguage.getText().trim();
    config.maxChars = fMaxChars.getSelection();
    config.timeoutSeconds = fTimeout.getSelection();
    config.temperature = Double.parseDouble(normalizeTemperature(fTemperature.getText()));
    config.fetchFullText = fFetchFullText.getSelection();
    config.instructions = fInstructions.getText().trim();
    return config;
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

    fEnabled.setSelection(defaultScope.getBoolean(DefaultPreferences.AI_SUMMARY_ENABLED));
    fBaseUrl.setText(value(defaultScope.getString(DefaultPreferences.AI_SUMMARY_BASE_URL)));
    fApiKey.setText(value(defaultScope.getString(DefaultPreferences.AI_SUMMARY_API_KEY)));
    fModel.setText(value(defaultScope.getString(DefaultPreferences.AI_SUMMARY_MODEL)));
    fLanguage.setText(value(defaultScope.getString(DefaultPreferences.AI_SUMMARY_LANGUAGE)));
    fMaxChars.setSelection(defaultScope.getInteger(DefaultPreferences.AI_SUMMARY_MAX_CHARS));
    fTimeout.setSelection(defaultScope.getInteger(DefaultPreferences.AI_SUMMARY_TIMEOUT));
    fTemperature.setText(value(defaultScope.getString(DefaultPreferences.AI_SUMMARY_TEMPERATURE)));
    fFetchFullText.setSelection(defaultScope.getBoolean(DefaultPreferences.AI_SUMMARY_FETCH_FULL_TEXT));
    fInstructions.setText(value(defaultScope.getString(DefaultPreferences.AI_SUMMARY_PROMPT)));

    validate();
    super.performDefaults();
  }
}