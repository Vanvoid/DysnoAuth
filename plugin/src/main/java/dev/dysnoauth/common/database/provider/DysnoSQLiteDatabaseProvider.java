/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.database.provider;

import dev.dysnoauth.api.database.connector.SQLiteDatabaseConnector;
import dev.dysnoauth.common.AuthenticDysnoAuth;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class DysnoSQLiteDatabaseProvider extends DysnoSQLDatabaseProvider {
    public DysnoSQLiteDatabaseProvider(SQLiteDatabaseConnector connector, AuthenticDysnoAuth<?, ?> plugin) {
        super(connector, plugin);
    }

    @Override
    protected List<String> getColumnNames(Connection connection) throws SQLException {
        var columns = new ArrayList<String>();

        try (var ps = connection.prepareStatement("PRAGMA table_info(" + TABLE_NAME + ")");
             var rs = ps.executeQuery()) {
            while (rs.next()) {
                columns.add(rs.getString("name"));
            }
        }

        return columns;
    }

    @Override
    protected String getIgnoreSyntax() {
        return "OR IGNORE";
    }

    @Override
    protected String addUnique(String column) {
        return "CREATE UNIQUE INDEX IF NOT EXISTS %s_index ON %s(%s);".formatted(column, TABLE_NAME, column);
    }
}
