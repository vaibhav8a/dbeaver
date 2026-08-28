/*
 * DBeaver - Universal Database Manager
 * Copyright (C) 2010-2026 DBeaver Corp and others
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jkiss.dbeaver.ext.oracle.ui.config;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.forms.widgets.ExpandableComposite;
import org.jkiss.code.NotNull;
import org.jkiss.code.Nullable;
import org.jkiss.dbeaver.ext.oracle.model.OracleConstants;
import org.jkiss.dbeaver.ext.oracle.ui.internal.OracleUIMessages;
import org.jkiss.dbeaver.model.DBPDataSourceContainer;
import org.jkiss.dbeaver.model.access.DBAAuthModel;
import org.jkiss.dbeaver.model.connection.DBPConnectionConfiguration;
import org.jkiss.dbeaver.ui.UIUtils;
import org.jkiss.utils.CommonUtils;

import java.util.LinkedHashMap;
import java.util.Map;

public class OracleLdapAuthConfigurator extends OracleAuthDatabaseNativeConfigurator {
    protected ExpandableComposite additionalSettings;
    private Text principalText;
    private Text credentialsText;

    public void createControl(@NotNull Composite parent, @NotNull Runnable propertyChangeListener) {
        createControl(parent, null, propertyChangeListener);
    }

    @Override
    public void createControl(
        @NotNull Composite parent,
        @Nullable DBAAuthModel<?> object,
        @NotNull Runnable propertyChangeListener
    ) {
        principalText = UIUtils.createLabelText(
            parent,
            OracleUIMessages.model_ldap_principal_label,
            OracleUIMessages.model_ldap_principal_message,
            SWT.BORDER
        );
        principalText.setToolTipText(OracleUIMessages.model_ldap_principal_tip);
        principalText.addModifyListener(e -> propertyChangeListener.run());

        credentialsText = UIUtils.createLabelText(
            parent,
            OracleUIMessages.model_ldap_credentials_label,
            OracleUIMessages.model_ldap_credentials_message,
            SWT.BORDER | SWT.PASSWORD
        );
        credentialsText.setToolTipText(OracleUIMessages.model_ldap_credentials_tip);
        credentialsText.addModifyListener(e -> propertyChangeListener.run());

        additionalSettings = UIUtils.createExpandableCompositeWithSeparator(
            parent,
            SWT.NONE,
            ExpandableComposite.TWISTIE | ExpandableComposite.COMPACT
        );
        additionalSettings.setText(OracleUIMessages.model_ldap_additional_settings);
        GridData additionalSettingsData = new GridData(SWT.FILL, SWT.TOP, true, false);
        additionalSettingsData.horizontalSpan = 2;
        additionalSettings.setLayoutData(additionalSettingsData);

        Composite additionalSettingsClient = new Composite(additionalSettings, SWT.NONE);
        additionalSettingsClient.setLayout(new GridLayout(2, false));
        createAdditionalSettingsControls(additionalSettingsClient, object, propertyChangeListener);
        additionalSettings.setClient(additionalSettingsClient);
        additionalSettings.setExpanded(false);
    }

    protected void createAdditionalSettingsControls(
        @NotNull Composite parent,
        @Nullable DBAAuthModel<?> object,
        @NotNull Runnable propertyChangeListener
    ) {
        super.createControl(parent, object, propertyChangeListener);
    }

    @Override
    public void loadSettings(@NotNull DBPDataSourceContainer dataSource) {
        super.loadSettings(dataSource);
        DBPConnectionConfiguration configuration = dataSource.getConnectionConfiguration();
        principalText.setText(CommonUtils.notEmpty(configuration.getAuthProperty(OracleConstants.AUTH_PROP_LDAP_PRINCIPAL)));
        credentialsText.setText(CommonUtils.notEmpty(configuration.getAuthProperty(OracleConstants.AUTH_PROP_LDAP_CREDENTIALS)));
        additionalSettings.setExpanded(hasAdditionalSettings(configuration));
    }

    protected boolean hasAdditionalSettings(@NotNull DBPConnectionConfiguration configuration) {
        return CommonUtils.isNotEmpty(configuration.getUserName()) ||
            CommonUtils.isNotEmpty(configuration.getUserPassword()) ||
            CommonUtils.isNotEmpty(configuration.getAuthProperty(OracleConstants.PROP_AUTH_LOGON_AS)) ||
            CommonUtils.isNotEmpty(configuration.getProviderProperty(OracleConstants.PROP_INTERNAL_LOGON));
    }

    @Override
    public void saveSettings(@NotNull DBPDataSourceContainer dataSource) {
        super.saveSettings(dataSource);

        DBPConnectionConfiguration configuration = dataSource.getConnectionConfiguration();
        Map<String, String> authProperties = new LinkedHashMap<>(configuration.getAuthProperties());
        updateAuthProperty(authProperties, OracleConstants.AUTH_PROP_LDAP_PRINCIPAL, CommonUtils.trim(principalText.getText()));
        updateAuthProperty(authProperties, OracleConstants.AUTH_PROP_LDAP_CREDENTIALS, credentialsText.getText());
        saveAdditionalSettings(authProperties);
        configuration.setAuthProperties(authProperties);
    }

    protected void saveAdditionalSettings(@NotNull Map<String, String> authProperties) {
    }

    private static void updateAuthProperty(
        @NotNull Map<String, String> authProperties,
        @NotNull String key,
        @Nullable String value
    ) {
        authProperties.remove(key);
        if (CommonUtils.isNotEmpty(value)) {
            authProperties.put(key, value);
        }
    }
}
