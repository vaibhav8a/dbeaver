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
package org.jkiss.dbeaver.ext.oracle;

import org.jkiss.code.NotNull;
import org.jkiss.dbeaver.DBException;
import org.jkiss.dbeaver.ext.oracle.model.OracleConstants;
import org.jkiss.dbeaver.model.connection.DBPConnectionConfiguration;
import org.jkiss.utils.CommonUtils;

public class OracleLdapConnectionURLBuilder {
    private static final String JDBC_URL_PREFIX = "jdbc:oracle:thin:@";
    private static final String LDAP_URL_PREFIX = "ldap://";

    @NotNull
    public String build(@NotNull DBPConnectionConfiguration configuration) throws DBException {
        String server = CommonUtils.trim(configuration.getHostName());
        String port = CommonUtils.trim(configuration.getHostPort());
        String serviceAlias = CommonUtils.trim(configuration.getDatabaseName());
        String context = CommonUtils.trim(configuration.getProviderProperty(OracleConstants.PROP_LDAP_CONTEXT));

        if (CommonUtils.isEmpty(server)) {
            throw new DBException("Oracle LDAP server is not specified");
        }
        if (CommonUtils.isEmpty(context)) {
            throw new DBException("Oracle LDAP context is not specified");
        }
        if (CommonUtils.isEmpty(serviceAlias)) {
            throw new DBException("Oracle LDAP service alias is not specified");
        }

        StringBuilder url = new StringBuilder(JDBC_URL_PREFIX).append(LDAP_URL_PREFIX).append(server);
        if (CommonUtils.isNotEmpty(port)) {
            url.append(':').append(port);
        }
        return url.append('/').append(serviceAlias).append(',').append(context).toString();
    }
}
