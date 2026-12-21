/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.server;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import org.jetbrains.annotations.Nullable;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.api.event.exception.EventCancelledException;
import dev.dysnoauth.api.server.ServerHandler;
import dev.dysnoauth.api.server.ServerPing;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.config.ConfigurationKeys;
import dev.dysnoauth.common.event.events.AuthenticLimboServerChooseEvent;
import dev.dysnoauth.common.event.events.AuthenticLobbyServerChooseEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;

import static dev.dysnoauth.common.config.ConfigurationKeys.*;

public class AuthenticServerHandler<P, S> implements ServerHandler<P, S> {

    private final AuthenticDysnoAuth<P, S> plugin;
    private final Collection<S> limboServers;
    private final Multimap<String, S> lobbyServers;

    public AuthenticServerHandler(AuthenticDysnoAuth<P, S> plugin) {
        this.plugin = plugin;
        this.lobbyServers = HashMultimap.create();
        this.limboServers = new ArrayList<>();

        var handle = plugin.getPlatformHandle();

        for (String limbo : plugin.getConfiguration().get(LIMBO)) {
            var server = handle.getServer(limbo, true);
            if (server != null) {
                registerLimboServer(server);
            } else {
                plugin.getLogger().warn("Limbo world " + limbo + " not found!");
            }
        }

        plugin.getConfiguration().get(ConfigurationKeys.LOBBY).forEach((forced, server) -> {
            var s = handle.getServer(server, false);
            if (s != null) {
                registerLobbyServer(s, forced);
            } else {
                plugin.getLogger().warn("Lobby world " + server + " not found!");
            }
        });
    }

    @Override
    public ServerPing getLatestPing(S server) {
        return new ServerPing(Integer.MAX_VALUE);
    }

    @Override
    public S chooseLobbyServer(@Nullable User user, P player, boolean remember, boolean fallback) {
        return chooseLobbyServerInternal(user, player, remember, fallback);
    }

    public S chooseLobbyServerInternal(@Nullable User user, P player, boolean remember, Boolean fallback) {
        if (user != null && remember && plugin.getConfiguration().get(REMEMBER_LAST_SERVER)) {
            var last = user.getLastServer();

            if (last != null) {
                var server = plugin.getPlatformHandle().getServer(last, false);
                if (server != null) {
                    return server;
                }
            }
        }

        var event = new AuthenticLobbyServerChooseEvent<>(user, player, plugin, fallback);
        plugin.getEventProvider().fire(plugin.getEventTypes().lobbyServerChoose, event);

        if (event.isCancelled()) throw new EventCancelledException();
        if (event.getServer() != null) return event.getServer();

        var virtual = plugin.getPlatformHandle().getPlayersVirtualHost(player);
        var servers = virtual == null ? lobbyServers.get("root") : lobbyServers.get(virtual);
        if (servers.isEmpty()) servers = lobbyServers.get("root");

        return servers.stream()
                .min(Comparator.comparingInt(o -> plugin.getPlatformHandle().getConnectedPlayers(o)))
                .orElse(null);
    }

    @Override
    public S chooseLobbyServer(@Nullable User user, P player, boolean remember) {
        return chooseLobbyServerInternal(user, player, remember, null);
    }

    @Override
    public S chooseLimboServer(User user, P player) {
        var event = new AuthenticLimboServerChooseEvent<>(user, player, plugin);
        plugin.getEventProvider().fire(plugin.getEventTypes().limboServerChoose, event);

        if (event.getServer() != null) return event.getServer();

        return limboServers.stream()
                .min(Comparator.comparingInt(o -> plugin.getPlatformHandle().getConnectedPlayers(o)))
                .orElse(null);
    }

    @Override
    public Multimap<String, S> getLobbyServers() {
        return lobbyServers;
    }

    @Override
    public Collection<S> getLimboServers() {
        return limboServers;
    }

    @Override
    public void registerLobbyServer(S server, String forcedHost) {
        lobbyServers.put(forcedHost, server);
    }

    @Override
    public void registerLimboServer(S server) {
        limboServers.add(server);
    }
}
