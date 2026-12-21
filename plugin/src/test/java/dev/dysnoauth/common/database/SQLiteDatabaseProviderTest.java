/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import dev.dysnoauth.api.crypto.HashedPassword;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.api.database.connector.SQLiteDatabaseConnector;
import dev.dysnoauth.api.util.ThrowableFunction;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.database.provider.DysnoSQLiteDatabaseProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class SQLiteDatabaseProviderTest {

    @Test
    void persistsAndPreservesLastPasswordAuth(@TempDir Path tempDir) throws SQLException {
        HikariConfig config = new HikariConfig();
        config.setDriverClassName(org.sqlite.JDBC.class.getName());
        config.setJdbcUrl("jdbc:sqlite:" + tempDir.resolve("test-users.db"));
        try (HikariDataSource ds = new HikariDataSource(config)) {
            SQLiteDatabaseConnector connector = new SQLiteDatabaseConnector() {
                private boolean connected = true;

                @Override public void connect() {}
                @Override public void disconnect() { connected = false; }
                @Override public boolean connected() { return connected; }
                @Override public Connection obtainInterface() throws SQLException { return ds.getConnection(); }
                @Override public <V> V runQuery(ThrowableFunction<Connection, V, SQLException> function) {
                    try (Connection conn = ds.getConnection()) {
                        return function.apply(conn);
                    } catch (SQLException e) {
                        throw new RuntimeException(e);
                    }
                }
            };

            // Minimal stub using null plugin? DysnoSQLDatabaseProvider calls plugin.reportMainThread() only on queries
            var dummyPlugin = new AuthenticDysnoAuth<Object, Object>() {
                @Override protected dev.dysnoauth.api.PlatformHandle<Object, Object> providePlatformHandle() { return null; }
                @Override protected dev.dysnoauth.api.Logger provideLogger() { return null; }
                @Override public co.aikar.commands.CommandManager<?, ?, ?, ?, ?, ?> provideManager() { return null; }
                @Override public Object getPlayerFromIssuer(co.aikar.commands.CommandIssuer issuer) { return null; }
                @Override public void authorize(Object player, User user, net.kyori.adventure.audience.Audience audience) {}
                @Override public dev.dysnoauth.common.util.CancellableTask delay(Runnable runnable, long delayInMillis) { return () -> {}; }
                @Override public dev.dysnoauth.common.util.CancellableTask repeat(Runnable runnable, long delayInMillis, long repeatInMillis) { return () -> {}; }
                @Override public boolean pluginPresent(String pluginName) { return false; }
                @Override protected dev.dysnoauth.common.image.AuthenticImageProjector<Object, Object> provideImageProjector() { return null; }
                @Override protected void initMetrics(org.bstats.charts.CustomChart... charts) {}
                @Override public net.kyori.adventure.audience.Audience getAudienceFromIssuer(co.aikar.commands.CommandIssuer issuer) { return null; }
                @Override public java.io.InputStream getResourceAsStream(String name) { return null; }
                @Override public java.io.File getDataFolder() { return tempDir.toFile(); }
                @Override public String getVersion() { return "1.0.0"; }
                @Override public boolean isPresent(UUID uuid) { return false; }
                @Override public Object getPlayerForUUID(UUID uuid) { return null; }
                @Override public void reportMainThread() {}
            };

            DysnoSQLiteDatabaseProvider provider = new DysnoSQLiteDatabaseProvider(connector, dummyPlugin);
            provider.validateSchema();

            UUID uuid = UUID.randomUUID();
            Timestamp join = Timestamp.from(Instant.parse("2026-12-01T10:00:00Z"));
            Timestamp passwordAuth = Timestamp.from(Instant.parse("2026-12-01T10:05:00Z"));

            User user = new AuthenticUser(
                    uuid,
                    null,
                    new HashedPassword("hashval", "saltval", "Argon-2ID"),
                    "TestPlayer",
                    join,
                    join,
                    null,
                    "127.0.0.1",
                    passwordAuth,
                    passwordAuth,
                    "world",
                    null
            );

            provider.insertUser(user);

            User loaded = provider.getByName("testplayer");
            assertNotNull(loaded);
            assertEquals(passwordAuth, loaded.getLastPasswordAuth());
            assertEquals("127.0.0.1", loaded.getIp());

            // Simulate IP session auto-login: lastSeen updated, lastPasswordAuth untouched
            Timestamp later = Timestamp.from(Instant.parse("2026-12-03T15:00:00Z"));
            loaded.setLastSeen(later);
            provider.updateUser(loaded);

            User reloaded = provider.getByUUID(uuid);
            assertNotNull(reloaded);
            assertEquals(later, reloaded.getLastSeen());
            assertEquals(passwordAuth, reloaded.getLastPasswordAuth());
        }
    }
}
