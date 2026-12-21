/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.database.provider;

import dev.dysnoauth.api.database.connector.MySQLDatabaseConnector;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.database.connector.AuthenticMySQLDatabaseConnector;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class DysnoMySQLDatabaseProvider extends DysnoSQLDatabaseProvider {
    public DysnoMySQLDatabaseProvider(MySQLDatabaseConnector connector, AuthenticDysnoAuth<?, ?> plugin) {
        super(connector, plugin);
    }

    @Override
    protected List<String> getColumnNames(Connection connection) throws SQLException {
        var columns = new ArrayList<String>();
        try (var ps = connection.prepareStatement("SELECT column_name FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME='" + TABLE_NAME + "' and TABLE_SCHEMA='" + ((AuthenticMySQLDatabaseConnector) connector).get(AuthenticMySQLDatabaseConnector.Configuration.NAME) + "'");
             var resultSet = ps.executeQuery()) {
            while (resultSet.next()) {
                columns.add(resultSet.getString("column_name"));
            }
        }
        return columns;
    }

    @Override
    protected String getIgnoreSyntax() {
        return "IGNORE";
    }

    @Override
    protected String addUnique(String column) {
        return "CREATE UNIQUE INDEX %s_index ON %s(%s)".formatted(column, TABLE_NAME, column);
    }
}
