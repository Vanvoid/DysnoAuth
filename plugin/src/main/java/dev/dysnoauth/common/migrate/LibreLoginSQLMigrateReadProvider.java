/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.migrate;

import dev.dysnoauth.api.Logger;
import dev.dysnoauth.api.crypto.HashedPassword;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.api.database.connector.SQLDatabaseConnector;
import dev.dysnoauth.common.database.AuthenticUser;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.UUID;

/**
 * Migrates user accounts from an existing LibreLogin/LibrePremium database table ({@code librepremium_data}).
 */
public class LibreLoginSQLMigrateReadProvider extends SQLMigrateReadProvider {

    public LibreLoginSQLMigrateReadProvider(String tableName, Logger logger, SQLDatabaseConnector connector) {
        super(tableName, logger, connector);
    }

    @Override
    public Collection<User> getAllUsers() {
        return connector.runQuery(connection -> {
            var users = new ArrayList<User>();
            try (var ps = connection.prepareStatement("SELECT * FROM %s".formatted(tableName));
                 var rs = ps.executeQuery()) {
                while (rs.next()) {
                    try {
                        var id = UUID.fromString(rs.getString("uuid"));
                        var premiumUUID = rs.getString("premium_uuid");
                        var hashedPassword = rs.getString("hashed_password");
                        var salt = rs.getString("salt");
                        var algo = rs.getString("algo");
                        var lastNickname = rs.getString("last_nickname");
                        Timestamp joinDate = rs.getTimestamp("joined");
                        Timestamp lastSeen = rs.getTimestamp("last_seen");
                        Timestamp lastAuth = rs.getTimestamp("last_authentication");

                        users.add(new AuthenticUser(
                                id,
                                premiumUUID == null ? null : UUID.fromString(premiumUUID),
                                hashedPassword == null ? null : new HashedPassword(hashedPassword, salt, algo),
                                lastNickname,
                                joinDate,
                                lastSeen,
                                rs.getString("secret"),
                                rs.getString("ip"),
                                lastAuth,
                                lastAuth,
                                rs.getString("last_server"),
                                rs.getString("email")
                        ));
                    } catch (Exception e) {
                        logger.error("Failed to read user from LibreLogin database, omitting", e);
                    }
                }
            }
            return users;
        });
    }
}
