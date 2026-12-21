/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.database.provider;

import org.jetbrains.annotations.Nullable;
import dev.dysnoauth.api.crypto.HashedPassword;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.api.database.connector.SQLDatabaseConnector;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.database.AuthenticDatabaseProvider;
import dev.dysnoauth.common.database.AuthenticUser;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public abstract class DysnoSQLDatabaseProvider extends AuthenticDatabaseProvider<SQLDatabaseConnector> {

    public static final String TABLE_NAME = "dysnoauth_data";

    public DysnoSQLDatabaseProvider(SQLDatabaseConnector connector, AuthenticDysnoAuth<?, ?> plugin) {
        super(connector, plugin);
    }

    @Override
    public Collection<User> getByIP(String ip) {
        plugin.reportMainThread();
        return connector.runQuery(connection -> {
            try (var ps = connection.prepareStatement("SELECT * FROM " + TABLE_NAME + " WHERE ip=?")) {
                ps.setString(1, ip);
                try (var rs = ps.executeQuery()) {
                    var users = new ArrayList<User>();
                    User user;
                    while ((user = getUserFromResult(rs)) != null) {
                        users.add(user);
                    }
                    return users;
                }
            }
        });
    }

    @Override
    public User getByName(String name) {
        plugin.reportMainThread();
        return connector.runQuery(connection -> {
            try (var ps = connection.prepareStatement("SELECT * FROM " + TABLE_NAME + " WHERE LOWER(last_nickname)=LOWER(?)")) {
                ps.setString(1, name);
                try (var rs = ps.executeQuery()) {
                    return getUserFromResult(rs);
                }
            }
        });
    }

    @Override
    public Collection<User> getAllUsers() {
        plugin.reportMainThread();
        return connector.runQuery(connection -> {
            try (var ps = connection.prepareStatement("SELECT * FROM " + TABLE_NAME);
                 var rs = ps.executeQuery()) {
                var users = new ArrayList<User>();
                User user;
                while ((user = getUserFromResult(rs)) != null) {
                    users.add(user);
                }
                return users;
            }
        });
    }

    @Override
    public User getByUUID(UUID uuid) {
        plugin.reportMainThread();
        return connector.runQuery(connection -> {
            try (var ps = connection.prepareStatement("SELECT * FROM " + TABLE_NAME + " WHERE uuid=?")) {
                ps.setString(1, uuid.toString());
                try (var rs = ps.executeQuery()) {
                    return getUserFromResult(rs);
                }
            }
        });
    }

    @Override
    public User getByPremiumUUID(UUID uuid) {
        plugin.reportMainThread();
        return connector.runQuery(connection -> {
            try (var ps = connection.prepareStatement("SELECT * FROM " + TABLE_NAME + " WHERE premium_uuid=?")) {
                ps.setString(1, uuid.toString());
                try (var rs = ps.executeQuery()) {
                    return getUserFromResult(rs);
                }
            }
        });
    }

    @Nullable
    private User getUserFromResult(ResultSet rs) throws SQLException {
        if (rs.next()) {
            var id = UUID.fromString(rs.getString("uuid"));
            var premiumUUID = rs.getString("premium_uuid");
            var hashedPassword = rs.getString("hashed_password");
            var salt = rs.getString("salt");
            var algo = rs.getString("algo");
            var lastNickname = rs.getString("last_nickname");
            var joinDate = rs.getTimestamp("joined");
            var lastSeen = rs.getTimestamp("last_seen");

            return new AuthenticUser(
                    id,
                    premiumUUID == null ? null : UUID.fromString(premiumUUID),
                    hashedPassword == null ? null : new HashedPassword(
                            hashedPassword,
                            salt,
                            algo
                    ),
                    lastNickname,
                    joinDate,
                    lastSeen,
                    rs.getString("secret"),
                    rs.getString("ip"),
                    rs.getTimestamp("last_authentication"),
                    rs.getTimestamp("last_password_auth"),
                    rs.getString("last_server"),
                    rs.getString("email")
            );
        } else return null;
    }

    @Override
    public void insertUser(User user) {
        plugin.reportMainThread();
        connector.runQuery(connection -> {
            try (var ps = connection.prepareStatement("INSERT INTO " + TABLE_NAME + "(uuid, premium_uuid, hashed_password, salt, algo, last_nickname, joined, last_seen, secret, ip, last_authentication, last_password_auth, last_server, email) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                insertToStatement(ps, user);
                ps.executeUpdate();
            }
        });
    }

    @Override
    public void insertUsers(Collection<User> users) {
        plugin.reportMainThread();
        connector.runQuery(connection -> {
            try (var ps = connection.prepareStatement("INSERT " + getIgnoreSyntax() + " INTO " + TABLE_NAME + "(uuid, premium_uuid, hashed_password, salt, algo, last_nickname, joined, last_seen, secret, ip, last_authentication, last_password_auth, last_server, email) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)" + getIgnoreSuffix())) {
                for (User user : users) {
                    insertToStatement(ps, user);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        });
    }

    private void insertToStatement(PreparedStatement ps, User user) throws SQLException {
        ps.setString(1, user.getUuid().toString());
        ps.setString(2, user.getPremiumUUID() == null ? null : user.getPremiumUUID().toString());
        ps.setString(3, user.getHashedPassword() == null ? null : user.getHashedPassword().hash());
        ps.setString(4, user.getHashedPassword() == null ? null : user.getHashedPassword().salt());
        ps.setString(5, user.getHashedPassword() == null ? null : user.getHashedPassword().algo());
        ps.setString(6, user.getLastNickname());
        ps.setTimestamp(7, user.getJoinDate());
        ps.setTimestamp(8, user.getLastSeen());
        ps.setString(9, user.getSecret());
        ps.setString(10, user.getIp());
        ps.setTimestamp(11, user.getLastAuthentication());
        ps.setTimestamp(12, user.getLastPasswordAuth());
        ps.setString(13, user.getLastServer());
        ps.setString(14, user.getEmail());
    }

    @Override
    public void updateUser(User user) {
        plugin.reportMainThread();
        connector.runQuery(connection -> {
            try (var ps = connection.prepareStatement("UPDATE " + TABLE_NAME + " SET premium_uuid=?, hashed_password=?, salt=?, algo=?, last_nickname=?, joined=?, last_seen=?, secret=?, ip=?, last_authentication=?, last_password_auth=?, last_server=?, email=? WHERE uuid=?")) {
                ps.setString(1, user.getPremiumUUID() == null ? null : user.getPremiumUUID().toString());
                ps.setString(2, user.getHashedPassword() == null ? null : user.getHashedPassword().hash());
                ps.setString(3, user.getHashedPassword() == null ? null : user.getHashedPassword().salt());
                ps.setString(4, user.getHashedPassword() == null ? null : user.getHashedPassword().algo());
                ps.setString(5, user.getLastNickname());
                ps.setTimestamp(6, user.getJoinDate());
                ps.setTimestamp(7, user.getLastSeen());
                ps.setString(8, user.getSecret());
                ps.setString(9, user.getIp());
                ps.setTimestamp(10, user.getLastAuthentication());
                ps.setTimestamp(11, user.getLastPasswordAuth());
                ps.setString(12, user.getLastServer());
                ps.setString(13, user.getEmail());
                ps.setString(14, user.getUuid().toString());
                ps.executeUpdate();
            }
        });
    }

    @Override
    public void deleteUser(User user) {
        plugin.reportMainThread();
        connector.runQuery(connection -> {
            try (var ps = connection.prepareStatement("DELETE FROM " + TABLE_NAME + " WHERE uuid=?")) {
                ps.setString(1, user.getUuid().toString());
                ps.executeUpdate();
            }
        });
    }

    @Override
    public void validateSchema() {
        connector.runQuery(connection -> {
            try (var ps = connection.prepareStatement(
                    "CREATE TABLE IF NOT EXISTS " + TABLE_NAME + "(" +
                            "uuid VARCHAR(255) NOT NULL PRIMARY KEY," +
                            "premium_uuid VARCHAR(255) UNIQUE," +
                            "hashed_password VARCHAR(255)," +
                            "salt VARCHAR(255)," +
                            "algo VARCHAR(255)," +
                            "last_nickname VARCHAR(255) NOT NULL UNIQUE," +
                            "joined TIMESTAMP NULL DEFAULT NULL," +
                            "last_seen TIMESTAMP NULL DEFAULT NULL," +
                            "last_server VARCHAR(255)" +
                            ")"
            )) {
                ps.executeUpdate();
            }

            var columns = getColumnNames(connection);

            try (var ps = connection.prepareStatement(addUnique("premium_uuid"))) {
                ps.executeUpdate();
            } catch (SQLException ignored) {
            }

            if (!columns.contains("secret")) {
                try (var ps = connection.prepareStatement("ALTER TABLE " + TABLE_NAME + " ADD COLUMN secret VARCHAR(255) NULL DEFAULT NULL")) {
                    ps.executeUpdate();
                }
            }
            if (!columns.contains("ip")) {
                try (var ps = connection.prepareStatement("ALTER TABLE " + TABLE_NAME + " ADD COLUMN ip VARCHAR(255) NULL DEFAULT NULL")) {
                    ps.executeUpdate();
                }
            }
            if (!columns.contains("last_authentication")) {
                try (var ps = connection.prepareStatement("ALTER TABLE " + TABLE_NAME + " ADD COLUMN last_authentication TIMESTAMP NULL DEFAULT NULL")) {
                    ps.executeUpdate();
                }
            }
            if (!columns.contains("last_password_auth")) {
                try (var ps = connection.prepareStatement("ALTER TABLE " + TABLE_NAME + " ADD COLUMN last_password_auth TIMESTAMP NULL DEFAULT NULL")) {
                    ps.executeUpdate();
                }
            }
            if (!columns.contains("last_server")) {
                try (var ps = connection.prepareStatement("ALTER TABLE " + TABLE_NAME + " ADD COLUMN last_server VARCHAR(255) NULL DEFAULT NULL")) {
                    ps.executeUpdate();
                }
            }
            if (!columns.contains("email")) {
                try (var ps = connection.prepareStatement("ALTER TABLE " + TABLE_NAME + " ADD COLUMN email VARCHAR(255) NULL DEFAULT NULL")) {
                    ps.executeUpdate();
                }
            }

            try (var ps = connection.prepareStatement(addUnique("last_nickname"))) {
                ps.executeUpdate();
            } catch (SQLException ignored) {
            }
        });
    }

    protected abstract List<String> getColumnNames(Connection connection) throws SQLException;

    protected String getIgnoreSyntax() {
        return "";
    }

    protected String getIgnoreSuffix() {
        return "";
    }

    protected abstract String addUnique(String column);
}
