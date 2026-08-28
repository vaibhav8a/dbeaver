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
package org.jkiss.dbeaver.ext.oracle.ui.views;

import org.eclipse.jface.dialogs.IDialogPage;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.events.*;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.jkiss.code.NotNull;
import org.jkiss.code.Nullable;
import org.jkiss.dbeaver.ext.oracle.model.OracleConstants;
import org.jkiss.dbeaver.ext.oracle.model.auth.OracleAuthModelDatabaseNative;
import org.jkiss.dbeaver.ext.oracle.model.auth.OracleAuthOS;
import org.jkiss.dbeaver.ext.oracle.model.dict.OracleConnectionType;
import org.jkiss.dbeaver.ext.oracle.oci.OCIUtils;
import org.jkiss.dbeaver.ext.oracle.oci.OracleHomeDescriptor;
import org.jkiss.dbeaver.ext.oracle.ui.config.OracleLdapAuthConfigurator;
import org.jkiss.dbeaver.ext.oracle.ui.internal.OracleUIMessages;
import org.jkiss.dbeaver.model.DBConstants;
import org.jkiss.dbeaver.model.DBPDataSourceContainer;
import org.jkiss.dbeaver.model.connection.DBPConnectionConfiguration;
import org.jkiss.dbeaver.model.connection.DBPDriverConfigurationType;
import org.jkiss.dbeaver.registry.DBConnectionConstants;
import org.jkiss.dbeaver.runtime.DBWorkbench;
import org.jkiss.dbeaver.ui.IDialogPageProvider;
import org.jkiss.dbeaver.ui.UIUtils;
import org.jkiss.dbeaver.ui.controls.TextWithOpenFolder;
import org.jkiss.dbeaver.ui.dialogs.connection.ClientHomesSelector;
import org.jkiss.dbeaver.ui.dialogs.connection.ConnectionPageWithAuth;
import org.jkiss.dbeaver.ui.dialogs.connection.DriverPropertiesDialogPage;
import org.jkiss.utils.CommonUtils;

import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * OracleConnectionPage
 */
public class OracleConnectionPage extends ConnectionPageWithAuth implements IDialogPageProvider {

    private static final String LDAP_DEFAULT_PORT = "389";
    private Text hostText;
    private Text portText;
    private Combo sidServiceCombo;
    private Combo serviceNameCombo;
    private Combo tnsNameCombo;
    private Text ldapServerText;
    private Text ldapPortText;
    private Text ldapServiceAliasText;
    private Text ldapContextText;
	private CTabFolder connectionTypeFolder;
    private ClientHomesSelector oraHomeSelector;
    private Text connectionUrlText;

    private ControlsListener controlModifyListener;
    private OracleConstants.ConnectionType connectionType = OracleConstants.ConnectionType.BASIC;

    private TextWithOpenFolder tnsPathText;
    private OracleLdapAuthConfigurator ldapAuthConfigurator;

    private boolean activated = false;
    private final Image logoImage;

    public OracleConnectionPage() {
        logoImage = createImage("icons/oracle_logo.png"); //$NON-NLS-1
    }

    @Override
    public void dispose()
    {
        super.dispose();
        UIUtils.dispose(logoImage);
    }

    @Override
    public Image getImage() {
        return logoImage;
    }

    @Override
    public void createControl(Composite composite)
    {
        controlModifyListener = new ControlsListener();

        Composite addrGroup = new Composite(composite, SWT.NONE);
        addrGroup.setLayout(new GridLayout(1, false));
        addrGroup.setLayoutData(new GridData(GridData.FILL_BOTH));

        UIUtils.createControlLabel(addrGroup, OracleUIMessages.dialog_connection_connection_type_group);

        connectionTypeFolder = new CTabFolder(addrGroup, SWT.TOP | SWT.MULTI);
        connectionTypeFolder.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));

        createBasicConnectionControls(connectionTypeFolder);
		createTNSConnectionControls(connectionTypeFolder);
        createLDAPConnectionControls(connectionTypeFolder);
        createCustomConnectionControls(connectionTypeFolder);
        connectionTypeFolder.setSelection(connectionType.ordinal());
        connectionTypeFolder.addSelectionListener(new SelectionAdapter()
        {
            @Override
            public void widgetSelected(SelectionEvent e)
            {
                connectionType = (OracleConstants.ConnectionType) connectionTypeFolder.getSelection().getData();
                site.getActiveDataSource().getConnectionConfiguration().setProviderProperty(OracleConstants.PROP_CONNECTION_TYPE, connectionType.name());
                updateUI();
            }
        });

        createAuthPanel(addrGroup, 1);
        Composite bottomControls = UIUtils.createPlaceholder(addrGroup, 3);
        bottomControls.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));

        if (DBWorkbench.hasFeature(DBConnectionConstants.PRODUCT_FEATURE_ADVANCED_DATABASE_ADMINISTRATION)) {
            createClientHomeGroup(bottomControls);
        }

        createDriverPanel(addrGroup);
        setControl(addrGroup);
    }

    private void createBasicConnectionControls(CTabFolder protocolFolder)
    {
        CTabItem protocolTabBasic = new CTabItem(protocolFolder, SWT.NONE);
        protocolTabBasic.setText(OracleUIMessages.dialog_connection_basic_tab);
        protocolTabBasic.setData(OracleConstants.ConnectionType.BASIC);

        Composite targetContainer = new Composite(protocolFolder, SWT.NONE);
        targetContainer.setLayout(new GridLayout(5, false));
        targetContainer.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
        protocolTabBasic.setControl(targetContainer);

        Label hostLabel = UIUtils.createControlLabel(targetContainer, OracleUIMessages.dialog_connection_host);
        GridData gd = new GridData(GridData.HORIZONTAL_ALIGN_END);
        hostLabel.setLayoutData(gd);

        hostText = new Text(targetContainer, SWT.BORDER);
        gd = new GridData(GridData.FILL_HORIZONTAL);
        gd.horizontalSpan = 2;
        hostText.setLayoutData(gd);
        UIUtils.setDefaultTextControlWidthHint(hostText);
        hostText.addModifyListener(controlModifyListener);

        UIUtils.createControlLabel(targetContainer, OracleUIMessages.dialog_connection_port);

        portText = new Text(targetContainer, SWT.BORDER);
        gd = new GridData(GridData.VERTICAL_ALIGN_BEGINNING);
        gd.widthHint = UIUtils.getFontHeight(portText) * 5;
        portText.setLayoutData(gd);
        UIUtils.setDefaultTextControlWidthHint(portText);
        portText.addVerifyListener(UIUtils.getIntegerVerifyListener(Locale.getDefault()));
        portText.addModifyListener(controlModifyListener);

        UIUtils.createControlLabel(targetContainer, OracleUIMessages.dialog_connection_database);

        serviceNameCombo = new Combo(targetContainer, SWT.DROP_DOWN);
        gd = new GridData(GridData.FILL_HORIZONTAL);
        gd.horizontalSpan = 3;
        serviceNameCombo.setLayoutData(gd);
        UIUtils.setDefaultTextControlWidthHint(serviceNameCombo);
        serviceNameCombo.addModifyListener(controlModifyListener);

        sidServiceCombo = new Combo(targetContainer, SWT.DROP_DOWN | SWT.READ_ONLY);
        sidServiceCombo.add(OracleConnectionType.SID.getTitle());
        sidServiceCombo.add(OracleConnectionType.SERVICE.getTitle());
        sidServiceCombo.select(1);
        sidServiceCombo.addModifyListener(controlModifyListener);

    }

    private void createTNSConnectionControls(@NotNull CTabFolder protocolFolder) {
        CTabItem protocolTabTNS = new CTabItem(protocolFolder, SWT.NONE);
        protocolTabTNS.setText(OracleUIMessages.dialog_connection_tns_tab);
        protocolTabTNS.setData(OracleConstants.ConnectionType.TNS);

        Composite targetContainer = new Composite(protocolFolder, SWT.NONE);
        targetContainer.setLayout(new GridLayout(2, false));
        targetContainer.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
        protocolTabTNS.setControl(targetContainer);

        UIUtils.createControlLabel(targetContainer, "Network Alias");
        tnsNameCombo = new Combo(targetContainer, SWT.DROP_DOWN);
        tnsNameCombo.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
        tnsNameCombo.addModifyListener(controlModifyListener);

        UIUtils.createControlLabel(targetContainer, "TNS names path");
        tnsPathText = new TextWithOpenFolder(targetContainer, "Oracle TNS names path");
        tnsPathText.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
        tnsPathText.setToolTipText("Path to TNSNAMES.ora file");
        tnsPathText.getTextControl().addModifyListener(e -> {
            populateTnsNameCombo();
            updateUI();
        });
    }

    protected void createLDAPConnectionControls(@NotNull CTabFolder protocolFolder) {
        CTabItem protocolTabLdap = new CTabItem(protocolFolder, SWT.NONE);
        protocolTabLdap.setText(OracleUIMessages.dialog_connection_ldap_tab);
        protocolTabLdap.setData(OracleConstants.ConnectionType.LDAP);

        Composite targetContainer = new Composite(protocolFolder, SWT.NONE);
        targetContainer.setLayout(new GridLayout(2, false));
        targetContainer.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
        protocolTabLdap.setControl(targetContainer);

        UIUtils.createControlLabel(targetContainer, OracleUIMessages.dialog_connection_ldap_server);
        Composite serverContainer = UIUtils.createComposite(targetContainer, 3);
        serverContainer.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
        ldapServerText = new Text(serverContainer, SWT.BORDER);
        ldapServerText.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
        UIUtils.setDefaultTextControlWidthHint(ldapServerText);
        ldapServerText.addModifyListener(controlModifyListener);

        UIUtils.createControlLabel(serverContainer, OracleUIMessages.dialog_connection_port);
        ldapPortText = new Text(serverContainer, SWT.BORDER);
        GridData portData = new GridData(GridData.VERTICAL_ALIGN_BEGINNING);
        portData.widthHint = UIUtils.getFontHeight(ldapPortText) * 5;
        ldapPortText.setLayoutData(portData);
        ldapPortText.addVerifyListener(UIUtils.getIntegerVerifyListener(Locale.getDefault()));
        ldapPortText.addModifyListener(controlModifyListener);

        UIUtils.createControlLabel(targetContainer, OracleUIMessages.dialog_connection_ldap_service_alias);
        ldapServiceAliasText = new Text(targetContainer, SWT.BORDER);
        ldapServiceAliasText.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
        ldapServiceAliasText.addModifyListener(controlModifyListener);

        UIUtils.createControlLabel(targetContainer, OracleUIMessages.dialog_connection_ldap_context);
        ldapContextText = new Text(targetContainer, SWT.BORDER);
        ldapContextText.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
        ldapContextText.addModifyListener(controlModifyListener);

        createLDAPAuthControls(targetContainer);
    }

    protected void createLDAPAuthControls(@NotNull Composite parent) {
        ldapAuthConfigurator = new OracleLdapAuthConfigurator();
        ldapAuthConfigurator.createControl(parent, this::updateUI);
    }

    @NotNull
    private Collection<String> getAvailableServiceNames() {
        String tnsPath = tnsPathText.getText();
        if (!CommonUtils.isEmpty(tnsPath)) {
            File tnsFile = new File(tnsPath);
            if (tnsFile.exists()) {
                return OCIUtils.readTnsNames(tnsFile, false).keySet();
            }
            return Collections.emptyList();
        }
        String oraHome = oraHomeSelector == null ? null : oraHomeSelector.getSelectedHome();
        if (CommonUtils.isEmpty(oraHome)) {
            // check default oraHome before checking tnsAdmin
            File defaultOraHomePath = OCIUtils.getDefaultOraHomePath();
            if (defaultOraHomePath != null) {
                return OCIUtils.readTnsNames(defaultOraHomePath, false).keySet();
            }
            return OCIUtils.readTnsNames(null, true).keySet();
        } else {
            OracleHomeDescriptor home = OCIUtils.getOraHomeByName(oraHome);
            if (home != null) {
                return home.getOraServiceNames();
            } else {
                return OCIUtils.readTnsNames(new File(oraHome), true).keySet();
            }
        }
    }

    private void populateTnsNameCombo() {
        String oldText = tnsNameCombo.getText();
        tnsNameCombo.removeAll();
        Collection<String> serviceNames = getAvailableServiceNames();
        // check if network alias is one of available services
        String networkAlias = site.getActiveDataSource().getConnectionConfiguration().getDatabaseName();
        boolean aliasAmongServiceNames = Stream.of(serviceNames).anyMatch(sn -> sn.equals(networkAlias));
        if (serviceNames.isEmpty()) {
            tnsNameCombo.setEnabled(false);
        } else {
            tnsNameCombo.setEnabled(true);
            for (String alias : serviceNames) {
                tnsNameCombo.add(alias);
            }
            if (!oldText.isEmpty()) {
                UIUtils.setComboSelection(tnsNameCombo, oldText);
            } else if (aliasAmongServiceNames) {
                UIUtils.setComboSelection(tnsNameCombo, networkAlias);
            }
            if (tnsNameCombo.getSelectionIndex() < 0) {
                tnsNameCombo.select(0);
            }
        }
    }

    private void createCustomConnectionControls(@NotNull CTabFolder protocolFolder) {
        CTabItem protocolTabCustom = new CTabItem(protocolFolder, SWT.NONE);
        protocolTabCustom.setText(OracleUIMessages.dialog_connection_custom_tab);
        protocolTabCustom.setData(OracleConstants.ConnectionType.CUSTOM);

        Composite targetContainer = new Composite(protocolFolder, SWT.NONE);
        targetContainer.setLayout(new GridLayout(2, false));
        targetContainer.setLayoutData(new GridData(GridData.FILL_BOTH));
        protocolTabCustom.setControl(targetContainer);

        final Label urlLabel = UIUtils.createControlLabel(targetContainer, "JDBC URL Template"); //$NON-NLS-1$
        urlLabel.setLayoutData(new GridData(GridData.VERTICAL_ALIGN_BEGINNING));

        connectionUrlText = new Text(targetContainer, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.V_SCROLL);
        GridData gd = new GridData(GridData.FILL_BOTH);
        gd.widthHint = UIUtils.getFontHeight(connectionUrlText) * 30;
        gd.heightHint = UIUtils.getFontHeight(connectionUrlText) * 3;
        connectionUrlText.setLayoutData(gd);
        connectionUrlText.addModifyListener(controlModifyListener);
    }

    private void createClientHomeGroup(@NotNull Composite bottomControls) {
        oraHomeSelector = new ClientHomesSelector(bottomControls, OracleUIMessages.dialog_connection_ora_home) {
            @Override
            protected void handleHomeChange() {
                populateTnsNameCombo();
            }
        };
        GridData gd = new GridData(GridData.HORIZONTAL_ALIGN_BEGINNING);
        gd.widthHint = UIUtils.getFontHeight(bottomControls) * 30;
        oraHomeSelector.getPanel().setLayoutData(gd);

        Label ph = new Label(bottomControls, SWT.NONE);
        ph.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
    }

    @Override
    public boolean isComplete()
    {
        if (!super.isComplete()) {
            return false;
        }
//        if (isOCI && CommonUtils.isEmpty(oraHomeSelector.getSelectedHome())) {
//            return false;
//        }
        return switch (connectionType) {
            case BASIC -> !CommonUtils.isEmpty(serviceNameCombo.getText());
            case TNS -> !CommonUtils.isEmpty(tnsNameCombo.getText());
            case CUSTOM -> !CommonUtils.isEmpty(connectionUrlText.getText());
            case LDAP -> isLDAPTabComplete();
        };
    }

    protected boolean isLDAPTabComplete() {
        return CommonUtils.isNotEmpty(ldapServerText.getText()) &&
            CommonUtils.isNotEmpty(ldapServiceAliasText.getText()) &&
            CommonUtils.isNotEmpty(ldapContextText.getText()) &&
            (ldapAuthConfigurator == null || ldapAuthConfigurator.isComplete());
    }

    @Override
    protected boolean isCustomURL() {
        return this.connectionType == OracleConstants.ConnectionType.CUSTOM;
    }

    @Override
    public void loadSettings() {
        super.loadSettings();

        // Load values from new connection info
        DBPConnectionConfiguration connectionInfo = site.getActiveDataSource().getConnectionConfiguration();

        final String sidService = connectionInfo.getProviderProperty(OracleConstants.PROP_SID_SERVICE);
        if (sidService != null) {
            sidServiceCombo.setText(OracleConnectionType.valueOf(sidService).getTitle());
        }

        if (oraHomeSelector != null) {
            oraHomeSelector.populateHomes(site.getDriver(), connectionInfo.getClientHomeId(), site.isNew());
        }

        if (tnsNameCombo.getItemCount() == 0) {
            UIUtils.asyncExec(this::populateTnsNameCombo);
        }

        if (serviceNameCombo.getItemCount() == 0) {
            UIUtils.asyncExec(() -> {
                for (String alias : getAvailableServiceNames()) {
                    serviceNameCombo.add(alias);
                }
            });
        }

        String conTypeProperty = connectionInfo.getProviderProperty(OracleConstants.PROP_CONNECTION_TYPE);
        if (conTypeProperty != null) {
            connectionType = OracleConstants.ConnectionType.valueOf(CommonUtils.toString(conTypeProperty));
        } else {
            connectionType = OracleConstants.ConnectionType.BASIC;
        }
        connectionTypeFolder.setSelection(connectionType.ordinal());
        if (site.isNew() && CommonUtils.isEmpty(connectionInfo.getDatabaseName())) {
            hostText.setText(DBConstants.HOST_LOCALHOST);
        } else {
            hostText.setText(CommonUtils.notEmpty(connectionInfo.getHostName()));
        }
        if (!CommonUtils.isEmpty(connectionInfo.getHostPort())) {
            portText.setText(connectionInfo.getHostPort());
        } else {
            portText.setText(CommonUtils.notEmpty(site.getDriver().getDefaultPort()));
        }
        if (site.isNew() && CommonUtils.isEmpty(connectionInfo.getDatabaseName())) {
            serviceNameCombo.setText(CommonUtils.notEmpty(site.getDriver().getDefaultDatabase()));
        } else {
            serviceNameCombo.setText(CommonUtils.notEmpty(connectionInfo.getDatabaseName()));
        }
        if (connectionType == OracleConstants.ConnectionType.TNS) {
            tnsNameCombo.setText(CommonUtils.notEmpty(connectionInfo.getDatabaseName()));
            String tnsPathProperty = connectionInfo.getProviderProperty(OracleConstants.PROP_TNS_PATH);
            if (tnsPathProperty != null) {
                tnsPathText.setText(tnsPathProperty);
            }
        }
        loadLDAPSettings(site.getActiveDataSource(), connectionInfo);
        connectionUrlText.setText(CommonUtils.notEmpty(connectionInfo.getUrl()));
        activated = true;
        updateUI();
    }

    protected void loadLDAPSettings(
        @NotNull DBPDataSourceContainer dataSource,
        @NotNull DBPConnectionConfiguration connectionInfo
    ) {
        if (isLDAPConnectionType()) {
            ldapServerText.setText(CommonUtils.notEmpty(connectionInfo.getHostName()));
            ldapPortText.setText(CommonUtils.notEmpty(connectionInfo.getHostPort()));
            ldapServiceAliasText.setText(CommonUtils.notEmpty(connectionInfo.getDatabaseName()));
            ldapContextText.setText(CommonUtils.notEmpty(connectionInfo.getProviderProperty(OracleConstants.PROP_LDAP_CONTEXT)));
        } else if (site.isNew()) {
            ldapPortText.setText(LDAP_DEFAULT_PORT);
        }
        loadLDAPAuthSettings(dataSource);
    }

    protected void loadLDAPAuthSettings(@NotNull DBPDataSourceContainer dataSource) {
        ldapAuthConfigurator.loadSettings(dataSource);
    }

    @NotNull
    @Override
    protected String getDefaultAuthModelId(DBPDataSourceContainer dataSource) {
        // FIXME: left for backward compatibility. Replaced by auth model. Remove in future.
        if (CommonUtils.toBoolean(dataSource.getConnectionConfiguration().getProviderProperty(OracleConstants.OS_AUTH_PROP))) {
            return OracleAuthOS.ID;
        }
        return OracleAuthModelDatabaseNative.ID;
    }

    @Override
    public void saveSettings(@NotNull DBPDataSourceContainer dataSource) {
        DBPConnectionConfiguration connectionInfo = dataSource.getConnectionConfiguration();
        if (oraHomeSelector != null) {
            connectionInfo.setClientHomeId(oraHomeSelector.getSelectedHome());
        }

        connectionInfo.setProviderProperty(OracleConstants.PROP_CONNECTION_TYPE, connectionType.name());
        switch (connectionType) {
            case BASIC:
                connectionInfo.setHostName(hostText.getText().trim());
                connectionInfo.setHostPort(portText.getText().trim());
                connectionInfo.setDatabaseName(serviceNameCombo.getText().trim());
                connectionInfo.setConfigurationType(DBPDriverConfigurationType.MANUAL);
                break;
            case TNS:
                connectionInfo.setDatabaseName(tnsNameCombo.getText().trim());
                connectionInfo.setProviderProperty(OracleConstants.PROP_TNS_PATH, tnsPathText.getText().trim());
                connectionInfo.setConfigurationType(DBPDriverConfigurationType.MANUAL);
                break;
            case LDAP:
                saveLDAPSettings(connectionInfo);
                break;
            case CUSTOM:
                connectionInfo.setUrl(connectionUrlText.getText().trim());
                connectionInfo.setHostName(hostText.getText().trim());
                connectionInfo.setHostPort(portText.getText().trim());
                connectionInfo.setDatabaseName(serviceNameCombo.getText().trim());
                connectionInfo.setConfigurationType(DBPDriverConfigurationType.URL);
                break;
        }
        connectionInfo.setProviderProperty(OracleConstants.PROP_SID_SERVICE, OracleConnectionType.getTypeForTitle(sidServiceCombo.getText()).name());

        super.saveSettings(dataSource);
        if (isLDAPConnectionType()) {
            saveLDAPAuthSettings(dataSource);
        }
    }

    protected void saveLDAPSettings(@NotNull DBPConnectionConfiguration connectionInfo) {
        connectionInfo.setHostName(ldapServerText.getText().trim());
        connectionInfo.setHostPort(ldapPortText.getText().trim());
        connectionInfo.setDatabaseName(ldapServiceAliasText.getText().trim());
        connectionInfo.setProviderProperty(OracleConstants.PROP_LDAP_CONTEXT, ldapContextText.getText().trim());
        connectionInfo.setConfigurationType(DBPDriverConfigurationType.MANUAL);
    }

    protected void saveLDAPAuthSettings(@NotNull DBPDataSourceContainer dataSource) {
        ldapAuthConfigurator.saveSettings(dataSource);
        dataSource.getConnectionConfiguration().setAuthModelId(OracleAuthModelDatabaseNative.ID);
    }

    protected void updateUI() {
        updateLDAPUI();
        if (activated) {
            site.updateButtons();
        }
    }

    protected void updateLDAPUI() {
        Composite authPanel = getAuthPanelComposite();
        if (authPanel != null) {
            GridData layoutData = (GridData) authPanel.getLayoutData();
            boolean ldap = isLDAPConnectionType();
            authPanel.setVisible(!ldap);
            layoutData.exclude = ldap;
            authPanel.getParent().layout(true, true);
        }
    }

    protected boolean isLDAPConnectionType() {
        return connectionType == OracleConstants.ConnectionType.LDAP;
    }

    private class ControlsListener implements ModifyListener, SelectionListener {
        @Override
        public void modifyText(@NotNull ModifyEvent e) {
            updateUI();
        }

        @Override
        public void widgetSelected(@NotNull SelectionEvent e) {
            updateUI();
        }

        @Override
        public void widgetDefaultSelected(@NotNull SelectionEvent e) {
            updateUI();
        }
    }

    @Nullable
    @Override
    public IDialogPage[] getDialogPages(boolean extrasOnly, boolean forceCreate) {
        return new IDialogPage[] {
            new OracleConnectionExtraPage(),
            new DriverPropertiesDialogPage(this),
        };
    }

}
